package io.github.luversof.boot.core;

import java.util.Arrays;

import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.util.StringUtils;

/**
 * BlueskyProperties bean dependencies 설정 - 모든 BlueskyProperties는 CoreProperties 의존
 * (CoreBaseProperties 제외) - CoreProperties는 CoreBaseProperties 의존
 */
public class BlueskyPropertiesBeanFactoryPostProcessor implements BeanFactoryPostProcessor {

  @Override
  public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory)
      throws BeansException {

    addDependsOn(beanFactory, CoreProperties.BEAN_NAME, CoreBaseProperties.BEAN_NAME);

    for (String beanName : beanFactory.getBeanNamesForType(BlueskyProperties.class)) {
      if (beanName.equals(CoreBaseProperties.BEAN_NAME)
          || beanName.equals(CoreProperties.BEAN_NAME)) {
        continue;
      }
      addDependsOn(beanFactory, beanName, CoreProperties.BEAN_NAME);
    }
  }

  /**
   * 기존 dependsOn 에 더한다 - setDependsOn 은 앱이 단 @DependsOn 을 지웠고, 그룹이 여럿이면 마지막 그룹만 남았다. 정의 없이
   * registerSingleton 된 빈은 건너뛴다.
   */
  static void addDependsOn(
      ConfigurableListableBeanFactory beanFactory, String beanName, String dependsOnBeanName) {
    if (!beanFactory.containsBeanDefinition(beanName)) {
      return;
    }
    var beanDefinition = beanFactory.getBeanDefinition(beanName);
    var dependsOn = beanDefinition.getDependsOn();
    if (dependsOn != null && Arrays.asList(dependsOn).contains(dependsOnBeanName)) {
      return;
    }
    beanDefinition.setDependsOn(StringUtils.addStringToArray(dependsOn, dependsOnBeanName));
  }
}
