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
    return bestMatch(domainModuleProperties.getModules().entrySet(), request.getServletPath());
  }

  /**
   * 요청 경로에 맞는 addPathPattern 이 가장 구체적인 모듈(같으면 먼저 선언된 모듈, 없으면 null).
   *
   * <p>구체성은 AntPathMatcher 의 패턴 비교기로 잰다. 예전엔 문자열 길이로 재서 "/shop/1" 이 "/shop/**" 모듈이 아니라 더 긴
   * "/{category}/**" 모듈로 갔다.
   */
  static Entry<String, DomainProperties> bestMatch(
      Collection<Entry<String, DomainProperties>> moduleEntries, String servletPath) {
    Comparator<String> specificFirst = PATH_MATCHER.getPatternComparator(servletPath);
    Entry<String, DomainProperties> best = null;
    String bestPattern = null;
    for (var entry : moduleEntries) {
      for (var pattern : entry.getValue().getAddPathPatterns()) {
        if (PATH_MATCHER.match(pattern, servletPath)
            && (bestPattern == null || specificFirst.compare(pattern, bestPattern) < 0)) {
          best = entry;
          bestPattern = pattern;
        }
      }
    }
    return best;
  }
}
