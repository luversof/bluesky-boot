package io.github.luversof.boot.data.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PagedModel;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** api 가 VIA_DTO(PagedModel) 로 보낸 페이지를 그대로 읽는다 - 예전엔 페이징 값이 전부 0 이고 toPage() 가 예외였다. */
class PageResponseTest {

  private final JsonMapper jsonMapper = JsonMapper.builder().build();

  @Test
  void readsViaDtoPage() {
    var json =
        jsonMapper.writeValueAsString(
            new PagedModel<>(new PageImpl<>(List.of("a", "b"), PageRequest.of(1, 2), 5)));

    PageResponse<String> response =
        jsonMapper.readValue(json, new TypeReference<PageResponse<String>>() {});
    var page = response.toPage();

    assertThat(response.empty()).isFalse();
    assertThat(page.getContent()).containsExactly("a", "b");
    assertThat(page.getNumber()).isEqualTo(1);
    assertThat(page.getSize()).isEqualTo(2);
    assertThat(page.getTotalElements()).isEqualTo(5);
    assertThat(page.getTotalPages()).isEqualTo(3);
  }

  @Test
  void missingPageStillGivesPage() {
    var response = new PageResponse<String>(null, null);

    assertThat(response.empty()).isTrue();
    assertThat(response.toPage().getContent()).isEmpty();
  }
}
