package io.github.luversof.boot.web.service.invoker;

import org.springframework.core.MethodParameter;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.web.service.invoker.HttpRequestValues;
import org.springframework.web.service.invoker.HttpServiceArgumentResolver;

/**
 * HTTP interface 의 {@link Pageable} 인자를 Spring Data 웹 형식의 page · size · sort 파라미터로 보낸다.
 *
 * <p>값이 아니라 파라미터 타입으로 판단한다 - null 을 넘기면 처리할 resolver 가 없어 프록시가 "Could not resolve parameter" 로
 * 실패했다.
 */
public class PageableHttpServiceArgumentResolver implements HttpServiceArgumentResolver {

  @Override
  public boolean resolve(
      Object argument, MethodParameter parameter, HttpRequestValues.Builder requestValues) {
    if (!Pageable.class.isAssignableFrom(parameter.getParameterType())) {
      return false;
    }
    if (!(argument instanceof Pageable pageable)) {
      return true;
    }
    if (pageable.isPaged()) {
      requestValues.addRequestParameter("page", String.valueOf(pageable.getPageNumber()));
      requestValues.addRequestParameter("size", String.valueOf(pageable.getPageSize()));
    }
    for (Sort.Order order : pageable.getSort()) {
      // ignorecase 를 빼면 서버가 대소문자를 구분해 정렬했다
      requestValues.addRequestParameter(
          "sort",
          order.getProperty()
              + ","
              + order.getDirection().name().toLowerCase()
              + (order.isIgnoreCase() ? ",ignorecase" : ""));
    }
    return true;
  }
}
