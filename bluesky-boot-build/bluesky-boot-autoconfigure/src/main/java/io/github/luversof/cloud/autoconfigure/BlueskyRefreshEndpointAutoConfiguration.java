package io.github.luversof.cloud.autoconfigure;

import org.springframework.boot.actuate.autoconfigure.endpoint.EndpointAutoConfiguration;
import org.springframework.boot.actuate.autoconfigure.endpoint.condition.ConditionalOnAvailableEndpoint;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.health.contributor.Health;
import org.springframework.cloud.autoconfigure.RefreshAutoConfiguration.RefreshProperties;
import org.springframework.cloud.context.scope.refresh.RefreshScope;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;

import io.github.luversof.cloud.context.refresh.BlueskyPropertiesRefresher;
import io.github.luversof.cloud.endpoint.BlueskyRefreshEndpoint;

@AutoConfiguration("blueskyCloudRefreshEndpointAutoConfiguration")
@ConditionalOnClass({RefreshScope.class, EndpointAutoConfiguration.class, Health.class})
// 켜는 앱만 - 기본으로 켜져 있으면 actuator 를 전부 노출한 앱에서 누구나 POST 로 설정을 다시 읽게 할 수 있었다
@ConditionalOnProperty(
    prefix = "bluesky-boot.cloud.refresh",
    name = "enabled",
    havingValue = "true")
public class BlueskyRefreshEndpointAutoConfiguration {

  @Bean
  BlueskyPropertiesRefresher blueskyPropertiesRefresher(
      ConfigurableApplicationContext context, RefreshScope scope, RefreshProperties properties) {
    return new BlueskyPropertiesRefresher(context, scope, properties);
  }

  @Bean
  @ConditionalOnAvailableEndpoint
  BlueskyRefreshEndpoint blueskyRefreshEndpoint(
      BlueskyPropertiesRefresher blueskyPropertiesRefresher) {
    return new BlueskyRefreshEndpoint(blueskyPropertiesRefresher);
  }
}
