package io.github.luversof.boot.autoconfigure.jdbc;

import java.util.HashMap;
import java.util.Map;

import javax.sql.DataSource;

import org.aspectj.weaver.Advice;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.PropertySource;
import org.springframework.jdbc.datasource.LazyConnectionDataSourceProxy;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;

import io.github.luversof.boot.jdbc.datasource.aspect.RoutingDataSourceAspect;
import io.github.luversof.boot.jdbc.datasource.controller.DataSourceDevCheckController;
import io.github.luversof.boot.jdbc.datasource.lookup.RoutingDataSource;

/**
 * {@link EnableAutoConfiguration Auto-configuration} for DataSource support.
 *
 * @author bluesky
 */
@AutoConfiguration(
    value = "blueskyBootDataSourceAutoConfiguration",
    before = org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration.class)
@EnableConfigurationProperties(DataSourceProperties.class)
@ConditionalOnClass({DataSource.class, EmbeddedDatabaseType.class})
@PropertySource(value = "classpath:jdbc/jdbc.properties", ignoreResourceNotFound = true)
@PropertySource(
    value = "classpath:jdbc/jdbc-${bluesky-boot-profile}.properties",
    ignoreResourceNotFound = true)
@ConditionalOnProperty(
    prefix = "bluesky-boot.datasource",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
public class DataSourceAutoConfiguration {

  private static final Logger log = LoggerFactory.getLogger(DataSourceAutoConfiguration.class);

  /**
   * DataSource 빈들을 lookup key(빈 이름)로 고르는 @Primary routingDataSource. 앱이 같은 이름의 빈을 직접 정의하면(예: 실행 중
   * 이름으로 connection 을 찾는 routing) 물러난다.
   */
  @Bean
  @Primary
  @ConditionalOnMissingBean(name = "routingDataSource")
  <T extends DataSource> DataSource routingDataSource(
      DataSourceProperties dataSourceProperties, @Nullable Map<String, T> dataSourceMap) {
    Map<Object, Object> targetDataSourceMap = new HashMap<>();
    if (dataSourceMap != null) {
      targetDataSourceMap.putAll(dataSourceMap);
    }

    var routingDataSource = new RoutingDataSource();
    routingDataSource.setTargetDataSources(targetDataSourceMap);
    // 모르는 lookupKey 는 오류로 - 기본값(true)이면 오타 난 키가 아무 DB(HashMap 첫 값)로 조용히 갔다(2026-10-28 감사).
    // 키가 없을 때(null)는 그대로 기본 DataSource 를 쓴다.
    routingDataSource.setLenientFallback(false);
    // defaultDataSource를 지정하지 않은 경우 첫번째 값 설정
    if (dataSourceProperties.getDefaultDatasource() == null && !targetDataSourceMap.isEmpty()) {
      routingDataSource.setDefaultTargetDataSource(targetDataSourceMap.values().toArray()[0]);
    } else {
      routingDataSource.setDefaultTargetDataSource(
          targetDataSourceMap.get(dataSourceProperties.getDefaultDatasource()));
    }
    routingDataSource.afterPropertiesSet();
    return new LazyConnectionDataSourceProxy(routingDataSource);
  }

  @Configuration(proxyBeanMethods = false)
  @ConditionalOnClass(Advice.class)
  static class AspectJDataSourceAutoConfiguration {

    @Bean
    RoutingDataSourceAspect routingDataSourceAspect(ApplicationContext applicationContext) {
      return new RoutingDataSourceAspect(applicationContext);
    }
  }

  @Bean
  @ConditionalOnProperty(prefix = "bluesky-boot.dev-check", name = "enabled", havingValue = "true")
  DataSourceDevCheckController dataSourceDevCheckController(
      @Qualifier("routingDataSource") DataSource blueskyRoutingDataSource) {
    return new DataSourceDevCheckController(blueskyRoutingDataSource);
  }
}
