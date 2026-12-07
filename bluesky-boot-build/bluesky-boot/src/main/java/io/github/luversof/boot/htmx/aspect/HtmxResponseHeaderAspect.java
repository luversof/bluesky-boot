package io.github.luversof.boot.htmx.aspect;

import java.util.HashMap;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.aop.support.AopUtils;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import io.github.luversof.boot.expression.SpelParserUtil;
import io.github.luversof.boot.htmx.annotation.HtmxResponseHeader;

@Aspect
public class HtmxResponseHeaderAspect {

  @Around("@within(htmxResponseHeader)")
  public Object classAround(
      ProceedingJoinPoint proceedingJoinPoint, HtmxResponseHeader htmxResponseHeader)
      throws Throwable {
    // 메서드에도 있으면 메서드 것이 이긴다 - 같은 aspect 의 advice 순서는 메서드 이름순이라 class 값이 나중에 덮어썼다
    if (methodHasOwnAnnotation(proceedingJoinPoint)) {
      return proceedingJoinPoint.proceed();
    }
    return execute(proceedingJoinPoint, htmxResponseHeader);
  }

  private static boolean methodHasOwnAnnotation(ProceedingJoinPoint proceedingJoinPoint) {
    var method = ((MethodSignature) proceedingJoinPoint.getSignature()).getMethod();
    var targetClass = AopUtils.getTargetClass(proceedingJoinPoint.getTarget());
    return AnnotatedElementUtils.hasAnnotation(
        AopUtils.getMostSpecificMethod(method, targetClass), HtmxResponseHeader.class);
  }

  @Around("@annotation(htmxResponseHeader)")
  public Object methodAround(
      ProceedingJoinPoint proceedingJoinPoint, HtmxResponseHeader htmxResponseHeader)
      throws Throwable {
    return execute(proceedingJoinPoint, htmxResponseHeader);
  }

  private Object execute(
      ProceedingJoinPoint proceedingJoinPoint, HtmxResponseHeader htmxResponseHeader)
      throws Throwable {

    String[] parameterNames =
        ((MethodSignature) proceedingJoinPoint.getSignature()).getParameterNames();
    Object[] args = proceedingJoinPoint.getArgs();
    var map = new HashMap<>();
    for (int i = 0; i < parameterNames.length; i++) {
      map.put(parameterNames[i], args[i]);
    }
    // 처리가 끝난 뒤에 붙인다 - 먼저 붙이면 처리기가 예외를 던져도 HX-Trigger 가 나갔다
    var result = proceedingJoinPoint.proceed();
    String parseStr = SpelParserUtil.parse(htmxResponseHeader.value(), map);

    var response =
        ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getResponse();
    if (response != null) {
      response.setHeader(htmxResponseHeader.headerName().getHeaderName(), parseStr);
    }
    return result;
  }
}
