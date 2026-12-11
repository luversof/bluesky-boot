package io.github.luversof.boot.web.client;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import io.github.luversof.boot.exception.BlueskyErrorMessage;
import io.github.luversof.boot.exception.BlueskyException;
import io.github.luversof.boot.exception.ErrorMessage;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/** {@code RestClient.Builder.defaultStatusHandler(HttpStatusCode::isError, handler)} 로 등록한다. */
public class BlueskyClientResponseErrorHandler implements RestClient.ResponseSpec.ErrorHandler {

  private static final Logger log =
      LoggerFactory.getLogger(BlueskyClientResponseErrorHandler.class);

  private final JsonMapper jsonMapper;

  public BlueskyClientResponseErrorHandler(JsonMapper jsonMapper) {
    this.jsonMapper = jsonMapper;
  }

  @Override
  public void handle(HttpRequest request, ClientHttpResponse response) throws IOException {
    var method = request.getMethod();
    var url = request.getURI();

    // httpclient5 는 본문 없는 응답에 null 을 준다
    var body = response.getBody();
    var responseBody = body == null ? new byte[0] : body.readAllBytes();
    var result = readResult(responseBody);

    // 빈 본문 · 프록시의 HTML 오류 페이지처럼 result 가 없으면 상태 코드와 본문을 그대로 넘긴다
    if (result == null) {
      log.debug("api client response has no result: {} {}", method, url);
      throw new RestClientResponseException(
          method + " " + url + " failed with " + response.getStatusCode(),
          response.getStatusCode(),
          response.getStatusText(),
          response.getHeaders(),
          responseBody,
          StandardCharsets.UTF_8);
    }

    var status = response.getStatusCode().value();
    if (result instanceof List) {
      var errorMessages = jsonMapper.convertValue(result, BlueskyErrorMessage[].class);
      throw new BlueskyException(Arrays.<ErrorMessage>asList(errorMessages), status);
    } else {
      var errorMessage = jsonMapper.convertValue(result, BlueskyErrorMessage.class);
      throw new BlueskyException(errorMessage, status);
    }
  }

  private Object readResult(byte[] responseBody) {
    try {
      return jsonMapper.readValue(responseBody, Map.class) instanceof Map<?, ?> resultMap
          ? resultMap.get("result")
          : null;
    } catch (JacksonException _) {
      return null;
    }
  }
}
