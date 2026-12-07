package io.github.luversof.boot.autoconfigure.web.servlet;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import io.github.luversof.boot.autoconfigure.context.i18n.LocaleAutoConfiguration;
import io.github.luversof.boot.autoconfigure.core.CoreAutoConfiguration;
import io.github.luversof.boot.autoconfigure.web.WebAutoConfiguration;
import io.github.luversof.boot.context.BlueskyApplicationContextInitializer;
import io.github.luversof.boot.context.BlueskyBootContextHolder;
import io.github.luversof.boot.web.servlet.i18n.LocaleResolveInfoContainer;
import io.github.luversof.boot.web.servlet.i18n.handler.AcceptHeaderLocaleResolveHandler;
import io.github.luversof.boot.web.servlet.i18n.handler.CookieLocaleResolveHandler;
import jakarta.servlet.http.Cookie;

/** 자동 구성된 locale handler 가 자기 properties 를 찾아 locale 을 고르는지 본다. */
class LocaleResolveHandlerTests {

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
              "bluesky-boot.locale.enabled-locales=ko_KR,en_US",
              "bluesky-boot.web.cookie.name=LOCALE");

  @BeforeEach
  void clearSharedContext() {
    // BlueskyBootContext 는 JVM 전체에 하나라 앞선 시험의 모듈 이름이 남는다
    var context = BlueskyBootContextHolder.getContext();
    context.getModuleNames().clear();
    context.getModuleGroups().clear();
    context.getModuleInfoMap().clear();
    context.getGroupModuleInfoMap().clear();
    context.getInitialBlueskyRefreshPropertiesMap().clear();
    context.setParentModuleInfo(null);
  }

  @Test
  void cookieHandlerResolvesLocaleFromCookie() {
    contextRunner
        .withPropertyValues(
            "bluesky-boot.web.locale.resolve-handler.cookie.locale-resolve-info-condition=cookie")
        .run(context -> {
          var request = new MockHttpServletRequest();
          request.setCookies(new Cookie("LOCALE", "en-US"));
          var container = new LocaleResolveInfoContainer();

          context
              .getBean(
                  CookieLocaleResolveHandler.DEFAULT_BEAN_NAME, CookieLocaleResolveHandler.class)
              .resolveLocale(request, container);

          assertThat(container.getResolveList().getFirst().getResolveLocale()).isEqualTo(Locale.US);
        });
  }

  /** max-age · path 를 주지 않아도 locale 을 바꿀 수 있다 - 예전엔 500 이었고, path 가 없으면 요청 경로 아래에만 쿠키가 갔다. */
  @Test
  void setLocaleWithoutMaxAgeOrPathWritesSessionCookieAtRoot() {
    contextRunner
        .withPropertyValues(
            "bluesky-boot.web.locale.resolve-handler.cookie.locale-resolve-info-condition=cookie")
        .run(context -> {
          var request = new MockHttpServletRequest("POST", "/user/locale");
          var response = new MockHttpServletResponse();

          context
              .getBean(
                  CookieLocaleResolveHandler.DEFAULT_BEAN_NAME, CookieLocaleResolveHandler.class)
              .setLocale(request, response, Locale.US, new LocaleResolveInfoContainer());

          assertThat(response.getHeader(HttpHeaders.SET_COOKIE))
              .startsWith("LOCALE=en-US")
              .contains("Path=/")
              .doesNotContain("Max-Age");
        });
  }

  /** 쿠키 값이 고른 locale 과 같으면 Set-Cookie 를 다시 붙이지 않는다. */
  @Test
  void resolveLocaleDoesNotRewriteSameCookie() {
    contextRunner
        .withPropertyValues(
            "bluesky-boot.web.locale.resolve-handler.cookie.locale-resolve-info-condition=cookie")
        .run(context -> {
          var request = new MockHttpServletRequest();
          request.setCookies(new Cookie("LOCALE", "en-US"));
          var response = new MockHttpServletResponse();
          RequestContextHolder.setRequestAttributes(
              new ServletRequestAttributes(request, response));
          try {
            context
                .getBean(
                    CookieLocaleResolveHandler.DEFAULT_BEAN_NAME, CookieLocaleResolveHandler.class)
                .resolveLocale(request, new LocaleResolveInfoContainer());
          } finally {
            RequestContextHolder.resetRequestAttributes();
          }

          assertThat(response.getHeader(HttpHeaders.SET_COOKIE)).isNull();
        });
  }

  /** Accept-Language: * 는 고를 locale 이 없다 - 예전엔 서버 JVM 기본 locale 이 뽑혔다. */
  @Test
  void acceptHeaderWildcardResolvesNothing() {
    contextRunner.run(context -> {
      var request = new MockHttpServletRequest();
      request.addHeader(HttpHeaders.ACCEPT_LANGUAGE, "*");
      var container = new LocaleResolveInfoContainer();

      context.getBean(AcceptHeaderLocaleResolveHandler.class).resolveLocale(request, container);

      assertThat(container.getResolveList().getFirst().getRequestLocale()).isNull();
    });
  }

  /** locale-resolve-info-condition 을 주지 않아도 정확히 맞는 locale 은 고른다. */
  @Test
  void acceptHeaderHandlerWorksWithoutCondition() {
    contextRunner.run(context -> {
      var request = new MockHttpServletRequest();
      request.addHeader(HttpHeaders.ACCEPT_LANGUAGE, "en-US");
      request.addPreferredLocale(Locale.US);
      var container = new LocaleResolveInfoContainer();

      context.getBean(AcceptHeaderLocaleResolveHandler.class).resolveLocale(request, container);

      assertThat(container.getResolveList().getFirst().getResolveLocale()).isEqualTo(Locale.US);
    });
  }
}
