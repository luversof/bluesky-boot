package io.github.luversof.boot.context.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.i18n.LocaleContextHolder;

class MessageSourceDevCheckControllerTest {

  @TempDir Path dir;

  private MessageSourceDevCheckController controller;

  @BeforeEach
  void setUp() throws IOException {
    Files.writeString(dir.resolve("message_ko.properties"), "b.common=ko\nonly.ko=ko\n");
    Files.writeString(dir.resolve("message_en.properties"), "b.common=en\na.only.en=en\n");
    var messageSource = new BlueskyReloadableResourceBundleMessageSource();
    messageSource.setBasename(dir.resolve("message").toUri().toString());
    messageSource.setFallbackToSystemLocale(false);
    controller = new MessageSourceDevCheckController(messageSource);
    LocaleContextHolder.setLocale(Locale.KOREAN);
  }

  @AfterEach
  void tearDown() {
    LocaleContextHolder.resetLocaleContext();
  }

  /** 키 목록도 고른 locale 에서 가져온다 - 현재 locale 의 키로 찾아, 고른 locale 에 없는 키가 있으면 예외가 났다. */
  @Test
  void otherLocaleReturnsItsOwnKeys() {
    assertThat(controller.getMessageSourcesByLocale(Locale.ENGLISH, null))
        .containsExactly(Map.entry("a.only.en", "en"), Map.entry("b.common", "en"));
  }

  @Test
  void withoutLocaleUsesCurrentLocale() {
    assertThat(controller.getMessageSources("COMMON")).containsExactly(Map.entry("b.common", "ko"));
    assertThat(controller.getMessageSourcesByLocale(null, "")).containsKeys("b.common", "only.ko");
  }
}
