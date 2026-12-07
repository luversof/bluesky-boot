package io.github.luversof.boot.autoconfigure.jdbc;

import java.util.Objects;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for DataSource.
 *
 * <p>{@code bluesky-boot.datasource.enabled} 는 필드가 아니라 {@code @ConditionalOnProperty} 가 읽는다(설명은
 * additional metadata).
 */
@ConfigurationProperties("bluesky-boot.datasource")
public class DataSourceProperties {

  private String defaultDatasource;

  public String getDefaultDatasource() {
    return defaultDatasource;
  }

  public void setDefaultDatasource(String defaultDatasource) {
    this.defaultDatasource = defaultDatasource;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    DataSourceProperties that = (DataSourceProperties) o;
    return Objects.equals(defaultDatasource, that.defaultDatasource);
  }

  @Override
  public int hashCode() {
    return Objects.hash(defaultDatasource);
  }

  @Override
  public String toString() {
    return "DataSourceProperties{" + "defaultDatasource='" + defaultDatasource + '\'' + '}';
  }
}
