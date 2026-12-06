package io.github.luversof.boot.autoconfigure.jdbc;

import static io.github.luversof.boot.autoconfigure.AutoConfigurationTestInfo.JDBC_CONFIGURATION;
import static io.github.luversof.boot.autoconfigure.AutoConfigurationTestInfo.JDBC_USER_CONFIGURATION;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Random;

import javax.sql.DataSource;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import io.github.luversof.boot.test.context.runner.BlueskyApplicationContextRunner;

class DataSourceAutoConfigurationTests {

  private final BlueskyApplicationContextRunner contextRunner =
      BlueskyApplicationContextRunner.get()
          .withConfiguration(AutoConfigurations.of(JDBC_CONFIGURATION))
          .withUserConfiguration(JDBC_USER_CONFIGURATION)
          .withPropertyValues(
              "spring.datasource.initialization-mode=never",
              "spring.datasource.url:jdbc:hsqldb:mem:testdb-" + new Random().nextInt());

  @Test
  void testDefaultDataSourceExists() {
    this.contextRunner.run(context -> assertThat(context).hasSingleBean(DataSource.class));
  }

  @Test
  void backsOffWhenAppDefinesRoutingDataSource() {
    // 실행 중 이름으로 connection 을 찾는 앱(dynamiccrud)은 routingDataSource 를 직접 정의한다
    DataSource appRoutingDataSource = new DriverManagerDataSource("jdbc:hsqldb:mem:app-routing");
    this.contextRunner
        .withBean("routingDataSource", DataSource.class, () -> appRoutingDataSource)
        .run(context -> {
          assertThat(context).hasNotFailed();
          assertThat(context.getBean("routingDataSource")).isSameAs(appRoutingDataSource);
        });
  }

  /** 기본 DataSource: 하나면 그것, 여럿이면 지정 필수, 이름이 틀리면 기동 때 실패(예전엔 해시 순서 첫 값 · 첫 쿼리에서야 실패). */
  @Test
  void defaultTargetDataSourceRules() {
    var a = new Object();
    var b = new Object();
    var two = new java.util.HashMap<Object, Object>(java.util.Map.of("a", a, "b", b));

    assertThat(
            DataSourceAutoConfiguration.defaultTargetDataSource(
                null, new java.util.HashMap<>(java.util.Map.of("a", a))))
        .isSameAs(a);
    assertThat(DataSourceAutoConfiguration.defaultTargetDataSource("b", two)).isSameAs(b);
    assertThat(DataSourceAutoConfiguration.defaultTargetDataSource(null, new java.util.HashMap<>()))
        .isNull();
    org.assertj.core.api.Assertions.assertThatIllegalStateException()
        .isThrownBy(() -> DataSourceAutoConfiguration.defaultTargetDataSource(null, two))
        .withMessageContaining("default-datasource is required");
    org.assertj.core.api.Assertions.assertThatIllegalStateException()
        .isThrownBy(() -> DataSourceAutoConfiguration.defaultTargetDataSource("B", two))
        .withMessageContaining("'B' is not one of");
  }
}
