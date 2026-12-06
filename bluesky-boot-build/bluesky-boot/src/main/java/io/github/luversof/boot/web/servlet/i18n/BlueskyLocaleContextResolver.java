package io.github.luversof.boot.web.servlet.i18n;

import java.util.Locale;
import java.util.Map;

import org.springframework.context.i18n.LocaleContext;
import org.springframework.web.servlet.LocaleContextResolver;

import io.github.luversof.boot.context.BlueskyContextHolder;
import io.github.luversof.boot.web.LocaleContextResolverProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public class BlueskyLocaleContextResolver implements LocaleContextResolver {

  public static final String LOCALE_REQUEST_ATTRIBUTE_NAME =
      LocaleContextResolver.class.getName() + ".LOCALE";

  /** bean 이름 &rarr; handler. 예전에는 로케일을 물을 때마다 getBeansOfType 으로 다시 모았다. */
  private final Map<String, LocaleResolveHandler> localeResolveHandlers;

  public BlueskyLocaleContextResolver(Map<String, LocaleResolveHandler> localeResolveHandlers) {
    this.localeResolveHandlers = Map.copyOf(localeResolveHandlers);
  }

  @Override
  public LocaleContext resolveLocaleContext(HttpServletRequest request) {
    return () -> {
      if (request.getAttribute(LOCALE_REQUEST_ATTRIBUTE_NAME) != null) {
        return (Locale) request.getAttribute(LOCALE_REQUEST_ATTRIBUTE_NAME);
      }

      var localeResolveInfoContainer = new LocaleResolveInfoContainer();
      BlueskyContextHolder.getProperties(LocaleContextResolverProperties.class)
          .getLocaleResolveHandlerList(localeResolveHandlers)
          .forEach(x -> x.resolveLocale(request, localeResolveInfoContainer));

      var locale = localeResolveInfoContainer.getLocale();
      request.setAttribute(LOCALE_REQUEST_ATTRIBUTE_NAME, locale);

      return locale;
    };
  }

  @Override
  public void setLocaleContext(
      HttpServletRequest request, HttpServletResponse response, LocaleContext localeContext) {
    // null = 기본값으로(LocaleChangeInterceptor 의 ?locale= 빈 값 등) - 저장된 결과만 지우고 다음 resolve 에 맡긴다
    if (localeContext == null || localeContext.getLocale() == null) {
      request.removeAttribute(LOCALE_REQUEST_ATTRIBUTE_NAME);
      return;
    }
    var localeResolveInfoContainer = new LocaleResolveInfoContainer();
    BlueskyContextHolder.getProperties(LocaleContextResolverProperties.class)
        .getLocaleResolveHandlerList(localeResolveHandlers)
        .forEach(x ->
            x.setLocale(request, response, localeContext.getLocale(), localeResolveInfoContainer));

    request.setAttribute(LOCALE_REQUEST_ATTRIBUTE_NAME, localeResolveInfoContainer.getLocale());
  }
}
