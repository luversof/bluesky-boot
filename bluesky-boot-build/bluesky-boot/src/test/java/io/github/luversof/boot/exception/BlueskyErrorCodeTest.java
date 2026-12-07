package io.github.luversof.boot.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import org.junit.jupiter.api.Test;

/** throwExceptionWithStatus 는 받은 상태를 그대로 쓴다 - 예전엔 exception(Object...) 로 가서 상태가 메시지 인자가 됐다. */
class BlueskyErrorCodeTest {

  enum TestErrorCode implements BlueskyErrorCode<TestErrorCode> {
    NOT_ALLOWED,
    // 본문이 있는 상수는 익명 하위 클래스다 - getClass().getSimpleName() 이면 "" 가 되어 코드가 ".WITH_BODY" 였다
    WITH_BODY {
      @Override
      public String toString() {
        return "with body";
      }
    }
  }

  @Test
  void constantWithBodyKeepsEnumName() {
    assertThat(TestErrorCode.WITH_BODY.exception().getErrorCode())
        .isEqualTo("TestErrorCode.WITH_BODY");
  }

  @Test
  void throwExceptionWithStatusKeepsStatus() {
    var exception =
        catchThrowableOfType(
            BlueskyException.class, () -> TestErrorCode.NOT_ALLOWED.throwExceptionWithStatus(403));

    assertThat(exception.getStatus()).isEqualTo(403);
    assertThat(exception.getErrorMessageArgs()).isNullOrEmpty();
  }

  @Test
  void throwExceptionWithStatusAndArgsKeepsBoth() {
    var exception =
        catchThrowableOfType(
            BlueskyException.class,
            () -> TestErrorCode.NOT_ALLOWED.throwExceptionWithStatus(404, "a", 1));

    assertThat(exception.getStatus()).isEqualTo(404);
    assertThat(exception.getErrorMessageArgs()).containsExactly("a", 1);
  }
}
