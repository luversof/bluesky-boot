package io.github.luversof.boot.web.servlet.support;

import java.util.Collection;
import java.util.Comparator;
import java.util.Map.Entry;

import org.springframework.util.AntPathMatcher;
import org.springframework.util.PathMatcher;

import io.github.luversof.boot.web.DomainModuleProperties;
import io.github.luversof.boot.web.DomainProperties;
import jakarta.servlet.http.HttpServletRequest;

/** Resolver that resolves moduleName based on AddPathPattern */
public class AddPathPatternModuleNameResolver extends AbstractModuleNameResolver {

  private static final PathMatcher PATH_MATCHER = new AntPathMatcher();

  public AddPathPatternModuleNameResolver(DomainModuleProperties domainModuleProperties) {
    super(domainModuleProperties);
  }

  @Override
  protected Entry<String, DomainProperties> getModulePropertiesEntry(
      HttpServletRequest request, DomainModuleProperties domainModuleProperties) {
    return longestMatch(domainModuleProperties.getModules().entrySet(), request.getServletPath());
  }

  /**
   * 요청 경로에 맞는 addPathPattern 이 가장 긴 모듈(없으면 null).
   *
   * <p>예전엔 각 모듈의 첫 패턴 길이로 비교해, ["/x/**", "/shop/special/**"] 모듈이 "/shop/special/1" 을 ["/shop/**"]
   * 모듈에 뺏겼다.
   */
  static Entry<String, DomainProperties> longestMatch(
      Collection<Entry<String, DomainProperties>> moduleEntries, String servletPath) {
    return moduleEntries.stream()
        .filter(entry -> matchedPatternLength(entry.getValue(), servletPath) >= 0)
        .max(Comparator.comparingInt(entry -> matchedPatternLength(entry.getValue(), servletPath)))
        .orElse(null);
  }

  private static int matchedPatternLength(DomainProperties domainProperties, String servletPath) {
    return domainProperties.getAddPathPatterns().stream()
        .filter(pattern -> PATH_MATCHER.match(pattern, servletPath))
        .mapToInt(String::length)
        .max()
        .orElse(-1);
  }
}
