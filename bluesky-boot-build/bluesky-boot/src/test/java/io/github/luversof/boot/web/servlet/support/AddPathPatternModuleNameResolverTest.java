package io.github.luversof.boot.web.servlet.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import io.github.luversof.boot.web.DomainModuleProperties;
import io.github.luversof.boot.web.DomainProperties;

/** 경로가 맞는 모듈이 여럿이면 '맞은 패턴' 이 가장 구체적인 모듈을 고른다(예전엔 패턴 문자열 길이로 골랐다). */
class AddPathPatternModuleNameResolverTest {

  @Test
  void picksModuleWithLongestMatchingPattern() {
    var modules = new LinkedHashMap<String, DomainProperties>();
    modules.put("special", patterns("/x/**", "/shop/special/**"));
    modules.put("shop", patterns("/shop/**"));
    var domainModuleProperties = new DomainModuleProperties();
    domainModuleProperties.setModules(modules);
    var resolver = new AddPathPatternModuleNameResolver(domainModuleProperties);

    assertThat(resolver.resolve(request("/shop/special/1"))).isEqualTo("special");
    assertThat(resolver.resolve(request("/shop/1"))).isEqualTo("shop");
    assertThat(resolver.resolve(request("/x/1"))).isEqualTo("special");
    assertThat(resolver.resolve(request("/none"))).isNull();
  }

  @Test
  void literalPatternBeatsLongerVariablePattern() {
    var modules = new LinkedHashMap<String, DomainProperties>();
    modules.put("category", patterns("/{category}/**"));
    modules.put("shop", patterns("/shop/**"));
    var domainModuleProperties = new DomainModuleProperties();
    domainModuleProperties.setModules(modules);
    var resolver = new AddPathPatternModuleNameResolver(domainModuleProperties);

    assertThat(resolver.resolve(request("/shop/1"))).isEqualTo("shop");
    assertThat(resolver.resolve(request("/book/1"))).isEqualTo("category");
  }

  private static DomainProperties patterns(String... addPathPatterns) {
    var domainProperties = new DomainProperties();
    domainProperties.setAddPathPatterns(List.of(addPathPatterns));
    return domainProperties;
  }

  private static MockHttpServletRequest request(String servletPath) {
    var request = new MockHttpServletRequest();
    request.setServletPath(servletPath);
    return request;
  }
}
