package io.github.luversof.boot.core;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.core.env.MapPropertySource;

import io.github.luversof.boot.context.ApplicationContextUtil;

/** /property 는 비밀값으로 보이는 키의 값을 가린다 - 예전엔 DB 비밀번호가 그대로 나왔다. */
class CoreDevCheckControllerTest {

  @Test
  void propertyMasksSensitiveKeys() {
    var previous = ApplicationContextUtil.getApplicationContext();
    var context = new GenericApplicationContext();
    context
        .getEnvironment()
        .getPropertySources()
        .addFirst(
            new MapPropertySource(
                "test",
                Map.of(
                    "spring.datasource.password", "p@ss",
                    "app.api-token", "t",
                    "app.client-secret", "s",
                    "spring.application.name", "demo")));
    ApplicationContextUtil.setApplicationContext(context);
    try {
      var controller = new CoreDevCheckController();

      assertThat(controller.property("spring.datasource.password")).isEqualTo("******");
      assertThat(controller.property("app.api-token")).isEqualTo("******");
      assertThat(controller.property("app.client-secret")).isEqualTo("******");
      assertThat(controller.property("spring.application.name")).isEqualTo("demo");
      assertThat(controller.property("no.such.password")).isNull();
    } finally {
      ApplicationContextUtil.setApplicationContext(previous);
    }
  }
}
