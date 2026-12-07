package io.github.luversof.boot.autoconfigure.web.servlet;

import java.util.Map;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.DispatcherServlet;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.view.json.JacksonJsonView;

import io.github.luversof.boot.autoconfigure.web.servlet.error.CoreMvcExceptionHandler;
import io.github.luversof.boot.context.i18n.LocaleProperties;
import io.github.luversof.boot.web.CookieGroupProperties;
import io.github.luversof.boot.web.CookieModuleProperties;
import io.github.luversof.boot.web.CookieProperties;
import io.github.luversof.boot.web.DomainModuleProperties;
import io.github.luversof.boot.web.ExternalCookieGroupProperties;
import io.github.luversof.boot.web.ExternalCookieModuleProperties;
import io.github.luversof.boot.web.ExternalCookieProperties;
import io.github.luversof.boot.web.LocaleContextResolverGroupProperties;
import io.github.luversof.boot.web.LocaleContextResolverModuleProperties;
import io.github.luversof.boot.web.LocaleContextResolverProperties;
import io.github.luversof.boot.web.LocaleResolveHandlerGroupProperties;
import io.github.luversof.boot.web.LocaleResolveHandlerModuleProperties;
import io.github.luversof.boot.web.LocaleResolveHandlerProperties;
import io.github.luversof.boot.web.servlet.filter.BlueskyContextHolderFilter;
import io.github.luversof.boot.web.servlet.i18n.BlueskyLocaleContextResolver;
import io.github.luversof.boot.web.servlet.i18n.LocaleResolveHandler;
import io.github.luversof.boot.web.servlet.i18n.handler.AcceptHeaderLocaleResolveHandler;
import io.github.luversof.boot.web.servlet.i18n.handler.CookieLocaleResolveHandler;
import io.github.luversof.boot.web.servlet.interceptor.NotSupportedBrowserInterceptor;
import io.github.luversof.boot.web.servlet.support.AddPathPatternModuleNameResolver;
import io.github.luversof.boot.web.servlet.support.DomainAddPathPatternModuleNameResolver;
import io.github.luversof.boot.web.servlet.support.DomainModuleNameResolver;
import io.github.luversof.boot.web.servlet.support.ModuleNameResolver;

/**
 * {@link EnableAutoConfiguration Auto-configuration} for WebMvc support.
 *
 * @author bluesky
 */
@AutoConfiguration(
    value = "blueskyBootWebMvcAutoConfiguration",
    before = org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration.class)
@ConditionalOnWebApplication(type = Type.SERVLET)
@EnableConfigurationProperties({
  LocaleContextResolverProperties.class,
  LocaleContextResolverModuleProperties.class,
  LocaleContextResolverGroupProperties.class
})
public class WebMvcAutoConfiguration {

  @Bean
  JacksonJsonView jsonView() {
    return new JacksonJsonView();
  }

  @Bean
  BlueskyContextHolderFilter blueskyContextHolderFilter(ModuleNameResolver moduleNameResolver) {
    return new BlueskyContextHolderFilter(moduleNameResolver);
  }

  /** 켜고 끄는 것은 모듈별 bluesky-boot.web.check-not-supported-browser 가 요청마다 정한다. */
  @Bean
  NotSupportedBrowserInterceptor notSupportedBrowserInterceptor() {
    return new NotSupportedBrowserInterceptor();
  }

  @Bean
  WebMvcConfigurer notSupportedBrowserWebMvcConfigurer(
      NotSupportedBrowserInterceptor notSupportedBrowserInterceptor) {
    return new WebMvcConfigurer() {
      @Override
      public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(notSupportedBrowserInterceptor);
      }
    };
  }

  @Bean
  @ConditionalOnMissingBean
  @ConditionalOnProperty(
      prefix = "bluesky-boot.core",
      name = "resolve-type",
      havingValue = "domain",
      matchIfMissing = true)
  ModuleNameResolver domainModuleNameResolver(DomainModuleProperties domainModuleProperties) {
    return new DomainModuleNameResolver(domainModuleProperties);
  }

  @Bean
  @ConditionalOnMissingBean
  @ConditionalOnProperty(
      prefix = "bluesky-boot.core",
      name = "resolve-type",
      havingValue = "add-path-pattern")
  ModuleNameResolver addPathPatternModuleNameResolver(
      DomainModuleProperties domainModuleProperties) {
    return new AddPathPatternModuleNameResolver(domainModuleProperties);
  }

  @Bean
  @ConditionalOnMissingBean
  @ConditionalOnProperty(
      prefix = "bluesky-boot.core",
      name = "resolve-type",
      havingValue = "domain-add-path-pattern")
  ModuleNameResolver domainAddPathPatternModuleNameResolver(
      DomainModuleProperties domainModuleProperties) {
    return new DomainAddPathPatternModuleNameResolver(domainModuleProperties);
  }

  @Bean
  @ConditionalOnMissingBean
  CoreMvcExceptionHandler coreMvcExceptionHandler() {
    return new CoreMvcExceptionHandler();
  }

  @Bean(LocaleResolveHandlerProperties.ACCEPT_HEADER_BEAN_NAME)
  @ConfigurationProperties(LocaleResolveHandlerProperties.ACCEPT_HEADER_PREFIX)
  LocaleResolveHandlerProperties acceptHeaderLocaleResolveHandlerProperties() {
    return new LocaleResolveHandlerProperties();
  }

  @Bean
  @ConfigurationProperties(LocaleResolveHandlerProperties.ACCEPT_HEADER_PREFIX)
  LocaleResolveHandlerModuleProperties acceptHeaderLocaleResolveHandlerModuleProperties(
      @Qualifier(LocaleResolveHandlerProperties.ACCEPT_HEADER_BEAN_NAME)
          LocaleResolveHandlerProperties localeResolveHandlerProperties) {
    return new LocaleResolveHandlerModuleProperties(localeResolveHandlerProperties);
  }

  @Bean
  @ConfigurationProperties(LocaleResolveHandlerProperties.ACCEPT_HEADER_PREFIX)
  LocaleResolveHandlerGroupProperties acceptHeaderLocaleResolveHandlerGroupProperties(
      @Qualifier(LocaleResolveHandlerProperties.ACCEPT_HEADER_BEAN_NAME)
          LocaleResolveHandlerProperties localeResolveHandlerProperties) {
    return new LocaleResolveHandlerGroupProperties(localeResolveHandlerProperties);
  }

  @Bean(AcceptHeaderLocaleResolveHandler.DEFAULT_BEAN_NAME)
  AcceptHeaderLocaleResolveHandler acceptHeaderLocaleResolveHandler() {
    return new AcceptHeaderLocaleResolveHandler(
        LocaleProperties.DEFAULT_BEAN_NAME, LocaleResolveHandlerProperties.ACCEPT_HEADER_BEAN_NAME);
  }

  @EnableConfigurationProperties({
    CookieProperties.class,
    CookieModuleProperties.class,
    CookieGroupProperties.class
  })
  @Configuration(proxyBeanMethods = false)
  //	@ConditionalOnProperty(prefix = "bluesky-boot.web.cookie", name = "enabled", havingValue =
  // "true")
  public static class WebMvcCookieConfiguration {

    @Bean(LocaleResolveHandlerProperties.COOKIE_BEAN_NAME)
    @ConfigurationProperties(LocaleResolveHandlerProperties.COOKIE_PREFIX)
    LocaleResolveHandlerProperties cookieLocaleResolveHandlerProperties() {
      return new LocaleResolveHandlerProperties();
    }

    @Bean
    @ConfigurationProperties(LocaleResolveHandlerProperties.COOKIE_PREFIX)
    LocaleResolveHandlerModuleProperties cookieLocaleResolveHandlerModuleProperties(
        @Qualifier(LocaleResolveHandlerProperties.COOKIE_BEAN_NAME)
            LocaleResolveHandlerProperties localeContextResolveHandlerProperties) {
      return new LocaleResolveHandlerModuleProperties(localeContextResolveHandlerProperties);
    }

    @Bean
    @ConfigurationProperties(LocaleResolveHandlerProperties.COOKIE_PREFIX)
    LocaleResolveHandlerGroupProperties cookieLocaleResolveHandlerGroupProperties(
        @Qualifier(LocaleResolveHandlerProperties.COOKIE_BEAN_NAME)
            LocaleResolveHandlerProperties localeContextResolveHandlerProperties) {
      return new LocaleResolveHandlerGroupProperties(localeContextResolveHandlerProperties);
    }

    @Bean(CookieLocaleResolveHandler.DEFAULT_BEAN_NAME)
    CookieLocaleResolveHandler cookieLocaleResolveHandler() {
      return new CookieLocaleResolveHandler(
          LocaleProperties.DEFAULT_BEAN_NAME,
          CookieProperties.DEFAULT_BEAN_NAME,
          LocaleResolveHandlerProperties.COOKIE_BEAN_NAME);
    }
  }

  @EnableConfigurationProperties({
    ExternalCookieProperties.class,
    ExternalCookieModuleProperties.class,
    ExternalCookieGroupProperties.class
  })
  @Configuration(proxyBeanMethods = false)
  //	@ConditionalOnProperty(prefix = "bluesky-boot.web.other-cookie", name = "enabled",
  // havingValue = "true")
  public static class WebMvcExternalCookieConfiguration {

    @Bean(LocaleResolveHandlerProperties.EXTERNAL_COOKIE_BEAN_NAME)
    @ConfigurationProperties(LocaleResolveHandlerProperties.EXTERNAL_COOKIE_PREFIX)
    LocaleResolveHandlerProperties externalCookieLocaleResolveHandlerProperties() {
      return new LocaleResolveHandlerProperties();
    }

    @Bean
    @ConfigurationProperties(LocaleResolveHandlerProperties.EXTERNAL_COOKIE_PREFIX)
    LocaleResolveHandlerModuleProperties externalCookieLocaleResolveHandlerModuleProperties(
        @Qualifier(LocaleResolveHandlerProperties.EXTERNAL_COOKIE_BEAN_NAME)
            LocaleResolveHandlerProperties localeResolveHandlerProperties) {
      return new LocaleResolveHandlerModuleProperties(localeResolveHandlerProperties);
    }

    @Bean
    @ConfigurationProperties(LocaleResolveHandlerProperties.EXTERNAL_COOKIE_PREFIX)
    LocaleResolveHandlerGroupProperties externalCookieLocaleResolveHandlerGroupProperties(
        @Qualifier(LocaleResolveHandlerProperties.EXTERNAL_COOKIE_BEAN_NAME)
            LocaleResolveHandlerProperties localeResolveHandlerProperties) {
      return new LocaleResolveHandlerGroupProperties(localeResolveHandlerProperties);
    }

    @Bean
    CookieLocaleResolveHandler externalCookieLocaleResolveHandler() {
      return new CookieLocaleResolveHandler(
          LocaleProperties.EXTERNAL_LOCALE_BEAN_NAME,
          CookieProperties.EXTERNAL_COOKIE_BEAN_NAME,
          LocaleResolveHandlerProperties.EXTERNAL_COOKIE_BEAN_NAME);
    }
  }

  @Bean(DispatcherServlet.LOCALE_RESOLVER_BEAN_NAME)
  @ConditionalOnMissingBean(name = DispatcherServlet.LOCALE_RESOLVER_BEAN_NAME)
  LocaleResolver localeResolver(Map<String, LocaleResolveHandler> localeResolveHandlers) {
    return new BlueskyLocaleContextResolver(localeResolveHandlers);
  }
}
