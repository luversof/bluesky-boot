package io.github.luversof.boot.web.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.mock.http.client.MockClientHttpResponse;
import org.springframework.web.client.RestClientResponseException;

import io.github.luversof.boot.exception.BlueskyException;
import tools.jackson.databind.json.JsonMapper;

/** 오류 응답 본문이 bluesky 형식이 아니어도 상태 코드를 잃지 않는다. */
class BlueskyClientResponseErrorHandlerTest {

  private final BlueskyClientResponseErrorHandler handler =
      new BlueskyClientResponseErrorHandler(JsonMapper.builder().build());

  private final URI url = URI.create("http://api.local/item");

  private void handle(String body, HttpStatus status) throws Exception {
    handler.handle(
        new MockClientHttpRequest(HttpMethod.GET, url),
        new MockClientHttpResponse(body.getBytes(StandardCharsets.UTF_8), status));
  }

  @Test
  void htmlBodyKeepsStatusAndBody() {
    assertThatThrownBy(() -> handle("<html>Bad Gateway</html>", HttpStatus.BAD_GATEWAY))
        .isInstanceOfSatisfying(
            RestClientResponseException.class,
            e -> {
              assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY);
              assertThat(e.getResponseBodyAsString()).contains("Bad Gateway");
            });
  }

  @Test
  void emptyBodyKeepsStatus() {
    assertThatThrownBy(() -> handle("", HttpStatus.NOT_FOUND))
        .isInstanceOf(RestClientResponseException.class);
  }

  /** httpclient5 는 본문 없는 응답에 null 을 준다. */
  @Test
  void nullBodyKeepsStatus() {
    var response =
        new MockClientHttpResponse(new byte[0], HttpStatus.NOT_FOUND) {
          @Override
          public InputStream getBody() {
            return null;
          }
        };
    assertThatThrownBy(
            () -> handler.handle(new MockClientHttpRequest(HttpMethod.PUT, url), response))
        .isInstanceOfSatisfying(
            RestClientResponseException.class,
            e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
  }

  @Test
  void blueskyResultBecomesBlueskyException() {
    assertThatThrownBy(() -> handle("{\"result\":{\"errorCode\":\"E1\"}}", HttpStatus.BAD_REQUEST))
        .isInstanceOf(BlueskyException.class);
  }

  /** api 의 5xx 가 호출한 쪽에서 4xx(사용자 잘못)로 바뀌면 안 된다. */
  @Test
  void blueskyResultKeepsServerErrorStatus() {
    assertThatThrownBy(
            () -> handle("{\"result\":{\"errorCode\":\"E1\"}}", HttpStatus.SERVICE_UNAVAILABLE))
        .isInstanceOfSatisfying(
            BlueskyException.class, e -> assertThat(e.getStatus()).isEqualTo(503));
    assertThatThrownBy(
            () -> handle("{\"result\":[{\"errorCode\":\"E1\"}]}", HttpStatus.INTERNAL_SERVER_ERROR))
        .isInstanceOfSatisfying(
            BlueskyException.class,
            e -> {
              assertThat(e.getStatus()).isEqualTo(500);
              assertThat(e.getErrorMessageList()).hasSize(1);
            });
  }
}
