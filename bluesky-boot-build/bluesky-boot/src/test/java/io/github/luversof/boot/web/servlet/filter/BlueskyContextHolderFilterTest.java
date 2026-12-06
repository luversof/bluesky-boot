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

    for (var dispatcherType :
        List.of(DispatcherType.REQUEST, DispatcherType.ERROR, DispatcherType.ASYNC)) {
      var request = new MockHttpServletRequest();
      request.setDispatcherType(dispatcherType);
      filter.doFilter(request, new MockHttpServletResponse(), chain);
    }

    assertThat(seen).containsOnly("jp").hasSize(6);
    assertThat(resolveCount[0]).as("한 dispatch 안에서는 한 번만 고른다").isEqualTo(3);
  }
}
