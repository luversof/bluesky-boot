package io.github.luversof.boot.web.util;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.support.DefaultMessageSourceResolvable;
import org.springframework.context.support.MessageSourceAccessor;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.util.StringUtils;
import org.springframework.validation.BindException;
import org.springframework.validation.DefaultMessageCodesResolver;
import org.springframework.validation.FieldError;
import org.springframework.validation.MessageCodesResolver;

import io.github.luversof.boot.context.ApplicationContextUtil;
import io.github.luversof.boot.context.BlueskyContextHolder;
import io.github.luversof.boot.core.CoreBaseProperties;
import io.github.luversof.boot.exception.BlueskyErrorMessage;
import io.github.luversof.boot.exception.BlueskyException;
import io.github.luversof.boot.exception.ErrorMessage;

public final class ProblemDetailUtil {

  private static final Logger log = LoggerFactory.getLogger(ProblemDetailUtil.class);

  private ProblemDetailUtil() {}

  private static final String MESSAGE_CODES = "[BlueskyException error message] code : {}";

  private static final String EXCEPTION_PARAMETER = "result";

  private static MessageCodesResolver messageCodesResolver = new DefaultMessageCodesResolver();

  private static volatile MessageSourceAccessor messageSourceAccessor;

  /**
   * 예외를 상태 코드에 맞는 수준으로 남긴다.
   *
   * <p>4xx 는 호출자 쪽 문제(잘못된 파라미터, 남의 리소스 조회 등)라 서버 장애가 아니다. 그런데 예전에는 400 도 ERROR 로 스택 트레이스까지 남겨, 잘못된
   * 링크 하나나 스캔 몇 번이 진짜 5xx 와 같은 줄에 섞였다(실측 2026-09-09: api-stock 의 당일 ERROR 4 건이 전부 의도된 400 이었다). 4xx
   * 는 WARN 한 줄 + 스택은 DEBUG, 5xx 이상은 그대로 ERROR 와 스택이다.
   */
  static void logException(String what, Throwable exception, int status) {
    if (isClientAbort(exception)) {
      // 응답을 쓰는 중에 상대가 끊었다(시간 초과로 포기한 호출자 등) — 서버 오류가 아니라 스택 없이 한 줄(2026-10-02)
      log.warn("{} (client aborted): {}", what, exception.toString());
      return;
    }
    if (status >= 400 && status < 500) {
      log.warn("{} (client error {}): {}", what, status, exception.toString());
      log.debug("{} stack trace", what, exception);
      return;
    }
    log.error(what, exception);
  }

  /**
   * 원인 사슬에 "상대가 연결을 끊음"이 있는가 — Spring AsyncRequestNotUsableException, Tomcat ClientAbortException,
   * 또는 IOException 문구(Connection reset / Broken pipe / connection was aborted).
   */
  static boolean isClientAbort(Throwable exception) {
    for (Throwable t = exception; t != null; t = t.getCause() == t ? null : t.getCause()) {
      String name = t.getClass().getSimpleName();
      if ("AsyncRequestNotUsableException".equals(name) || "ClientAbortException".equals(name)) {
        return true;
      }
      String message = t.getMessage();
      if (t instanceof java.io.IOException && message != null) {
        String m = message.toLowerCase(java.util.Locale.ROOT);
        if (m.contains("connection reset")
            || m.contains("broken pipe")
            || m.contains("connection was aborted")) {
          return true;
        }
      }
    }
    return false;
  }

  private static MessageSourceAccessor getMessageSourceAccessor() {
    if (messageSourceAccessor == null) {
      messageSourceAccessor =
          ApplicationContextUtil.getApplicationContext().getBean(MessageSourceAccessor.class);
    }
    return messageSourceAccessor;
  }

  public static <T extends BlueskyException> ProblemDetail getProblemDetail(T exception) {
    var problemDetail = ProblemDetail.forStatus(exception.getStatus());

    if (exception.getErrorMessage() != null || exception.getErrorMessageList() != null) {
      logException("BlueskyException from api call", exception, exception.getStatus());
    }

    // api 호출로 발생한 BlueskyException의 경우 exception의 errorMessage또는 errorMessageList에
    // 값이 있음
    // api 호출로 발생한 BlueskyException의 errorMessage의 경우 확장된 errorMessage를 사용
    if (exception.getErrorMessage() != null) {
      problemDetail.setProperty(
          EXCEPTION_PARAMETER, convertBlueskyErrorMessage(exception.getErrorMessage()));
      return problemDetail;
    }

    // api 호출로 발생한 BlueskyException의 errorMessageList는 bindException 결과로
    // BlueskyErrorMessageList 고정임
    if (exception.getErrorMessageList() != null) {
      List<BlueskyErrorMessage> errorMessageList = new ArrayList<>();
      exception
          .getErrorMessageList()
          .forEach(x -> {
            BlueskyErrorMessage targetBlueskyErrorMessage = (BlueskyErrorMessage) x;
            setBlueskyErrorMessage(targetBlueskyErrorMessage);
            errorMessageList.add(targetBlueskyErrorMessage);
          });
      problemDetail.setProperty(EXCEPTION_PARAMETER, errorMessageList);
      return problemDetail;
    }

    problemDetail.setProperty(EXCEPTION_PARAMETER, getBlueskyErrorMessage(exception));
    return problemDetail;
  }

  /**
   * BlueskyException에서 BlueskyErrorMessage 객체를 반환
   *
   * @param exception
   * @return
   */
  private static <T extends BlueskyException> BlueskyErrorMessage getBlueskyErrorMessage(
      T exception) {

    var messageCodes = getExceptionErrorCodes(exception);
    log.debug(MESSAGE_CODES, List.of(messageCodes));
    logException("BlueskyException occurred", exception, exception.getStatus());
    var defaultMessageSourceResolvable =
        new DefaultMessageSourceResolvable(
            messageCodes,
            exception.getErrorMessageArgs(),
            exception.getMessage() == null ? exception.getErrorCode() : exception.getMessage());
    var localizedMessage = getMessageSourceAccessor().getMessage(defaultMessageSourceResolvable);

    var errorMessage = new BlueskyErrorMessage();
    errorMessage.setErrorCode(exception.getErrorCode());
    errorMessage.setErrorMessageArgs(exception.getErrorMessageArgs());
    if (StringUtils.hasLength(localizedMessage)
        && !localizedMessage.equals(exception.getErrorCode())
        // 앱이 "BlueskyException" 키를 두지 않을 수 있다 - 없으면 비교할 문구도 없다
        && !localizedMessage.equals(
            getMessageSourceAccessor().getMessage("BlueskyException", (String) null))) {
      errorMessage.setMessage(localizedMessage);
      errorMessage.setDisplayableMessage(true);
    } else {
      errorMessage.setMessage(exception.getMessage());
    }

    errorMessage.setObject(exception.getErrorCode());
    errorMessage.setExceptionClassName(exception.getClass().getSimpleName());

    return errorMessage;
  }

  private static <T extends BlueskyException> String[] getExceptionErrorCodes(T exception) {
    var blueskyContext = BlueskyContextHolder.getContext();
    String moduleName = blueskyContext == null ? null : blueskyContext.getModuleName();

    var errorCodes =
        messageCodesResolver.resolveMessageCodes( // NOSONAR java:S4449
            exception.getClass().getSimpleName(), moduleName, exception.getErrorCode(), null);

    if (exception.getClass().isAssignableFrom(BlueskyException.class)) {
      return errorCodes;
    }

    // BlueskyException을 상속받은 하위 Exception을 사용하면 BlueskyException에 대한 errorCode도
    // 계산하여 가장 긴 순서대로 반환함
    var blueskyErrorCodes =
        messageCodesResolver.resolveMessageCodes( // NOSONAR java:S4449
            BlueskyException.class.getSimpleName(), moduleName, exception.getErrorCode(), null);
    var messageCodeList = new ArrayList<String>();
    messageCodeList.addAll(Arrays.asList(errorCodes));
    messageCodeList.addAll(Arrays.asList(blueskyErrorCodes));
    messageCodeList.sort(
        Comparator.comparingLong((String v) -> v.chars().filter(e -> e == '.').count()).reversed());
    return messageCodeList.toArray(new String[messageCodeList.size()]);
  }

  /**
   * 획득한 ErrorMessage 객체를 BlueskyErrorMessage로 변경
   *
   * @param errorMessage
   * @return
   */
  private static <T extends ErrorMessage> BlueskyErrorMessage convertBlueskyErrorMessage(
      T errorMessage) {
    BlueskyErrorMessage targetErrorMessage = null;

    if (errorMessage instanceof BlueskyErrorMessage blueskyErrorMessage) {
      targetErrorMessage = blueskyErrorMessage;
    }

    setBlueskyErrorMessage(targetErrorMessage);
    return targetErrorMessage;
  }

  /**
   * api 호출을 통해 획득한 BlueskyErrorMessage의 경우 해당 프로젝트에서 message를 override 할 수 있음
   *
   * @param blueskyErrorMessage
   */
  private static void setBlueskyErrorMessage(BlueskyErrorMessage blueskyErrorMessage) {
    if (blueskyErrorMessage.getErrorCode() == null) {
      return;
    }

    var messageCodes =
        messageCodesResolver.resolveMessageCodes(
            blueskyErrorMessage.getErrorCode(),
            blueskyErrorMessage.getObject(),
            blueskyErrorMessage.getField() == null ? "" : blueskyErrorMessage.getField(),
            null);
    log.debug(MESSAGE_CODES, List.of(messageCodes));

    var defaultMessageSourceResolvable =
        new DefaultMessageSourceResolvable(
            messageCodes,
            blueskyErrorMessage.getErrorMessageArgs(),
            blueskyErrorMessage.getMessage() == null
                ? blueskyErrorMessage.getErrorCode()
                : blueskyErrorMessage.getMessage());
    var localizedMessage = getMessageSourceAccessor().getMessage(defaultMessageSourceResolvable);

    if (StringUtils.hasLength(localizedMessage)
        && !localizedMessage.equals(blueskyErrorMessage.getMessage())) {
      blueskyErrorMessage.setMessage(localizedMessage);
      blueskyErrorMessage.setDisplayableMessage(true);
    }
  }

  public static <T extends BindException> ProblemDetail getProblemDetail(T exception) {
    var problemDetail = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
    problemDetail.setProperty(EXCEPTION_PARAMETER, getBlueskyErrorMessageList(exception));
    return problemDetail;
  }

  private static <T extends BindException> List<BlueskyErrorMessage> getBlueskyErrorMessageList(
      T exception) {
    var blueskyErrorMessageList = new ArrayList<BlueskyErrorMessage>();
    var bindingResult = exception.getBindingResult();
    var objectErrorList =
        bindingResult.getFieldErrors().isEmpty()
            ? bindingResult.getAllErrors()
            : bindingResult.getFieldErrors();

    objectErrorList.forEach(objectError -> {
      var blueskyErrorMessage = new BlueskyErrorMessage();
      blueskyErrorMessage.setExceptionClassName(exception.getClass().getSimpleName());
      blueskyErrorMessage.setMessage(getMessageSourceAccessor().getMessage(objectError));
      blueskyErrorMessage.setObject(objectError.getObjectName());
      blueskyErrorMessage.setDisplayableMessage(true);
      blueskyErrorMessage.setErrorCode(objectError.getCode());
      if (objectError instanceof FieldError fieldError) {
        blueskyErrorMessage.setField(fieldError.getField());
      }
      blueskyErrorMessageList.add(blueskyErrorMessage);
      log.debug(
          "[MethodArgumentNotValidException error message] code : {}, arguments : {}",
          Arrays.asList(objectError.getCodes()),
          Arrays.asList(objectError.getArguments()));
    });

    return blueskyErrorMessageList;
  }

  public static <T extends Throwable> ProblemDetail getProblemDetail(T exception) {
    return getProblemDetail(exception, statusOf(exception));
  }

  /**
   * 예외가 자기 HTTP 상태를 가진 경우(Spring {@link org.springframework.web.ErrorResponse} —
   * ResponseStatusException, NoResourceFoundException, HttpRequestMethodNotSupportedException 등) 그
   * 상태, 아니면 500.
   *
   * <p>2026-10-02: 예전엔 무조건 500 이라 {@code ResponseStatusException(NOT_FOUND)} 도, 없는 경로도, 잘못된 메서드도
   * 500 응답 + ERROR 스택이 됐다(api-poe 실측: 없는 젬 조회 · 없는 경로 · DELETE /meta 모두 500).
   */
  static HttpStatusCode statusOf(Throwable exception) {
    if (exception instanceof org.springframework.web.ErrorResponse errorResponse) {
      return errorResponse.getStatusCode();
    }
    // ErrorResponse 가 아니지만 요청이 잘못된 경우(깨진 JSON 본문, 타입이 안 맞는 파라미터)
    if (exception instanceof org.springframework.http.converter.HttpMessageNotReadableException
        || exception instanceof org.springframework.beans.TypeMismatchException) {
      return HttpStatus.BAD_REQUEST;
    }
    return HttpStatus.INTERNAL_SERVER_ERROR;
  }

  public static <T extends Throwable> ProblemDetail getProblemDetail(
      T exception, HttpStatusCode status) {
    // 로그 처리를 예외 처리한 경우는 제외
    var coreBaseProperties =
        ApplicationContextUtil.getApplicationContext().getBean(CoreBaseProperties.class);
    if (!coreBaseProperties
        .getLogExcludedExceptions()
        .contains(exception.getClass().getSimpleName())) {
      logException("Throwable exception", exception, status.value());
    }

    // 5xx 의 원문 메시지는 SQL · 경로 같은 내부 구조를 담으므로 응답에 싣지 않는다(로그에는 남는다)
    var rawMessage = status.is4xxClientError() ? exception.getMessage() : null;
    var blueskyErrorMessage = new BlueskyErrorMessage();
    blueskyErrorMessage.setMessage(rawMessage);
    blueskyErrorMessage.setExceptionClassName(exception.getClass().getSimpleName());

    var localizedMessage =
        getMessageSourceAccessor().getMessage(exception.getClass().getSimpleName(), rawMessage);
    if (StringUtils.hasLength(localizedMessage) && !localizedMessage.equals(rawMessage)) {
      blueskyErrorMessage.setMessage(localizedMessage);
      blueskyErrorMessage.setDisplayableMessage(true);
    }

    var problemDetail = ProblemDetail.forStatus(status);
    problemDetail.setProperty(EXCEPTION_PARAMETER, blueskyErrorMessage);
    return problemDetail;
  }
}
