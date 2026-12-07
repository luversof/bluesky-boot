package io.github.luversof.boot.data.convert.jdbc.util;

import java.lang.reflect.Field;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.annotation.Id;
import org.springframework.util.ReflectionUtils;

import io.github.luversof.boot.uuid.UuidGeneratorUtil;

/** UUID 타입의 id 필드에 대해 생성 설정을 제공하기 위해 만든 유틸 */
public final class DataJdbcConverterUtil {

  private static final Logger log = LoggerFactory.getLogger(DataJdbcConverterUtil.class);

  private DataJdbcConverterUtil() {}

  public static <T> T prepareEntity(T entity) {
    setId(entity);
    return entity;
  }

  public static <T> boolean isNewEntity(T entity) {
    var field = idField(entity);
    if (field == null) {
      return true;
    }
    try {
      ReflectionUtils.makeAccessible(field);
      Object value = field.get(entity);
      return (value == null
          || (value instanceof String string && string.isEmpty())
          || (value instanceof Number number && number.longValue() == 0));
    } catch (IllegalAccessException e) {
      log.error("failed entity id field access", e);
      return true;
    }
  }

  public static <T> void setId(T entity) {
    if (!isNewEntity(entity)) {
      return;
    }

    var field = idField(entity);
    if (field != null && field.getType().equals(UUID.class)) {
      ReflectionUtils.makeAccessible(field);
      ReflectionUtils.setField(field, entity, UuidGeneratorUtil.getUuid());
    }
  }

  /** 상위 클래스까지 찾는다 - 자기 클래스 필드만 보면 상속받은 @Id 는 null 로 INSERT 됐다. */
  private static @Nullable Field idField(Object entity) {
    var found = new Field[1];
    ReflectionUtils.doWithFields(
        entity.getClass(),
        field -> {
          if (found[0] == null) {
            found[0] = field;
          }
        },
        field -> field.isAnnotationPresent(Id.class));
    return found[0];
  }
}
