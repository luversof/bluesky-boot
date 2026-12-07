package io.github.luversof.boot.jdbc.datasource.filter;

import java.io.IOException;

import org.springframework.core.annotation.Order;
import org.springframework.web.filter.OncePerRequestFilter;

import io.github.luversof.boot.jdbc.datasource.context.RoutingDataSourceContextHolder;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** 요청이 끝나면 lookup key 를 지운다 - 요청 중에 setContext 한 키가 같은 스레드의 다음 요청으로 새지 않게. */
@Order(-103)
public class RoutingDataSourceContextHolderFilter extends OncePerRequestFilter {

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    try {
      filterChain.doFilter(request, response);
    } finally {
      RoutingDataSourceContextHolder.clearContext();
    }
  }
}
