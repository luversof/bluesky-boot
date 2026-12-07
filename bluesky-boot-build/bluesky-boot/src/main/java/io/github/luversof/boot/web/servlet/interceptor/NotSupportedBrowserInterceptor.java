package io.github.luversof.boot.web.servlet.interceptor;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

import org.springframework.http.HttpHeaders;
import org.springframework.http.server.PathContainer;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;

import io.github.luversof.boot.context.BlueskyContextHolder;
import io.github.luversof.boot.exception.BlueskyException;
import io.github.luversof.boot.web.WebProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * User-Agent 가 notSupportedBrowserRegPatterns 에 맞는 요청을 {@value #ERROR_CODE} 예외로 막는다.
 *
 * <p>설정은 요청 모듈의 {@link WebProperties} 를 쓰고, notSupportedBrowserExcludePathPatterns 경로는 검사하지 않는다.
 */
public class NotSupportedBrowserInterceptor implements HandlerInterceptor {

  public static final String ERROR_CODE = "NOT_SUPPORTED_BROWSER";

  // 설정은 refresh 로 바뀔 수 있어 요청마다 읽고, 문자열을 패턴으로 바꾼 결과만 담아 둔다
  private final Map<String, Pattern> userAgentPatterns = new ConcurrentHashMap<>();
  private final Map<String, PathPattern> pathPatterns = new ConcurrentHashMap<>();

  @Override
  public boolean preHandle(
      HttpServletRequest request, HttpServletResponse response, Object handler) {
    var webProperties = BlueskyContextHolder.getProperties(WebProperties.class);
    var userAgent = request.getHeader(HttpHeaders.USER_AGENT);
    if (!Boolean.TRUE.equals(webProperties.getCheckNotSupportedBrowser()) || userAgent == null) {
      return true;
    }

    // 대부분의 User-Agent 는 여기서 끝난다 - 경로는 걸린 요청만 본다
    if (webProperties.getNotSupportedBrowserRegPatterns().stream()
        .noneMatch(pattern ->
            userAgentPatterns
                .computeIfAbsent(pattern, Pattern::compile)
                .matcher(userAgent)
                .matches())) {
      return true;
    }

    var path =
        PathContainer.parsePath(
            request.getRequestURI().substring(request.getContextPath().length()));
    if (webProperties.getNotSupportedBrowserExcludePathPatterns().stream()
        .anyMatch(pattern ->
            pathPatterns
                .computeIfAbsent(pattern, PathPatternParser.defaultInstance::parse)
                .matches(path))) {
      return true;
    }
    throw new BlueskyException(ERROR_CODE);
  }
}
