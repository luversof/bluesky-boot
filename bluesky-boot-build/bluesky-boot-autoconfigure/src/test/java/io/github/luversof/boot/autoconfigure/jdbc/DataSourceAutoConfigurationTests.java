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
}
