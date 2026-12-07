package io.github.luversof.boot.autoconfigure.context;

import static io.github.luversof.boot.autoconfigure.AutoConfigurationTestInfo.BASE_PROPERTY;
import static io.github.luversof.boot.autoconfigure.AutoConfigurationTestInfo.CORE_MESSAGESOURCE_CONFIGURATION;
import static io.github.luversof.boot.autoconfigure.AutoConfigurationTestInfo.CORE_MESSAGESOURCE_USER_CONFIGURATION;
import static io.github.luversof.boot.autoconfigure.AutoConfigurationTestInfo.CORE_USER_CONFIGURATION;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;
import org.springframework.context.support.StaticMessageSource;

import io.github.luversof.boot.test.context.runner.BlueskyApplicationContextRunner;

class MessageSourceAutoConfigurationTests {

  private final BlueskyApplicationContextRunner contextRunner =
      BlueskyApplicationContextRunner.get()
          .withPropertyValues(BASE_PROPERTY)
          .withConfiguration(AutoConfigurations.of(CORE_MESSAGESOURCE_CONFIGURATION))
          .withUserConfiguration(CORE_MESSAGESOURCE_USER_CONFIGURATION)
          .withUserConfiguration(Config.class);

  @Test
  void testDefaultMessageSource() {
    this.contextRunner.run(context ->
        assertThat(context.getMessage("messageKey", null, "Foo message", Locale.UK))
            .isEqualTo("messageValue"));
  }

  @Test
  void testExtensionMessageSource() {
    this.contextRunner.run(context ->
        assertThat(context.getMessage("messageExtensionKey", null, "Foo message", Locale.UK))
            .isEqualTo("messageExtensionValue"));
  }

  @Test
  void commonMessagesAreApplied() {
    this.contextRunner
        .withPropertyValues(
            "spring.messages.common-messages=classpath:context/messages-common.properties")
        .run(context ->
            assertThat(context.getMessage("commonKey", null, "Foo message", Locale.UK))
                .isEqualTo("commonValue"));
  }

  /** 앱이 messageSource 를 직접 정의하면 물러난다 - 예전엔 같은 이름의 빈 정의가 겹쳐 기동이 실패했다. */
  @Test
  void backsOffWhenAppDefinesMessageSource() {
    // 다른 시험은 이 자동구성을 user configuration 으로 올린다 - 여기선 실제 앱처럼 앱 설정 뒤에 오는 자동구성으로 둔다
    BlueskyApplicationContextRunner.get()
        .withPropertyValues(BASE_PROPERTY)
        .withConfiguration(
            AutoConfigurations.of(
                MessageSourceAutoConfiguration.class,
                org.springframework.boot.autoconfigure.context.MessageSourceAutoConfiguration
                    .class))
        .withUserConfiguration(CORE_USER_CONFIGURATION)
        .withUserConfiguration(AppMessageSourceConfig.class)
        .run(context -> {
          assertThat(context).hasNotFailed();
          assertThat(context.getBean("messageSource")).isInstanceOf(StaticMessageSource.class);
        });
  }

  @Configuration
  @PropertySource("classpath:context/messageTest.properties")
  protected static class Config {}

  @Configuration
  protected static class AppMessageSourceConfig {

    @Bean
    MessageSource messageSource() {
      return new StaticMessageSource();
    }
  }
}
