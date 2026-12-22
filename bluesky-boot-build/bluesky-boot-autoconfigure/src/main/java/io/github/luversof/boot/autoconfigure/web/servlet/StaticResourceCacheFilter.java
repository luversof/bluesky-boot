package io.github.luversof.boot.autoconfigure.web.servlet;

import java.io.IOException;
import java.util.Arrays;

import org.springframework.http.HttpHeaders;
import org.springframework.web.filter.ShallowEtagHeaderFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Lets the browser store static files and revalidate them by content.
 *
 * <p>Spring Security adds {@code no-store} to every response that has no Cache-Control yet, so the
 * browser downloads css/js again on every page. {@code no-cache} keeps the copy but asks each time:
 * an unchanged file ends in 304, a deployed change shows at once.
 */
public class StaticResourceCacheFilter extends ShallowEtagHeaderFilter {

  private final String sessionCookieName;

  public StaticResourceCacheFilter(String sessionCookieName) {
    this.sessionCookieName = sessionCookieName;
    // Tomcat does not compress a response with a strong ETag
    setWriteWeakETag(true);
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {
    response.setHeader(HttpHeaders.CACHE_CONTROL, "no-cache");
    super.doFilterInternal(new StaticResourceRequest(request), response, filterChain);
  }

  private final class StaticResourceRequest extends HttpServletRequestWrapper {

    private StaticResourceRequest(HttpServletRequest request) {
      super(request);
    }

    /** jib pins every mtime to 1970, so a date check would answer 304 even after a deploy. */
    @Override
    public long getDateHeader(String name) {
      return HttpHeaders.IF_MODIFIED_SINCE.equalsIgnoreCase(name) ? -1 : super.getDateHeader(name);
    }

    /** Without the session cookie a remote session store is not asked for a file that is public. */
    @Override
    public Cookie[] getCookies() {
      var cookies = super.getCookies();
      return cookies == null
          ? null
          : Arrays.stream(cookies)
              .filter(cookie -> !sessionCookieName.equals(cookie.getName()))
              .toArray(Cookie[]::new);
    }
  }
}
