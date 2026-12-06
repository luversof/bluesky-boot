package io.github.luversof.boot.web.servlet.i18n;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/** setLocale(null) 은 기본값으로 되돌리기다 - 예전엔 localeContext.getLocale() 에서 NPE 로 500 이 났다. */
class BlueskyLocaleContextResolverTest {

  @Test
  void nullLocaleClearsResolvedLocaleWithoutError() {
    var resolver = new BlueskyLocaleContextResolver(Map.of());
    var request = new MockHttpServletRequest();
    request.setAttribute(BlueskyLocaleContextResolver.LOCALE_REQUEST_ATTRIBUTE_NAME, Locale.KOREA);

    resolver.setLocale(request, new MockHttpServletResponse(), null);
    resolver.setLocaleContext(request, new MockHttpServletResponse(), () -> null);

    assertThat(request.getAttribute(BlueskyLocaleContextResolver.LOCALE_REQUEST_ATTRIBUTE_NAME))
        .isNull();
  }
}
