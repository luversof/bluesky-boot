package io.github.luversof.boot.jdbc.datasource.aspect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import javax.sql.DataSource;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import io.github.luversof.boot.jdbc.datasource.annotation.RoutingDataSource;
import io.github.luversof.boot.jdbc.datasource.context.RoutingDataSourceContextHolder;

/**
 * 실제 컨테이너에서: 같은 메서드의 {@code @RoutingDataSource} + {@code @Transactional} 은 키가 트랜잭션보다 먼저 정해져 그대로 되고,
 * 트랜잭션 안의 다른 키 호출은 거부된다.
 */
class RoutingDataSourceAspectTransactionTest {

  private final AnnotationConfigApplicationContext context =
      new AnnotationConfigApplicationContext(TestConfiguration.class);

  @AfterEach
  void close() {
    context.close();
    RoutingDataSourceContextHolder.clearContext();
  }

  @Test
  void keyOnTransactionalMethodIsSetBeforeTransaction() {
    var service = context.getBean(RoutedService.class);

    assertThat(service.routedTransactional()).isEqualTo("b in tx");
  }

  @Test
  void differentKeyInsideOuterTransactionIsRejected() {
    var outer = context.getBean(OuterService.class);

    assertThatIllegalStateException()
        .isThrownBy(outer::callRoutedInsideTransaction)
        .withMessageContaining("null -> b");
  }

  /** 기본 DataSource 이름은 키 없음(null)과 같은 DB 다 - 트랜잭션 안에서 불러도 된다. */
  @Test
  void defaultKeyInsideTransactionIsAllowed() {
    var outer = context.getBean(OuterService.class);

    assertThat(outer.callDefaultInsideTransaction()).isEqualTo("main");
  }

  /** REQUIRES_NEW 는 바깥 connection 을 쓰지 않으므로 다른 키로 바꿔도 된다. */
  @Test
  void differentKeyWithRequiresNewIsAllowed() {
    var outer = context.getBean(OuterService.class);

    assertThat(outer.callRequiresNewInsideTransaction()).isEqualTo("b in tx");
  }

  @Configuration(proxyBeanMethods = false)
  @EnableAspectJAutoProxy(proxyTargetClass = true)
  @EnableTransactionManagement(proxyTargetClass = true)
  static class TestConfiguration {

    @Bean
    DataSource dataSource() {
      return new DriverManagerDataSource("jdbc:hsqldb:mem:routing-tx", "sa", "");
    }

    @Bean
    PlatformTransactionManager transactionManager(DataSource dataSource) {
      return new DataSourceTransactionManager(dataSource);
    }

    @Bean
    RoutingDataSourceAspect routingDataSourceAspect() {
      return new RoutingDataSourceAspect(null, "main");
    }

    @Bean
    RoutedService routedService() {
      return new RoutedService();
    }

    @Bean
    OuterService outerService(RoutedService routedService) {
      return new OuterService(routedService);
    }
  }

  static class RoutedService {

    @RoutingDataSource("b")
    @Transactional
    public String routedTransactional() {
      return RoutingDataSourceContextHolder.getContext().getLookupKey()
          + (TransactionSynchronizationManager.isActualTransactionActive() ? " in tx" : "");
    }

    @RoutingDataSource("main")
    public String routedDefault() {
      return RoutingDataSourceContextHolder.getContext().getLookupKey();
    }

    @RoutingDataSource("b")
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public String routedRequiresNew() {
      return routedTransactional();
    }
  }

  static class OuterService {

    private final RoutedService routedService;

    OuterService(RoutedService routedService) {
      this.routedService = routedService;
    }

    @Transactional
    public void callRoutedInsideTransaction() {
      routedService.routedTransactional();
    }

    @Transactional
    public String callDefaultInsideTransaction() {
      return routedService.routedDefault();
    }

    @Transactional
    public String callRequiresNewInsideTransaction() {
      return routedService.routedRequiresNew();
    }
  }
}
