package io.github.luversof.boot.context.support;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import io.github.luversof.boot.devcheck.annotation.DevCheckController;
import io.github.luversof.boot.devcheck.annotation.DevCheckDescription;

/**
 * {@link DevCheckController} for MessageSource support.
 *
 * @author bluesky
 */
@DevCheckController
@RequestMapping(value = "/blueskyBoot/messageSource", produces = MediaType.APPLICATION_JSON_VALUE)
public class MessageSourceDevCheckController {

  private final BlueskyReloadableResourceBundleMessageSource messageSource;

  public MessageSourceDevCheckController(
      BlueskyReloadableResourceBundleMessageSource messageSource) {
    this.messageSource = messageSource;
  }

  @DevCheckDescription("메시지 소스 조회")
  @GetMapping("/messageSource")
  MessageSource messageSource() {
    return messageSource;
  }

  @DevCheckDescription("다국어 메시지 목록 조회")
  @GetMapping("/messageSources")
  Map<Object, Object> getMessageSources(@RequestParam(required = false) String searchKeyword) {
    return getMessageSourcesByLocale(null, searchKeyword);
  }

  @DevCheckDescription("locale별 다국어 메시지 목록 조회")
  @GetMapping("/messageSourcesByLocale")
  Map<Object, Object> getMessageSourcesByLocale(
      @RequestParam(required = false) Locale locale,
      @RequestParam(required = false) String searchKeyword) {
    var properties =
        messageSource.getProperties(locale == null ? LocaleContextHolder.getLocale() : locale);
    var map = new LinkedHashMap<>();
    properties.keySet().stream()
        .filter(key ->
            searchKeyword == null
                || searchKeyword.isEmpty()
                || String.valueOf(key).toLowerCase().contains(searchKeyword.toLowerCase()))
        .sorted()
        .forEach(key -> map.put(key, properties.get(key)));
    return map;
  }
}
