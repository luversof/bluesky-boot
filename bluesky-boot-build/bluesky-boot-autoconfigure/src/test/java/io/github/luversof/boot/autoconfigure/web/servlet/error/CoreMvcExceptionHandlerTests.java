package io.github.luversof.boot.autoconfigure.web.servlet.error;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.webmvc.autoconfigure.error.ErrorViewResolver;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.context.support.MessageSourceAccessor;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockServletContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.BindException;
import org.springframework.web.accept.ContentNegotiationManager;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import io.github.luversof.boot.autoconfigure.web.util.ExceptionUtil;
import io.github.luversof.boot.context.ApplicationContextUtil;
import io.github.luversof.boot.core.CoreBaseProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** 화면/JSON 응답은 예외가 난 핸들러로 고른다. 예외 처리기는 그 핸들러를 매핑이 요청에 남긴 값에서 읽는다(예전에는 예외마다 매핑 전체로 다시 찾았다). */
class CoreMvcExceptionHandlerTests {

  private static final String ERROR_VIEW = "error-view";

  private ApplicationContext previousContext;
  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    previousContext = ApplicationContextUtil.getApplicationContext();
    var context = new GenericApplicationContext();
    context.getBeanFactory().registerSingleton("coreBaseProperties", new CoreBaseProperties());
    context
        .getBeanFactory()
        .registerSingleton("contentNegotiationManager", new ContentNegotiationManager());
    context
        .getBeanFactory()
        .registerSingleton(
            "messageSourceAccessor", new MessageSourceAccessor(new StaticMessageSource()));
    context.refresh();
    ApplicationContextUtil.setApplicationContext(context);
    // Spring Boot 의 DefaultErrorViewResolver 처럼 상태를 싣지 않는다
    ErrorViewResolver errorViewResolver =
        (request, status, model) -> new ModelAndView(ERROR_VIEW, model);
    ExceptionUtil.setErrorViewResolverList(List.of(errorViewResolver));

    mockMvc =
        MockMvcBuilders.standaloneSetup(new FailingController())
            .setControllerAdvice(new CoreMvcExceptionHandler())
            .build();
  }

  @AfterEach
  void tearDown() {
    ApplicationContextUtil.setApplicationContext(previousContext);
    ExceptionUtil.setErrorViewResolverList(null);
  }

  @Test
  void jsonHandlerGetsProblemDetail() throws Exception {
    mockMvc
        .perform(get("/json").accept(MediaType.ALL))
        .andExpect(status().isInternalServerError())
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
  }

  /** 5xx 원문 메시지는 SQL · 경로 같은 내부 구조를 담을 수 있어 응답에 싣지 않는다. */
  @Test
  void serverErrorResponseHidesRawExceptionMessage() throws Exception {
    mockMvc
        .perform(get("/json").accept(MediaType.ALL))
        .andExpect(status().isInternalServerError())
        .andExpect(content().string(not(containsString("json handler failed"))));
  }

  @Test
  void pageHandlerGetsErrorView() throws Exception {
    mockMvc
        .perform(get("/page").accept(MediaType.ALL))
        .andExpect(status().isInternalServerError())
        .andExpect(forwardedUrl(ERROR_VIEW));
  }

  @Test
  void requestWithoutHandlerStillGetsResponse() throws Exception {
    mockMvc
        .perform(post("/json").accept(MediaType.TEXT_HTML))
        .andExpect(status().isMethodNotAllowed())
        .andExpect(forwardedUrl(ERROR_VIEW));
  }

  /** 파라미터가 붙은 JSON · +json Accept 도 JSON 으로 본다(예전엔 equals 비교라 HTML 오류 화면으로 갔다). */
  @Test
  void jsonAcceptWithParameterOrSuffixGetsProblemDetail() throws Exception {
    for (var accept : List.of("application/json;charset=UTF-8", "application/problem+json")) {
      mockMvc
          .perform(get("/page").header("Accept", accept))
          .andExpect(status().isInternalServerError())
          .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }
  }

  /** HttpStatus 에 없는 상태(499)도 화면 요청에서 처리기가 깨지지 않고 그 상태로 응답한다. */
  @Test
  void nonStandardStatusOnPageRequest() throws Exception {
    mockMvc.perform(get("/status499").accept(MediaType.ALL)).andExpect(status().is(499));
  }

  /** 타입이 안 맞는 파라미터는 400 이다(예전엔 500 + ERROR 스택). */
  @Test
  void typeMismatchIsBadRequest() throws Exception {
    mockMvc
        .perform(get("/typed").param("id", "abc").accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isBadRequest());
  }

  /**
   * 정적 자원처럼 HandlerMethod 가 아닌 핸들러에서 난 예외도 처리한다 - 예전엔 HandlerMethod 인자를 채우지 못해 처리기가 실패했다(지원하지 않는
   * 브라우저 인터셉터는 정적 자원 매핑에도 걸린다).
   */
  @Test
  void exceptionFromNonHandlerMethodHandlerIsHandled() throws Exception {
    var webContext = new AnnotationConfigWebApplicationContext();
    webContext.setServletContext(new MockServletContext());
    webContext.register(ResourceHandlerConfig.class);
    webContext.refresh();
    try {
      MockMvcBuilders.webAppContextSetup(webContext)
          .build()
          .perform(get("/static/app.js").accept(MediaType.APPLICATION_JSON))
          .andExpect(status().isBadRequest())
          .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    } finally {
      webContext.close();
    }
  }

  @Configuration
  @EnableWebMvc
  static class ResourceHandlerConfig implements WebMvcConfigurer {

    @Bean
    CoreMvcExceptionHandler coreMvcExceptionHandler() {
      return new CoreMvcExceptionHandler();
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
      registry.addResourceHandler("/static/**").addResourceLocations("classpath:/static/");
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
      registry.addInterceptor(
          new HandlerInterceptor() {
            @Override
            public boolean preHandle(
                HttpServletRequest request, HttpServletResponse response, Object handler)
                throws Exception {
              throw new BindException(new Object(), "target");
            }
          });
    }
  }

  @RestController
  static class FailingController {

    @GetMapping("/status499")
    String status499() {
      throw new org.springframework.web.server.ResponseStatusException(
          org.springframework.http.HttpStatusCode.valueOf(499));
    }

    @GetMapping(value = "/typed", produces = MediaType.APPLICATION_JSON_VALUE)
    String typed(@org.springframework.web.bind.annotation.RequestParam("id") Long id) {
      return String.valueOf(id);
    }

    @GetMapping(value = "/json", produces = MediaType.APPLICATION_JSON_VALUE)
    String json() {
      throw new IllegalStateException("json handler failed");
    }

    @GetMapping("/page")
    String page() {
      throw new IllegalStateException("page handler failed");
    }
  }
}
