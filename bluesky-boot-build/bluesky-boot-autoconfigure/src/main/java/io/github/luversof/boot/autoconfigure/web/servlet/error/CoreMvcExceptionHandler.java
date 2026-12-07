package io.github.luversof.boot.autoconfigure.web.servlet.error;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.validation.BindException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.servlet.HandlerMapping;

import io.github.luversof.boot.autoconfigure.web.util.ExceptionUtil;
import io.github.luversof.boot.exception.BlueskyException;
import io.github.luversof.boot.web.util.ProblemDetailUtil;

/**
 * servlet common error handling handlers
 *
 * @author bluesky
 */
@ControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE)
public class CoreMvcExceptionHandler {

  /**
   * BlueskyException handling
   *
   * @param <T> BlueskyException extension type
   * @param exception exception
   * @param nativeWebRequest nativeWebRequest
   * @return Returns a modelAndView or problemDetail object depending on the situation.
   */
  @ExceptionHandler
  public <T extends BlueskyException> Object handleException(
      T exception, NativeWebRequest nativeWebRequest) {
    return ExceptionUtil.handleException(
        ProblemDetailUtil.getProblemDetail(exception), handler(nativeWebRequest), nativeWebRequest);
  }

  /**
   * BindException handling
   *
   * @param <T> BindException extension type
   * @param exception exception
   * @param nativeWebRequest nativeWebRequest
   * @return Returns a modelAndView or problemDetail object depending on the situation.
   */
  @ExceptionHandler
  public <T extends BindException> Object handleException(
      T exception, NativeWebRequest nativeWebRequest) {
    return ExceptionUtil.handleException(
        ProblemDetailUtil.getProblemDetail(exception), handler(nativeWebRequest), nativeWebRequest);
  }

  /**
   * Exception handling
   *
   * @param <T> Exception extension type
   * @param exception exception
   * @param nativeWebRequest nativeWebRequest
   * @return Returns a modelAndView or problemDetail object depending on the situation.
   */
  @ExceptionHandler
  public <T extends Exception> Object handleException(
      T exception, NativeWebRequest nativeWebRequest) {
    return ExceptionUtil.handleException(
        ProblemDetailUtil.getProblemDetail(exception), handler(nativeWebRequest), nativeWebRequest);
  }

  /**
   * 응답 형식(화면/JSON)을 고를 핸들러는 매핑이 찾을 때 요청에 남겨 둔 것을 쓴다. 405 처럼 핸들러를 못 찾은 요청이면 null 이다.
   *
   * <p>HandlerMethod 인자로 받으면 정적 자원 · RouterFunction 처럼 HandlerMethod 가 아닌 핸들러에서 난 예외는 인자를 채우지 못해
   * 처리기가 실패하고 500 이 됐다.
   */
  private static Object handler(NativeWebRequest nativeWebRequest) {
    return nativeWebRequest.getAttribute(
        HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
  }
}
