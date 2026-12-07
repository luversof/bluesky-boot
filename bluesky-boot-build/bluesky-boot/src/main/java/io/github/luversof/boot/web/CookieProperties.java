package io.github.luversof.boot.web;

import java.time.Duration;
import java.time.temporal.ChronoUnit;

import org.springframework.beans.factory.BeanNameAware;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.convert.DurationUnit;

import io.github.luversof.boot.core.AbstractBlueskyProperties;
import io.github.luversof.boot.core.ModuleInfo;

@ConfigurationProperties(prefix = CookieProperties.PREFIX)
public class CookieProperties extends AbstractBlueskyProperties<CookieProperties>
    implements BeanNameAware {

  private static final long serialVersionUID = 1L;

  public static final String PREFIX = "bluesky-boot.web.cookie";

  public static final String DEFAULT_BEAN_NAME =
      "bluesky-boot.web.cookie-io.github.luversof.boot.web.CookieProperties";
  public static final String EXTERNAL_COOKIE_BEAN_NAME =
      "bluesky-boot.web.external-cookie-io.github.luversof.boot.web.ExternalCookieProperties";

  private String beanName;

  private String name;

  @DurationUnit(ChronoUnit.SECONDS)
  private Duration maxAge;

  private String domain;

  private String path;

  private Boolean secure;

  private Boolean httpOnly;

  private String sameSite;

  public CookieProperties() {}

  @Override
  public String getBeanName() {
    return beanName;
  }

  @Override
  public void setBeanName(String beanName) {
    this.beanName = beanName;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public Duration getMaxAge() {
    return maxAge;
  }

  public void setMaxAge(Duration maxAge) {
    this.maxAge = maxAge;
  }

  public String getDomain() {
    return domain;
  }

  public void setDomain(String domain) {
    this.domain = domain;
  }

  public String getPath() {
    return path;
  }

  public void setPath(String path) {
    this.path = path;
  }

  public Boolean getSecure() {
    return secure;
  }

  public void setSecure(Boolean secure) {
    this.secure = secure;
  }

  public Boolean getHttpOnly() {
    return httpOnly;
  }

  public void setHttpOnly(Boolean httpOnly) {
    this.httpOnly = httpOnly;
  }

  public String getSameSite() {
    return sameSite;
  }

  public void setSameSite(String sameSite) {
    this.sameSite = sameSite;
  }

  @Override
  public String toString() {
    return "CookieProperties{"
        + "beanName='"
        + beanName
        + '\''
        + ", name='"
        + name
        + '\''
        + ", maxAge="
        + maxAge
        + ", domain='"
        + domain
        + '\''
        + ", path='"
        + path
        + '\''
        + ", secure="
        + secure
        + ", httpOnly="
        + httpOnly
        + ", sameSite='"
        + sameSite
        + '\''
        + '}';
  }

  @Override
  protected CookieProperties presetOf(ModuleInfo moduleInfo) {
    return moduleInfo.getCookieProperties();
  }

  /**
   * maxAge 가 없으면 쿠키 생성이 IllegalArgumentException(500)이었고, path 가 없으면 브라우저가 쿠키를 구운 요청의 경로 아래에만
   * 보냈다(/user/locale 에서 바꾼 locale 이 / 에서 풀렸다).
   */
  @Override
  protected void applyDefaults() {
    if (maxAge == null) {
      maxAge = Duration.ofSeconds(-1);
    }
    if (path == null) {
      path = "/";
    }
  }
}
