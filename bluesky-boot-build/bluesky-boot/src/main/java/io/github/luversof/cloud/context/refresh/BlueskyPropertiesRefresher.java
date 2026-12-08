package io.github.luversof.cloud.context.refresh;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

import org.springframework.cloud.autoconfigure.RefreshAutoConfiguration;
import org.springframework.cloud.context.config.ContextRefreshedWithApplicationEvent;
import org.springframework.cloud.context.refresh.ConfigDataContextRefresher;
import org.springframework.cloud.context.scope.refresh.RefreshScope;
import org.springframework.context.ApplicationListener;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.EnumerablePropertySource;
import org.springframework.util.ReflectionUtils;
import org.springframework.util.SerializationUtils;

import io.github.luversof.boot.context.BlueskyBootContextHolder;
import io.github.luversof.boot.core.BlueskyGroupProperties;
import io.github.luversof.boot.core.BlueskyModuleProperties;
import io.github.luversof.boot.core.BlueskyProperties;
import io.github.luversof.boot.core.BlueskyRefreshProperties;
import io.github.luversof.boot.core.CoreBaseProperties;
import io.github.luversof.boot.core.CoreGroupProperties;
import io.github.luversof.boot.core.CoreModuleProperties;
import io.github.luversof.boot.core.CoreProperties;
import io.github.luversof.boot.core.ModuleInfo;

/**
 * actuator endpoint refresh를 약간 수정하여 Environment 변경 적용 후 BlueskyProperties 갱신 처리 refresh endpoint의
 * ContextRefresher 빈과 중복 선언되면 안되기 때문에 내부 변수로 새로 생성하여 사용
 */
public class BlueskyPropertiesRefresher
    implements ApplicationListener<ContextRefreshedWithApplicationEvent> {

  private final ConfigurableApplicationContext context;

  private ContextRefreshedWithApplicationEvent event;

  private final ConfigDataContextRefresher configDataContextRefresher;

  /**
   * refresh는 dependency 참조를 기준으로 수행하지 않아 참조된 bean이 먼저 생성되는 보장이 없음 우선 호출해야 할 대상 목록을 지정하여 먼저 refresh
   * 처리
   */
  private final List<String> beanNameList =
      List.of(
          CoreBaseProperties.BEAN_NAME,
          CoreProperties.BEAN_NAME,
          CoreGroupProperties.BEAN_NAME,
          CoreModuleProperties.BEAN_NAME);

  public BlueskyPropertiesRefresher(
      ConfigurableApplicationContext context,
      RefreshScope scope,
      RefreshAutoConfiguration.RefreshProperties properties) {

    this.context = context;

    this.configDataContextRefresher =
        new ConfigDataContextRefresher(context, scope, properties) {

          @Override
          public synchronized Set<String> refresh() {
            onApplicationEvent(getEvent());

            return refreshEnvironment();
          }

          /**
           * 바뀐 키만 계산한다. EnvironmentChangeEvent 는 발행하지 않는다 - 발행하면 모든 @ConfigurationProperties 가 다시
           * 바인딩돼 refresh 만큼 무거워진다.
           */
          @Override
          public synchronized Set<String> refreshEnvironment() {
            var before = currentProperties();
            updateEnvironment();
            var after = currentProperties();
            var keys = new TreeSet<>(before.keySet());
            keys.addAll(after.keySet());
            keys.removeIf(key -> Objects.equals(before.get(key), after.get(key)));
            return keys;
          }

          /** 우선순위가 높은 source 의 값이 남는다. 값은 문자열로 맞춘다(설정 트리 값은 같은 내용이어도 equals 가 다르다). */
          private Map<String, Object> currentProperties() {
            var result = new HashMap<String, Object>();
            for (var source : getContext().getEnvironment().getPropertySources()) {
              if (standardSources.contains(source.getName())
                  || !(source instanceof EnumerablePropertySource<?> enumerable)) {
                continue;
              }
              for (var key : enumerable.getPropertyNames()) {
                var value = enumerable.getProperty(key);
                result.putIfAbsent(
                    key, value instanceof CharSequence text ? text.toString() : value);
              }
            }
            return result;
          }
        };
  }

  @Override
  public void onApplicationEvent(ContextRefreshedWithApplicationEvent event) {
    this.event = event;
  }

  private ContextRefreshedWithApplicationEvent getEvent() {
    return this.event;
  }

  /**
   * synchronized: 두 refresh 가 겹치면 복원 · 재적재 단계가 섞였다. Environment 갱신(설정 서버 I/O)은 빈을 초기값으로 되돌리기 전에 끝내
   * 요청이 덜 만든 값을 보는 구간을 줄이고, 재적재가 실패하면 직전 상태로 되돌린다(예전엔 다음 성공 refresh 까지 반쯤 만든 상태로 남았다).
   */
  public synchronized Set<String> refresh() {
    var keys = this.configDataContextRefresher.refresh();
    var backup = new Backup(context);
    try {
      restoreInitialProperties();
      reloadPropertiesAll();
    } catch (RuntimeException e) {
      backup.restore(context);
      throw e;
    }
    return keys;
  }

  /**
   * 최초 properties 설정 복원. getter/setter 가 아니라 필드로 복사한다 - setModuleInfo(String) 처럼 타입이 다른 setter 는
   * BeanUtils.copyProperties 가 건너뛰어, 설정에서 지운 값이 refresh 뒤에도 남았다
   */
  private void restoreInitialProperties() {
    BlueskyBootContextHolder.getContext()
        .getInitialBlueskyRefreshPropertiesMap()
        .forEach((key, value) ->
            ReflectionUtils.shallowCopyFieldState(
                SerializationUtils.clone(value),
                context.getBean(key, BlueskyRefreshProperties.class)));
  }

  /** refresh 직전 상태: 각 properties 빈의 복사본과 BlueskyBootContext 의 모듈 · 그룹 정보. */
  private static final class Backup {

    private final Map<String, BlueskyRefreshProperties> beans = new HashMap<>();
    private final Set<String> moduleNames;
    private final ModuleInfo parentModuleInfo;
    private final Map<String, ModuleInfo> moduleInfoMap;
    private final Map<String, List<String>> moduleGroups;
    private final Map<String, ModuleInfo> groupModuleInfoMap;

    private Backup(ConfigurableApplicationContext context) {
      for (var beanName : context.getBeanNamesForType(BlueskyRefreshProperties.class)) {
        beans.put(
            beanName,
            SerializationUtils.clone(context.getBean(beanName, BlueskyRefreshProperties.class)));
      }
      var bootContext = BlueskyBootContextHolder.getContext();
      moduleNames = Set.copyOf(bootContext.getModuleNames());
      parentModuleInfo = bootContext.getParentModuleInfo();
      moduleInfoMap = Map.copyOf(bootContext.getModuleInfoMap());
      moduleGroups = Map.copyOf(bootContext.getModuleGroups());
      groupModuleInfoMap = Map.copyOf(bootContext.getGroupModuleInfoMap());
    }

    private void restore(ConfigurableApplicationContext context) {
      var beanFactory = context.getAutowireCapableBeanFactory();
      beans.forEach((beanName, copy) -> {
        var bean = context.getBean(beanName, BlueskyRefreshProperties.class);
        ReflectionUtils.shallowCopyFieldState(copy, bean);
        // 복사본의 parent 는 역직렬화된 사본이라 parent 를 다시 주입한다(이름으로 찾을 때 parent 를 동일성으로 비교한다)
        beanFactory.autowireBean(bean);
      });
      var bootContext = BlueskyBootContextHolder.getContext();
      bootContext.clear();
      bootContext.getModuleNames().addAll(moduleNames);
      bootContext.setParentModuleInfo(parentModuleInfo);
      bootContext.getModuleInfoMap().putAll(moduleInfoMap);
      bootContext.getModuleGroups().putAll(moduleGroups);
      bootContext.getGroupModuleInfoMap().putAll(groupModuleInfoMap);
    }
  }

  /**
   * blueskyProperties 갱신 처리 우선 갱신 해야 하는 3개를 먼저 갱신 처리한 후 나머지는 순차 갱신 처리한다. 만약 더 잘 구성하고 싶다면 bean의
   * dependency를 참조해서 순서를 구성해야 하지만 참조 빈이 갱신되지 않으므로 이는 추후 개선이 필요하다.
   *
   * @param keys
   */
  private void reloadPropertiesAll() {
    beanNameList.forEach(this::reloadProperties);

    reloadProperties(BlueskyProperties.class);
    reloadProperties(BlueskyGroupProperties.class);
    reloadProperties(BlueskyModuleProperties.class);
  }

  private <T extends BlueskyRefreshProperties> void reloadProperties(Class<T> type) {
    String[] blueskyPropertiesBeanNames = context.getBeanNamesForType(type);
    for (var beanName : blueskyPropertiesBeanNames) {
      if (beanNameList.contains(beanName)) {
        continue;
      }
      reloadProperties(beanName);
    }
  }

  private void reloadProperties(String beanName) {
    var targetPropertiesBean = context.getBean(beanName, BlueskyRefreshProperties.class);
    var beanFactory = context.getAutowireCapableBeanFactory();
    beanFactory.autowireBean(targetPropertiesBean);
    beanFactory.initializeBean(targetPropertiesBean, beanName);
  }
}
