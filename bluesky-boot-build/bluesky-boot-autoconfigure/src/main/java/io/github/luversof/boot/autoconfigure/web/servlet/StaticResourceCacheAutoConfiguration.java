package io.github.luversof.boot.autoconfigure.web.servlet;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;
import org.springframework.web.filter.ShallowEtagHeaderFilter;

import jakarta.servlet.Servlet;

/**
 * {@link EnableAutoConfiguration Auto-configuration} for {@link StaticResourceCacheFilter}. Off by
 * default: the files under these paths must be public, because the filter hides the session cookie.
 */
@AutoConfiguration("blueskyBootStaticResourceCacheAutoConfiguration")
@ConditionalOnClass({Servlet.class, ShallowEtagHeaderFilter.class})
@ConditionalOnWebApplication(type = Type.SERVLET)
@ConditionalOnProperty(
    prefix = "bluesky-boot.web.static-resource-cache",
    name = "enabled",
    havingValue = "true")
public class StaticResourceCacheAutoConfiguration {

  @Bean
  FilterRegistrationBean<StaticResourceCacheFilter> staticResourceCacheFilter(
      @Value("${server.servlet.session.cookie.name:SESSION}") String sessionCookieName) {
    var registration =
        new FilterRegistrationBean<>(new StaticResourceCacheFilter(sessionCookieName));
    registration.addUrlPatterns(
        "/main.css", "/favicon.ico", "/css/*", "/js/*", "/fonts/*", "/webjars/*");
    // before the session and security filters
    registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
    return registration;
  }
}
