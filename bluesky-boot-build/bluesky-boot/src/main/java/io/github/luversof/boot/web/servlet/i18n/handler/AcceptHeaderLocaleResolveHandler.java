package io.github.luversof.boot.web.servlet.i18n.handler;

import java.util.Locale;

import org.springframework.http.HttpHeaders;
import org.springframework.util.StringUtils;

import io.github.luversof.boot.web.servlet.i18n.LocaleResolveInfoContainer;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Handler for resolving the locale requested by AcceptHeader */
public class AcceptHeaderLocaleResolveHandler extends AbstractLocaleResolveHandler {

  /** default bean name of AcceptHeaderLocaleResolveHandler */
  public static final String DEFAULT_BEAN_NAME = "acceptHeaderLocaleResolveHandler";

  /**
   * When creating an AcceptHeaderLocaleResolveHandler, localePropertiesBeanName and
   * localeResolveHandlerPropertiesBeanName are required.
   *
   * @param localePropertiesBeanName Target localePropertiesBeanName
   * @param localeResolveHandlerPropertiesBeanName Target localeResolveHandlerPropertiesBeanName
   */
  public AcceptHeaderLocaleResolveHandler(
      String localePropertiesBeanName, String localeResolveHandlerPropertiesBeanName) {
    super(localePropertiesBeanName, localeResolveHandlerPropertiesBeanName);
  }

  @Override
  public void resolveLocale(
      HttpServletRequest request, LocaleResolveInfoContainer localeResolveInfoContainer) {
    var localeResolveInfo = createLocaleResolveInfo();
    var requestLocale = getRequestLocale(request);
    localeResolveInfo.setRequestLocale(requestLocale);

    setResolveLocale(localeResolveInfo, localeResolveInfoContainer);

    setRepresenatativeSupplier(localeResolveInfoContainer, localeResolveInfo);
    addLocaleResolveInfo(localeResolveInfoContainer, localeResolveInfo);
  }

  /**
   * request accept header에서 Locale을 구함 현재는 단일 Locale 반환으로 처리하고 있는데 만약 복수 처리가 필요하다면 관련하여
   * request.getLocales() 를 사용하는 처리로 개편 필요
   *
   * @param request
   * @return
   */
  private Locale getRequestLocale(HttpServletRequest request) {
    // 헤더가 없거나 비었거나 * 이면 고를 locale 이 없다 - 이때 request.getLocale() 은 서버 JVM 기본 locale 을 돌려줘 모듈
    // 기본값 대신 그것이 뽑혔다
    var acceptLanguage = request.getHeader(HttpHeaders.ACCEPT_LANGUAGE);
    if (!StringUtils.hasText(acceptLanguage) || "*".equals(acceptLanguage.trim())) {
      return null;
    }

    return request.getLocale(); // accept language header의 parse 된 첫번째 locale 반환. header가 없으면
    // Locale.getDefault() 반환
  }

  @Override
  public void setLocale(
      HttpServletRequest request,
      HttpServletResponse response,
      Locale locale,
      LocaleResolveInfoContainer localeResolveInfoContainer) {
    // DO NOTHING
  }
}
