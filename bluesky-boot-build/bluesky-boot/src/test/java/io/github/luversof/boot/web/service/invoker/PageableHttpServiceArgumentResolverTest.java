package io.github.luversof.boot.web.service.invoker;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.web.service.invoker.HttpRequestValues;
import org.springframework.web.util.UriComponentsBuilder;

class PageableHttpServiceArgumentResolverTest {

  private final PageableHttpServiceArgumentResolver resolver =
      new PageableHttpServiceArgumentResolver();

  @SuppressWarnings("unused")
  void sample(Pageable pageable, String other) {
    // MethodParameter 를 얻으려는 시그니처일 뿐 호출하지 않는다
  }

  private static MethodParameter parameter(int index) throws NoSuchMethodException {
    return new MethodParameter(
        PageableHttpServiceArgumentResolverTest.class.getDeclaredMethod(
            "sample", Pageable.class, String.class),
        index);
  }

  /** resolve 결과와 만들어진 요청 URI(query 포함). */
  private record Result(boolean resolved, String uri) {}

  private Result resolve(Object argument, int index) throws NoSuchMethodException {
    var builder = HttpRequestValues.builder().setUriTemplate("/list");
    var resolved = resolver.resolve(argument, parameter(index), builder);
    var values = builder.build();
    var uri =
        UriComponentsBuilder.fromUriString(values.getUriTemplate())
            .buildAndExpand(values.getUriVariables())
            .toUriString();
    return new Result(resolved, uri);
  }

  @Test
  void pagedWithSorts() throws NoSuchMethodException {
    var pageable =
        PageRequest.of(
            2, 20, Sort.by(Sort.Order.desc("createdDate"), Sort.Order.asc("title").ignoreCase()));

    assertThat(resolve(pageable, 0))
        .isEqualTo(
            new Result(
                true, "/list?page=2&size=20&sort=createdDate,desc&sort=title,asc,ignorecase"));
  }

  @Test
  void unpagedSendsOnlySort() throws NoSuchMethodException {
    assertThat(resolve(Pageable.unpaged(Sort.by("title")), 0))
        .isEqualTo(new Result(true, "/list?sort=title,asc"));
  }

  @Test
  void nullPageableIsHandledWithoutParameters() throws NoSuchMethodException {
    assertThat(resolve(null, 0)).isEqualTo(new Result(true, "/list"));
  }

  @Test
  void otherParameterIsLeftToOtherResolvers() throws NoSuchMethodException {
    assertThat(resolve("x", 1)).isEqualTo(new Result(false, "/list"));
  }
}
