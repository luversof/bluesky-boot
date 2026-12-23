package io.github.luversof.boot.web.servlet.filter;

import java.io.IOException;

import org.springframework.core.annotation.Order;
import org.springframework.web.filter.OncePerRequestFilter;

import io.github.luversof.boot.context.BlueskyContext;
import io.github.luversof.boot.context.BlueskyContextHolder;
import io.github.luversof.boot.web.servlet.support.ModuleNameResolver;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * single module 이 아닌 경우 요청에 대해 moduleName을 ContextHolder에 설정 OrderedRequestContextFilter보다 후순위로
 * 동작하기 위해 -104로 순서 지정
 *
 * @author bluesky
 */
@Order(-104)
public class BlueskyContextHolderFilter extends OncePerRequestFilter {

  private static final String CONTEXT_ATTRIBUTE =
      BlueskyContextHolderFilter.class.getName() + ".CONTEXT";

  private final ModuleNameResolver moduleNameResolver;

  public BlueskyContextHolderFilter(ModuleNameResolver moduleNameResolver) {
    this.moduleNameResolver = moduleNameResolver;
  }

  // 오류 화면(/error) · 비동기 재처리도 같은 모듈로 그려야 한다 - 기본값(건너뜀)이면 첫 처리의 finally 가 이미 비운 뒤라 parent 로 그려졌다
  @Override
  protected boolean shouldNotFilterErrorDispatch() {
    return false;
  }

  @Override
  protected boolean shouldNotFilterAsyncDispatch() {
    return false;
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws ServletException, IOException {

    // 재처리 요청은 경로가 /error 등으로 바뀌어 있어, 첫 처리의 context(원래 요청으로 고른다)를 이어 쓴다.
    var context = (BlueskyContext) request.getAttribute(CONTEXT_ATTRIBUTE);
    if (context == null) {
      context = createContext(request);
      request.setAttribute(CONTEXT_ATTRIBUTE, context);
    }
    BlueskyContextHolder.setContext(context);

    try {
      filterChain.doFilter(request, response);
    } finally {
      BlueskyContextHolder.clearContext();
    }
  }

  private BlueskyContext createContext(HttpServletRequest request) {
    ModuleNameInfo moduleNameInfo = new ModuleNameInfo();
    return () -> {
      // resolve 결과가 null(= 상위 properties 사용)인 경우에도 캐싱하여 요청당 1회만 resolve 한다.
      if (!moduleNameInfo.isResolved()) {
        moduleNameInfo.setModuleName(moduleNameResolver.resolve(request));
      }
      return moduleNameInfo.getModuleName();
    };
  }

  public static class ModuleNameInfo {

    private String moduleName;

    /**
     * resolve 수행 여부. moduleName이 null(= 상위 properties 사용)인 경우와 아직 resolve 하지 않은 경우를 구분하기 위해 사용한다.
     */
    private boolean resolved;

    public String getModuleName() {
      return moduleName;
    }

    public void setModuleName(String moduleName) {
      this.moduleName = moduleName;
      this.resolved = true;
    }

    public boolean isResolved() {
      return this.resolved;
    }
  }
}
