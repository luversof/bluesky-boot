package io.github.luversof.boot.data.domain;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PagedModel.PageMetadata;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * {@code PageSerializationMode.VIA_DTO} 로 내보낸 페이지 응답을 받는 형식: {@code {"content":[...],
 * "page":{"size","number","totalElements","totalPages"}}}.
 *
 * <p>예전엔 페이징 값을 최상위에서 찾아 전부 0 이었고, toPage() 가 {@code PageRequest.of(0, 0)} 에서 예외를 냈다.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PageResponse<T>(List<T> content, PageMetadata page) {

  public boolean empty() {
    return content == null || content.isEmpty();
  }

  /** PageResponse → Page (도메인 내부용) */
  public Page<T> toPage() {
    var list = content == null ? List.<T>of() : content;
    if (page == null || page.size() < 1) {
      return new PageImpl<>(list);
    }
    return new PageImpl<>(
        list, PageRequest.of((int) page.number(), (int) page.size()), page.totalElements());
  }
}
