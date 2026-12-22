package io.github.luversof.boot.autoconfigure.web.servlet;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;

class StaticResourceCacheFilterTests {

  private final StaticResourceCacheFilter filter = new StaticResourceCacheFilter("SESSION");

  private final FilterChain file =
      (request, response) -> {
        assertThat(((HttpServletRequest) request).getCookies())
            .extracting(Cookie::getName)
            .containsExactly("theme");
        assertThat(((HttpServletRequest) request).getDateHeader("If-Modified-Since")).isEqualTo(-1);
        response.getOutputStream().write("body{}".getBytes());
      };

  private MockHttpServletResponse get(String etag) throws Exception {
    var request = new MockHttpServletRequest("GET", "/main.css");
    request.setCookies(new Cookie("SESSION", "s"), new Cookie("theme", "dark"));
    request.addHeader("If-Modified-Since", "Thu, 01 Jan 2026 00:00:00 GMT");
    if (etag != null) {
      request.addHeader("If-None-Match", etag);
    }
    var response = new MockHttpServletResponse();
    filter.doFilter(request, response, file);
    return response;
  }

  @Test
  void unchangedFileEndsInNotModified() throws Exception {
    var first = get(null);
    assertThat(first.getStatus()).isEqualTo(200);
    assertThat(first.getHeader("Cache-Control")).isEqualTo("no-cache");
    assertThat(first.getHeader("ETag")).startsWith("W/");

    assertThat(get(first.getHeader("ETag")).getStatus()).isEqualTo(304);
    assertThat(get("W/\"old\"").getContentAsString()).isEqualTo("body{}");
  }

  @Test
  void isOffUntilEnabled() {
    var runner =
        new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(StaticResourceCacheAutoConfiguration.class));
    runner.run(
        context -> assertThat(context).doesNotHaveBean(StaticResourceCacheAutoConfiguration.class));
    runner
        .withPropertyValues("bluesky-boot.web.static-resource-cache.enabled=true")
        .run(context ->
            assertThat(context).hasSingleBean(StaticResourceCacheAutoConfiguration.class));
  }
}
