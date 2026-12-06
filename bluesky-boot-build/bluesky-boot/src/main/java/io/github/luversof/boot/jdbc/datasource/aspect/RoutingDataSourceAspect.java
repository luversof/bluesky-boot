package io.github.luversof.boot.jdbc.datasource.aspect;

import java.util.Objects;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.context.ApplicationContext;
import org.springframework.core.annotation.Order;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import io.github.luversof.boot.jdbc.datasource.annotation.RoutingDataSource;
import io.github.luversof.boot.jdbc.datasource.context.RoutingDataSourceContext;
import io.github.luversof.boot.jdbc.datasource.context.RoutingDataSourceContextHolder;
import io.github.luversof.boot.jdbc.datasource.support.RoutingDataSourceLookupKeyResolver;

// 트랜잭션 advice(LOWEST_PRECEDENCE) 보다 바깥 - 같은 메서드의 @Transactional 이 connection 을 잡기 전에 키가 정해진다.
// HIGHEST_PRECEDENCE 는 ExposeInvocationInterceptor 보다 앞서 advice 인자 바인딩이 깨진다
@Aspect
@Order(0)
public class RoutingDataSourceAspect {

  private final ApplicationContext applicationContext;

  public RoutingDataSourceAspect(ApplicationContext applicationContext) {
    this.applicationContext = applicationContext;
  }

  @Around("@within(routingDataSource)")
  public Object classAround(
      ProceedingJoinPoint proceedingJoinPoint, RoutingDataSource routingDataSource)
      throws Throwable {
    return execute(proceedingJoinPoint, routingDataSource);
  }

  @Around("@annotation(routingDataSource)")
  public Object methodAround(
      ProceedingJoinPoint proceedingJoinPoint, RoutingDataSource routingDataSource)
      throws Throwable {
    return execute(proceedingJoinPoint, routingDataSource);
  }

  private Object execute(
      ProceedingJoinPoint proceedingJoinPoint, RoutingDataSource routingDataSource)
      throws Throwable {
    // 끝나면 지우지 않고 되돌린다 - 지우면 바깥 호출(또는 필터)의 lookupKey 가 사라져 남은 쿼리가 기본 DB 로 간다
    var previousContext = RoutingDataSourceContextHolder.getContext();

    RoutingDataSourceContext context = null;
    if (StringUtils.hasText(routingDataSource.resolver())) {
      var resolver =
          applicationContext.getBean(
              routingDataSource.resolver(), RoutingDataSourceLookupKeyResolver.class);
      context = resolver::getLookupKey;
    } else if (StringUtils.hasText(routingDataSource.value())) {
      context = routingDataSource::value;
    }

    if (context != null) {
      checkNotSwitchingInsideTransaction(previousContext, context);
      RoutingDataSourceContextHolder.setContext(context);
    }

    try {
      return proceedingJoinPoint.proceed();
    } finally {
      RoutingDataSourceContextHolder.setContext(previousContext);
    }
  }

  /**
   * 트랜잭션은 처음 잡은 connection 을 끝까지 쓴다. 그 안에서 키를 바꾸면 새 키가 무시되거나(이미 잡힌 DB 로 감), 안쪽이 먼저 잡으면 바깥 쿼리까지 안쪽
   * DB 로 간다. 같은 메서드의 {@code @Transactional} 은 이 aspect 가 바깥(@Order(0))이라 키가 먼저 정해져 해당 없다.
   */
  private static void checkNotSwitchingInsideTransaction(
      RoutingDataSourceContext previousContext, RoutingDataSourceContext context) {
    if (!TransactionSynchronizationManager.isActualTransactionActive()) {
      return;
    }
    var previousKey = previousContext.getLookupKey();
    var key = context.getLookupKey();
    if (!Objects.equals(previousKey, key)) {
      throw new IllegalStateException(
          "@RoutingDataSource cannot switch lookup key inside an active transaction: "
              + previousKey
              + " -> "
              + key);
    }
  }
}
