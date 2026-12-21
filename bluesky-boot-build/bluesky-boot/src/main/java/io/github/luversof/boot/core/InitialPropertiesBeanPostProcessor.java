package io.github.luversof.boot.core;

import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.PriorityOrdered;

/**
 * refresh 가 되돌릴 초기값을 설정이 바인딩되기 전에 저장한다. 바인딩 뒤(afterPropertiesSet)에 저장하면 시작 때 있던 설정이 초기값에 섞여, 그 설정을
 * 지워도 refresh 뒤에 남았다.
 */
public class InitialPropertiesBeanPostProcessor implements BeanPostProcessor, PriorityOrdered {

  /** ConfigurationPropertiesBindingPostProcessor(HIGHEST_PRECEDENCE + 1) 보다 먼저 */
  @Override
  public int getOrder() {
    return Ordered.HIGHEST_PRECEDENCE;
  }

  @Override
  public Object postProcessBeforeInitialization(Object bean, String beanName) {
    if (bean instanceof BlueskyRefreshProperties properties) {
      properties.storeInitialProperties();
    }
    return bean;
  }
}
