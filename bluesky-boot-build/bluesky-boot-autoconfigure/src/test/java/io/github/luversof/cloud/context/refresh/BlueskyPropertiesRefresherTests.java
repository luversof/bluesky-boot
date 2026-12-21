package io.github.luversof.cloud.context.refresh;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.autoconfigure.RefreshAutoConfiguration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.MapPropertySource;

import io.github.luversof.boot.autoconfigure.core.CoreAutoConfiguration;
import io.github.luversof.boot.autoconfigure.uuid.UuidGeneratorAutoConfiguration;
import io.github.luversof.boot.context.BlueskyBootContextHolder;
import io.github.luversof.boot.core.CoreModuleProperties;
import io.github.luversof.boot.core.CoreProperties;
import io.github.luversof.boot.uuid.UuidGeneratorGroupProperties;
import io.github.luversof.boot.uuid.UuidGeneratorModuleProperties;
import io.github.luversof.boot.uuid.UuidGeneratorProperties;
import io.github.luversof.boot.uuid.UuidGeneratorProperties.UuidVersion;
import io.github.luversof.boot.web.DomainProperties;
import io.github.luversof.cloud.autoconfigure.BlueskyRefreshEndpointAutoConfiguration;

/**
 * Environment 값을 바꾸고 refresh 했을 때 properties 에 반영되는지 본다.
 *
 * <p>refresher 는 SpringApplication 이 발행하는 ContextRefreshedWithApplicationEvent 가 있어야 동작하므로
 * ApplicationContextRunner 대신 실제 SpringApplication 으로 띄운다.
 */
class BlueskyPropertiesRefresherTests {

  private static final String CORE_GROUP_KEY = "bluesky-boot.core.groups.g1.properties.key";

  private static final String UUID_GROUP_KEY = "bluesky-boot.uuid-generator.groups.g1.version";

  private static final String UUID_MODULE_KEY = "bluesky-boot.uuid-generator.modules.alpha.version";

  private final Map<String, Object> config = new HashMap<>();

  /** 초기값 스냅샷은 JVM 전역 컨텍스트에 computeIfAbsent 로 남으므로 앞선 테스트의 값이 복원되지 않게 비운다. */
  @BeforeEach
  void clearInitialProperties() {
    BlueskyBootContextHolder.getContext().getInitialBlueskyRefreshPropertiesMap().clear();
  }

  /** 대조군: 모듈 값은 refresh 로 바뀐다. */
  @Test
  void moduleValueIsAppliedAfterRefresh() {
    config.put(UUID_MODULE_KEY, "V1");

    try (var context = run()) {
      var modules = context.getBean(UuidGeneratorModuleProperties.class);
      assertThat(modules.getModules().get("alpha").getVersion()).isEqualTo(UuidVersion.V1);

      config.put(UUID_MODULE_KEY, "V6");
      context.getBean(BlueskyPropertiesRefresher.class).refresh();

      assertThat(modules.getModules().get("alpha").getVersion()).isEqualTo(UuidVersion.V6);
    }
  }

  /** 대조군: core 그룹은 refresher 의 우선 갱신 목록에 있다. */
  @Test
  void coreGroupValueIsAppliedAfterRefresh() {
    config.put(CORE_GROUP_KEY, "before");

    try (var context = run()) {
      var modules = context.getBean(CoreModuleProperties.class);
      assertThat(modules.getModules().get("alpha").getProperties()).containsEntry("key", "before");

      config.put(CORE_GROUP_KEY, "after");
      context.getBean(BlueskyPropertiesRefresher.class).refresh();

      assertThat(modules.getModules().get("alpha").getProperties()).containsEntry("key", "after");
    }
  }

  @Test
  void nonCoreGroupValueIsAppliedAfterRefresh() {
    config.put(UUID_GROUP_KEY, "V1");

    try (var context = run()) {
      var groups = context.getBean(UuidGeneratorGroupProperties.class);
      var modules = context.getBean(UuidGeneratorModuleProperties.class);
      assertThat(groups.getGroups().get("g1").getVersion()).isEqualTo(UuidVersion.V1);
      assertThat(modules.getModules().get("alpha").getVersion()).isEqualTo(UuidVersion.V1);

      config.put(UUID_GROUP_KEY, "V6");
      context.getBean(BlueskyPropertiesRefresher.class).refresh();

      assertSoftly(softly -> {
        softly.assertThat(groups.getGroups().get("g1").getVersion()).isEqualTo(UuidVersion.V6);
        softly.assertThat(modules.getModules().get("alpha").getVersion()).isEqualTo(UuidVersion.V6);
      });
    }
  }

  /** 시작 때 없던 값을 넣었다가 다시 빼면 refresh 뒤에 사라져야 한다(타입이 다른 setter 를 가진 module-info 포함). */
  @Test
  void removedModuleInfoIsClearedAfterRefresh() {
    try (var context = run()) {
      var coreProperties = context.getBean(CoreProperties.class);
      var refresher = context.getBean(BlueskyPropertiesRefresher.class);
      assertThat(coreProperties.getModuleInfo()).isNull();

      config.put(
          "bluesky-boot.core.module-info",
          "T(io.github.luversof.boot.autoconfigure.core.constant.TestModuleInfo).TEST");
      refresher.refresh();
      assertThat(coreProperties.getModuleInfo()).isNotNull();

      config.remove("bluesky-boot.core.module-info");
      refresher.refresh();
      assertThat(coreProperties.getModuleInfo()).isNull();
    }
  }

  /** 시작 때 있던 설정을 지우면 refresh 뒤에 기본값 · parent 값으로 돌아간다 - 예전엔 초기값에 섞여 계속 남았다. */
  @Test
  void valuesRemovedAfterStartupFallBack() {
    config.put("bluesky-boot.uuid-generator.version", "V1");
    config.put(UUID_MODULE_KEY, "V6");
    config.put("bluesky-boot.core.modules.alpha.properties.key", "old");

    try (var context = run()) {
      var modules = context.getBean(UuidGeneratorModuleProperties.class);
      assertThat(modules.getModules().get("alpha").getVersion()).isEqualTo(UuidVersion.V6);

      config.clear();
      context.getBean(BlueskyPropertiesRefresher.class).refresh();

      assertSoftly(softly -> {
        softly
            .assertThat(context.getBean(UuidGeneratorProperties.class).getVersion())
            .isEqualTo(UuidVersion.V7);
        softly.assertThat(modules.getModules().get("alpha").getVersion()).isEqualTo(UuidVersion.V7);
        softly
            .assertThat(
                context
                    .getBean(CoreModuleProperties.class)
                    .getModules()
                    .get("alpha")
                    .getProperties())
            .doesNotContainKey("key");
      });
    }
  }

  /** web 은 목록에 더하는 setter 라 옛 주소가 앞에 남으면 getWeb() 이 옛 주소를 돌려준다. */
  @Test
  void changedDomainReplacesPreviousOne() {
    config.put("bluesky-boot.web.domain.web", "https://before.bluesky.local/");

    try (var context = run()) {
      config.put("bluesky-boot.web.domain.web", "https://after.bluesky.local/");
      context.getBean(BlueskyPropertiesRefresher.class).refresh();

      assertThat(context.getBean(DomainProperties.class).getWebUrls())
          .containsExactly(URI.create("https://after.bluesky.local/"));
    }
  }

  /** 시작 뒤에 넣었다 뺀 log-excluded-exceptions 값은 refresh 뒤에 사라진다(final 필드라 복원이 건너뛰던 것). */
  @Test
  void removedLogExcludedExceptionIsClearedAfterRefresh() {
    config.put("bluesky-boot.core.log-excluded-exceptions", "Foo");

    try (var context = run()) {
      var coreBaseProperties =
          context.getBean(io.github.luversof.boot.core.CoreBaseProperties.class);
      var refresher = context.getBean(BlueskyPropertiesRefresher.class);

      config.put("bluesky-boot.core.log-excluded-exceptions", "Foo,Bar");
      refresher.refresh();
      assertThat(coreBaseProperties.getLogExcludedExceptions()).containsExactly("Foo", "Bar");

      config.put("bluesky-boot.core.log-excluded-exceptions", "Foo");
      refresher.refresh();
      assertThat(coreBaseProperties.getLogExcludedExceptions()).containsExactly("Foo");
    }
  }

  /** 재적재가 실패하면 직전 상태로 돌아간다 - 예전엔 모든 빈이 초기 스냅숏(합치기 전) 상태로, 모듈 · 그룹 목록은 빈 채로 남았다. */
  @Test
  void failedRefreshKeepsPreviousState() {
    config.put(UUID_MODULE_KEY, "V1");

    try (var context = run()) {
      var modules = context.getBean(UuidGeneratorModuleProperties.class);
      var refresher = context.getBean(BlueskyPropertiesRefresher.class);

      config.put(UUID_MODULE_KEY, "V6");
      config.put("bluesky-boot.core.module-groups.g2", "beta");
      org.assertj.core.api.Assertions.assertThatThrownBy(refresher::refresh)
          .rootCause()
          .hasMessageContaining("more than one group");

      assertThat(modules.getModules().get("alpha").getVersion()).isEqualTo(UuidVersion.V1);
      var bootContext = BlueskyBootContextHolder.getContext();
      assertThat(bootContext.getModuleNames()).containsExactlyInAnyOrder("alpha", "beta");
      assertThat(bootContext.getModuleGroups()).containsOnlyKeys("g1");
      var uuidBeanName =
          context
              .getBeanNamesForType(io.github.luversof.boot.uuid.UuidGeneratorProperties.class)[0];
      io.github.luversof.boot.context.BlueskyContextHolder.setContext("alpha");
      try {
        assertThat(
                io.github.luversof.boot.context.BlueskyContextHolder.getProperties(
                        io.github.luversof.boot.uuid.UuidGeneratorProperties.class, uuidBeanName)
                    .getVersion())
            .as("이름으로 찾기(parent 동일성 비교)도 그대로 된다")
            .isEqualTo(UuidVersion.V1);
      } finally {
        io.github.luversof.boot.context.BlueskyContextHolder.clearContext();
      }

      config.remove("bluesky-boot.core.module-groups.g2");
      refresher.refresh();
      assertThat(modules.getModules().get("alpha").getVersion()).isEqualTo(UuidVersion.V6);
    }
  }

  /**
   * refresh 는 바뀐 키를 돌려준다 - 예전엔 늘 빈 Set 이었다. 값은 refresh 때 다시 읽는 설정 파일에서 바꾼다(mutableTestConfig 는 살아
   * 있는 map 이라 refresh 전에 이미 바뀐 값으로 보여 비교가 안 된다).
   */
  @Test
  void refreshReturnsChangedKeys(@TempDir Path dir) throws IOException {
    var file = dir.resolve("refresh.properties");
    Files.writeString(file, UUID_MODULE_KEY + "=V1\nunchanged.key=same\n");

    try (var context =
        run("spring.config.import=file:" + file.toAbsolutePath().toString().replace('\\', '/'))) {
      Files.writeString(file, UUID_MODULE_KEY + "=V6\nunchanged.key=same\nadded.key=new\n");

      var keys = context.getBean(BlueskyPropertiesRefresher.class).refresh();

      assertThat(keys).containsExactlyInAnyOrder(UUID_MODULE_KEY, "added.key");
      assertThat(
              context
                  .getBean(UuidGeneratorModuleProperties.class)
                  .getModules()
                  .get("alpha")
                  .getVersion())
          .isEqualTo(UuidVersion.V6);
    }
  }

  /** 기본은 꺼져 있다 - 켜야 refresher · endpoint 가 생긴다. */
  @Test
  void refresherIsOffByDefault() {
    new org.springframework.boot.test.context.runner.ApplicationContextRunner()
        .withConfiguration(
            org.springframework.boot.autoconfigure.AutoConfigurations.of(
                RefreshAutoConfiguration.class, BlueskyRefreshEndpointAutoConfiguration.class))
        .run(context -> assertThat(context).doesNotHaveBean(BlueskyPropertiesRefresher.class));
  }

  private ConfigurableApplicationContext run(String... extraProperties) {
    return new SpringApplicationBuilder(TestConfiguration.class)
        .web(WebApplicationType.NONE)
        .profiles("localdev")
        .properties(
            "bluesky-boot.cloud.refresh.enabled=true",
            "bluesky-boot.core.module-names=alpha,beta",
            "bluesky-boot.core.module-groups.g1=alpha,beta")
        .properties(extraProperties)
        .initializers(applicationContext ->
            applicationContext
                .getEnvironment()
                .getPropertySources()
                .addFirst(new MapPropertySource("mutableTestConfig", config)))
        .run();
  }

  @Configuration(proxyBeanMethods = false)
  @EnableConfigurationProperties(DomainProperties.class)
  @ImportAutoConfiguration({
    RefreshAutoConfiguration.class,
    BlueskyRefreshEndpointAutoConfiguration.class,
    CoreAutoConfiguration.class,
    UuidGeneratorAutoConfiguration.class
  })
  static class TestConfiguration {}
}
