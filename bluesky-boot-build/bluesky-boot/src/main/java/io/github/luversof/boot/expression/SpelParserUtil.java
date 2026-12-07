package io.github.luversof.boot.expression;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.expression.Expression;
import org.springframework.expression.ParserContext;
import org.springframework.expression.common.TemplateParserContext;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.MapAccessor;
import org.springframework.expression.spel.support.SimpleEvaluationContext;

/**
 * map 을 root 와 변수로 두고 SpEL 식(또는 #{} 템플릿)을 평가한다.
 *
 * <p>식은 DB 설정값에서도 오므로(dynamiccrud columnFormat) {@link SimpleEvaluationContext} 로 평가한다 - 타입
 * 참조(T(..)) · 생성자(new) · bean 참조가 막힌다. 예전 StandardEvaluationContext 에서는 설정을 고칠 수 있는 사람이
 * T(java.lang.Runtime) 로 서버 명령을 실행할 수 있었다.
 */
public final class SpelParserUtil {

  private SpelParserUtil() {}

  private static final SpelExpressionParser PARSER = new SpelExpressionParser();

  private static final ParserContext CONTEXT = new TemplateParserContext();

  // 식 문자열은 애너테이션 · 설정값이라 종류가 한정된다 - 행마다 다시 파싱하지 않는다
  private static final Map<String, Expression> EXPRESSION_CACHE = new ConcurrentHashMap<>();

  @SuppressWarnings("rawtypes")
  public static String parse(String expressionString, Map sourceMap) {
    var expression =
        EXPRESSION_CACHE.computeIfAbsent(
            expressionString,
            key ->
                PARSER.parseExpression(
                    key, key.contains(CONTEXT.getExpressionPrefix()) ? CONTEXT : null));
    var evaluationContext =
        SimpleEvaluationContext.forPropertyAccessors(new MapAccessor())
            .withInstanceMethods()
            .withRootObject(sourceMap)
            .build();
    sourceMap.forEach((key, value) -> evaluationContext.setVariable(String.valueOf(key), value));
    return String.valueOf(expression.getValue(evaluationContext));
  }
}
