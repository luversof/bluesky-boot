package io.github.luversof.boot.htmx.aspect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import io.github.luversof.boot.htmx.annotation.HtmxResponseHeader;
import io.github.luversof.boot.htmx.constant.HtmxResponseHeaderName;

/** 헤더는 처리가 성공한 뒤에만 붙는다 - 예전엔 처리 전에 붙여 예외가 나도 HX-Trigger 가 나갔다. */
class HtmxResponseHeaderAspectTest {

  private final MockHttpServletResponse response = new MockHttpServletResponse();

  @BeforeEach
  void bindRequest() {
    RequestContextHolder.setRequestAttributes(
        new ServletRequestAttributes(new MockHttpServletRequest(), response));
  }

  @AfterEach
  void unbindRequest() {
    RequestContextHolder.resetRequestAttributes();
  }

  @Test
  void headerOnlyAfterSuccess() {
    var factory = new AspectJProxyFactory(new Handler());
    factory.setProxyTargetClass(true);
    factory.addAspect(new HtmxResponseHeaderAspect());
    Handler handler = factory.getProxy();
    var headerName = HtmxResponseHeaderName.HX_TRIGGER.getHeaderName();

    assertThatIllegalStateException().isThrownBy(() -> handler.fail("x"));
    assertThat(response.getHeader(headerName)).isNull();

    assertThat(handler.ok("saved")).isEqualTo("ok");
    assertThat(response.getHeader(headerName)).isEqualTo("saved");
  }

  /** class 와 method 에 둘 다 있으면 method 값이 나간다 - 예전엔 class advice 가 나중에 덮어썼다. */
  @Test
  void methodAnnotationWinsOverClass() {
    var factory = new AspectJProxyFactory(new AnnotatedHandler());
    factory.setProxyTargetClass(true);
    factory.addAspect(new HtmxResponseHeaderAspect());
    AnnotatedHandler handler = factory.getProxy();
    var headerName = HtmxResponseHeaderName.HX_TRIGGER.getHeaderName();

    handler.own();
    assertThat(response.getHeader(headerName)).isEqualTo("method");

    handler.inherited();
    assertThat(response.getHeader(headerName)).isEqualTo("class");
  }

  @HtmxResponseHeader(value = "'class'", headerName = HtmxResponseHeaderName.HX_TRIGGER)
  static class AnnotatedHandler {

    @HtmxResponseHeader(value = "'method'", headerName = HtmxResponseHeaderName.HX_TRIGGER)
    public void own() {
      // 애너테이션만 읽는다
    }

    public void inherited() {
      // 애너테이션만 읽는다
    }
  }

  static class Handler {

    @HtmxResponseHeader(value = "#name", headerName = HtmxResponseHeaderName.HX_TRIGGER)
    public String ok(String name) {
      return "ok";
    }

    @HtmxResponseHeader(value = "#name", headerName = HtmxResponseHeaderName.HX_TRIGGER)
    public String fail(String name) {
      throw new IllegalStateException("handler failed");
    }
  }
}
