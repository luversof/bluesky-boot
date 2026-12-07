package io.github.luversof.boot.data.convert.jdbc.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.data.annotation.Id;

import io.github.luversof.boot.context.ApplicationContextUtil;
import io.github.luversof.boot.uuid.UuidGenerator;

/** 상위 클래스에 있는 @Id 도 채운다 - 예전엔 자기 클래스 필드만 봐서 null 로 INSERT 됐다. */
class DataJdbcConverterUtilTest {

  @Test
  void fillsInheritedUuidId() {
    var previous = ApplicationContextUtil.getApplicationContext();
    var uuid = UUID.randomUUID();
    var context = new GenericApplicationContext();
    context.registerBean(UuidGenerator.class, () -> () -> uuid);
    context.refresh();
    ApplicationContextUtil.setApplicationContext(context);
    try {
      var entity = new ChildEntity();
      assertThat(DataJdbcConverterUtil.isNewEntity(entity)).isTrue();

      DataJdbcConverterUtil.prepareEntity(entity);

      assertThat(entity.id).isEqualTo(uuid);
      assertThat(DataJdbcConverterUtil.isNewEntity(entity)).isFalse();
    } finally {
      ApplicationContextUtil.setApplicationContext(previous);
      context.close();
    }
  }

  static class BaseEntity {
    @Id UUID id;
  }

  static class ChildEntity extends BaseEntity {
    String name;
  }
}
