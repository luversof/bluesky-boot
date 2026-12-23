package io.github.luversof.boot.web.servlet.filter;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import io.github.luversof.boot.context.BlueskyContextHolder;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;

/** 모듈 이름은 요청당 한 번만 고르고, 오류 화면 · 비동기 재처리에서도 같은 모듈을 쓴다. */
class BlueskyContextHolderFilterTest {

  @Test
  void setsModuleForRequestErrorAndAsyncDispatch() throws Exception {
    var resolveCount = new int[1];
    var filter =
        new BlueskyContextHolderFilter(_ -> {
          resolveCount[0]++;
          return "jp";
        });
    List<String> seen = new ArrayList<>();
    FilterChain chain =
        (_, _) -> {
          seen.add(BlueskyContextHolder.getContext().getModuleName());
          seen.add(BlueskyContextHolder.getContext().getModuleName());
        };
    var request = new MockHttpServletRequest();

    for (var dispatcherType :
        List.of(DispatcherType.REQUEST, DispatcherType.ERROR, DispatcherType.ASYNC)) {
      request.setDispatcherType(dispatcherType);
      filter.doFilter(request, new MockHttpServletResponse(), chain);
    }

    assertThat(seen).containsOnly("jp").hasSize(6);
    assertThat(resolveCount[0]).as("재처리까지 합쳐 한 번만 고른다").isEqualTo(1);
  }

  /** 경로로 고르는 앱에서 /error 경로로 다시 고르면 다른 모듈의 오류 화면이 나온다. 첫 처리에서 아무도 모듈을 읽지 않았어도 같다. */
  @Test
  void errorDispatchUsesModuleOfOriginalPath() throws Exception {
    var filter = new BlueskyContextHolderFilter(HttpServletRequest::getServletPath);
    var request = new MockHttpServletRequest();
    request.setServletPath("/shop");
    filter.doFilter(request, new MockHttpServletResponse(), (_, _) -> {});

    // 컨테이너는 ERROR dispatch 때 원래 요청을 감싸 경로만 바꾼다
    var errorRequest =
        new HttpServletRequestWrapper(request) {
          @Override
          public String getServletPath() {
            return "/error";
          }

          @Override
          public DispatcherType getDispatcherType() {
            return DispatcherType.ERROR;
          }
        };
    List<String> seen = new ArrayList<>();
    filter.doFilter(
        errorRequest,
        new MockHttpServletResponse(),
        (_, _) -> seen.add(BlueskyContextHolder.getContext().getModuleName()));

    assertThat(seen).containsExactly("/shop");
  }
}
