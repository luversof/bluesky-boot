package io.github.luversof.boot.expression;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.expression.spel.SpelEvaluationException;

/** htmx 응답 헤더가 쓰는 SpEL 해석 - 일반 식과 #{} 템플릿을 둘 다 받는다. */
class SpelParserTest {

  private static final Map<String, String> SOURCE =
      Map.of("keyA", "a값", "keyB", "b값", "isEnable", "true");

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      quoteCharacter = '"', // textBlock 에서 # 으로 시작하는 줄은 주석이라 따옴표로 감싼다
      textBlock =
          """
          '테스트해봄'                                       | 테스트해봄
          '테스트' + '해봄'                                  | 테스트해봄
          'abc'.substring(1, 3)                             | bc
          2 < -5.0                                          | false
          "#{keyA}"                                           | a값
          "#{keyA}을 호출해 봄"                                | a값을 호출해 봄
          "#{keyA}, #{keyB} 을 호출해 봄"                      | a값, b값 을 호출해 봄
          "#{keyA} + ':' + #{keyB}"                           | a값 + ':' + b값
          "#keyA + ':' + #keyB"                               | a값:b값
          "#{keyA}을 호출해 보면서 '쉼표'를 사용하면"            | a값을 호출해 보면서 '쉼표'를 사용하면
          'Hello World'.concat('!')                         | Hello World!
          "#isEnable ? 'A' : 'B'"                             | A
          "#{keyA == keyB}"                                   | false
          "#keyA == keyB"                                     | false
          "#keyA.toUpperCase()"                               | A값
          """)
  void parse(String expression, String expected) {
    assertThat(SpelParserUtil.parse(expression, SOURCE)).isEqualTo(expected);
  }

  /** 식은 DB 설정값에서도 온다 - 타입 참조 · 생성자로 임의 코드를 부를 수 없어야 한다. */
  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      quoteCharacter = '"',
      textBlock =
          """
          "#{T(java.lang.Runtime).getRuntime().availableProcessors()}"
          T(java.lang.System).getProperty('user.home')
          new String('hello world').toUpperCase()
          """)
  void rejectsTypeReferenceAndConstructor(String expression) {
    assertThatThrownBy(() -> SpelParserUtil.parse(expression, SOURCE))
        .isInstanceOf(SpelEvaluationException.class);
  }
}
