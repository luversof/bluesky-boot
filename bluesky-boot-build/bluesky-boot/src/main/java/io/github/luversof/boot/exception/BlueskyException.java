package io.github.luversof.boot.exception;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Exception declared for common use You can implement individual Exceptions by extending the
 * Exception, or you can use this Exception.
 */
public class BlueskyException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  private static final int DEFAULT_STATUS = 400;

  private final String errorCode;
  private final transient Object[] errorMessageArgs;

  /** exception의 처리 httpStatus httpStatus 설정에 따른 에러 처리를 함 default 400 */
  private final int status;

  /**
   * api 호출 시엔 errorMessage를 그대로 담아서 반환함 단일 반환 케이스와 복수 반환 케이스에 대응하기 위해 아래와 같이 처리하였음. 리스트에 단일 반환도
   * 추가하는 식으로 변경 고려 필요
   */
  private final BlueskyErrorMessage errorMessage;

  private final List<BlueskyErrorMessage> errorMessageList;

  public String getErrorCode() {
    return errorCode;
  }

  public Object[] getErrorMessageArgs() {
    return errorMessageArgs;
  }

  public int getStatus() {
    return status;
  }

  public BlueskyErrorMessage getErrorMessage() {
    return errorMessage;
  }

  public List<BlueskyErrorMessage> getErrorMessageList() {
    return errorMessageList;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    BlueskyException that = (BlueskyException) o;
    return status == that.status
        && Objects.equals(errorCode, that.errorCode)
        && Arrays.equals(errorMessageArgs, that.errorMessageArgs)
        && Objects.equals(errorMessage, that.errorMessage)
        && Objects.equals(errorMessageList, that.errorMessageList);
  }

  @Override
  public int hashCode() {
    int result = Objects.hash(errorCode, status, errorMessage, errorMessageList);
    result = 31 * result + Arrays.hashCode(errorMessageArgs);
    return result;
  }

  @Override
  public String toString() {
    return "BlueskyException{"
        + "errorCode='"
        + errorCode
        + '\''
        + ", errorMessageArgs="
        + Arrays.toString(errorMessageArgs)
        + ", status="
        + status
        + ", errorMessage="
        + errorMessage
        + ", errorMessageList="
        + errorMessageList
        + '}';
  }

  /**
   * Constructor using errorCode, status, errorMessageArgument
   *
   * @param errorCode errorCode
   * @param status http status
   * @param errorMessageArgs errorMessage arguments
   */
  public BlueskyException(String errorCode, int status, Object... errorMessageArgs) {
    this.errorCode = errorCode;
    this.status = status;
    this.errorMessageArgs = errorMessageArgs;
    this.errorMessage = null;
    this.errorMessageList = null;
  }

  /**
   * Constructor using errorCode
   *
   * @param errorCode errorCode
   */
  public BlueskyException(String errorCode) {
    this(errorCode, DEFAULT_STATUS);
  }

  public BlueskyException(String errorCode, int status) {
    this(errorCode, status, (Object[]) null);
  }

  /**
   * Constructor using errorCode, errorMessageArgument
   *
   * @param errorCode errorCode
   * @param errorMessageArgs errorMessage arguments
   */
  public BlueskyException(String errorCode, Object... errorMessageArgs) {
    this(errorCode, DEFAULT_STATUS, errorMessageArgs);
  }

  /**
   * Constructor using enum errorCode
   *
   * @param errorCode errorCode
   */
  public BlueskyException(Enum<?> errorCode) {
    this(errorCode.getDeclaringClass().getSimpleName() + "." + errorCode.name(), DEFAULT_STATUS);
  }

  public BlueskyException(Enum<?> errorCode, Object... errorMessageArgs) {
    this(
        errorCode.getDeclaringClass().getSimpleName() + "." + errorCode.name(),
        DEFAULT_STATUS,
        errorMessageArgs);
  }

  public BlueskyException(Enum<?> errorCode, int status) {
    this(errorCode.getDeclaringClass().getSimpleName() + "." + errorCode.name(), status);
  }

  // 이 생성자가 없으면 (Enum, int, args) 호출이 (Enum, Object...) 로 가서 상태가 메시지 인자가 됐다
  public BlueskyException(Enum<?> errorCode, int status, Object... errorMessageArgs) {
    this(
        errorCode.getDeclaringClass().getSimpleName() + "." + errorCode.name(),
        status,
        errorMessageArgs);
  }

  private BlueskyException(
      BlueskyErrorMessage errorMessage,
      List<BlueskyErrorMessage> errorMessageList,
      int status,
      Object[] errorMessageArgs) {
    this.errorCode = "API_EXCEPTION";
    this.status = status;
    this.errorMessageArgs = errorMessageArgs;
    this.errorMessage = errorMessage;
    this.errorMessageList = errorMessageList;
  }

  public BlueskyException(BlueskyErrorMessage errorMessage, Object[] errorMessageArgs) {
    this(errorMessage, null, DEFAULT_STATUS, errorMessageArgs);
  }

  public BlueskyException(BlueskyErrorMessage errorMessage) {
    this(errorMessage, (Object[]) null);
  }

  /** api 호출 오류: 받은 응답의 상태 코드를 그대로 둔다(5xx 가 4xx 로 바뀌지 않게). */
  public BlueskyException(BlueskyErrorMessage errorMessage, int status) {
    this(errorMessage, null, status, null);
  }

  public BlueskyException(List<BlueskyErrorMessage> errorMessageList, Object[] errorMessageArgs) {
    this(null, errorMessageList, DEFAULT_STATUS, errorMessageArgs);
  }

  public BlueskyException(List<BlueskyErrorMessage> errorMessageList) {
    this(errorMessageList, (Object[]) null);
  }

  /** api 호출 오류: 받은 응답의 상태 코드를 그대로 둔다(5xx 가 4xx 로 바뀌지 않게). */
  public BlueskyException(List<BlueskyErrorMessage> errorMessageList, int status) {
    this(null, errorMessageList, status, null);
  }
}
