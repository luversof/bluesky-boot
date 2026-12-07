package io.github.luversof.boot.autoconfigure.web.servlet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import io.github.luversof.boot.autoconfigure.context.i18n.LocaleAutoConfiguration;
import io.github.luversof.boot.autoconfigure.core.CoreAutoConfiguration;
import io.github.luversof.boot.autoconfigure.web.WebAutoConfiguration;
import io.github.luversof.boot.context.BlueskyApplicationContextInitializer;
import io.github.luversof.boot.context.BlueskyBootContextHolder;
import io.github.luversof.boot.context.BlueskyContextHolder;
import io.github.luversof.boot.exception.BlueskyException;
import io.github.luversof.boot.web.servlet.interceptor.NotSupportedBrowserInterceptor;

/** 지원하지 않는 브라우저 검사는 요청 모듈의 설정을 따르고, 제외 경로는 건너뛴다. */
class NotSupportedBrowserInterceptorTests {

  private static final String IE8 = "Mozilla/4.0 (compatible; MSIE 8.0; Windows NT 6.1)";

  private final WebApplicationContextRunner contextRunner =
      new WebApplicationContextRunner()
          .withInitializer(new BlueskyApplicationContextInitializer())
          .withConfiguration(
              AutoConfigurations.of(
                  CoreAutoConfiguration.class,
                  LocaleAutoConfiguration.class,
                  WebAutoConfiguration.class,
                  WebMvcAutoConfiguration.class))
          .withPropertyValues(
              "bluesky-boot.core.module-names=alpha,beta",
              "bluesky-boot.web.modules.beta.check-not-supported-browser=false");

  @BeforeEach
  @AfterEach
  void clearSharedContext() {
    // BlueskyBootContext 는 JVM 전체에 하나라 앞선 시험의 모듈 이름이 남는다
    var context = BlueskyBootContextHolder.getContext();
    context.getModuleNames().clear();
    context.getModuleGroups().clear();
    context.getModuleInfoMap().clear();
    context.getGroupModuleInfoMap().clear();
    context.getInitialBlueskyRefreshPropertiesMap().clear();
    context.setParentModuleInfo(null);
    BlueskyContextHolder.clearContext();
  }

  @Test
  void blocksOldIeOnModuleWithCheckOn() {
    contextRunner.run(context -> {
      var interceptor = context.getBean(NotSupportedBrowserInterceptor.class);
      BlueskyContextHolder.setContext("alpha");

      assertThatThrownBy(() -> preHandle(interceptor, "/page", IE8))
          .isInstanceOfSatisfying(
              BlueskyException.class,
              e ->
                  assertThat(e.getErrorCode())
                      .isEqualTo(NotSupportedBrowserInterceptor.ERROR_CODE));
      assertThat(preHandle(interceptor, "/page", "Mozilla/5.0 Chrome/130.0")).isTrue();
      assertThat(preHandle(interceptor, "/page", null)).isTrue();
      // 기본 제외 경로 - 오류 화면 · 정적 자원은 그대로 보낸다
      assertThat(preHandle(interceptor, "/css/site.css", IE8)).isTrue();
      assertThat(preHandle(interceptor, "/error", IE8)).isTrue();
    });
  }

  @Test
  void passesOldIeOnModuleWithCheckOff() {
    contextRunner.run(context -> {
      var interceptor = context.getBean(NotSupportedBrowserInterceptor.class);
      BlueskyContextHolder.setContext("beta");

      assertThat(preHandle(interceptor, "/page", IE8)).isTrue();
    });
  }

  private static boolean preHandle(
      NotSupportedBrowserInterceptor interceptor, String uri, String userAgent) {
    var request = new MockHttpServletRequest("GET", uri);
    if (userAgent != null) {
      request.addHeader(HttpHeaders.USER_AGENT, userAgent);
    }
    return interceptor.preHandle(request, new MockHttpServletResponse(), new Object());
  }
}
