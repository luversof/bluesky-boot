package verify;

import io.github.luversof.boot.context.BlueskyContextHolder;
import io.github.luversof.boot.exception.BlueskyException;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.error.ErrorAttributeOptions;
import org.springframework.boot.webmvc.error.DefaultErrorAttributes;
import org.springframework.context.annotation.Bean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.WebRequest;

/** Throwaway consumer app: exposes what bluesky-boot resolved for the current request. */
@SpringBootApplication
@RestController
public class VerifyApplication {

  public static void main(String[] args) {
    SpringApplication.run(VerifyApplication.class, args);
  }

  @GetMapping("/verify/context")
  Map<String, Object> context(Locale locale) {
    var context = BlueskyContextHolder.getContext();
    var result = new LinkedHashMap<String, Object>();
    result.put("moduleName", context == null ? null : context.getModuleName());
    result.put("locale", locale.toString());
    return result;
  }

  @GetMapping("/verify/error")
  void error() {
    throw new BlueskyException("VERIFY_ERROR", 409);
  }

  /** Goes through the container's ERROR dispatch to /error, unlike /verify/error. */
  @GetMapping("/verify/send-error")
  void sendError(HttpServletResponse response) throws IOException {
    response.sendError(410);
  }

  /** Adds the module that /error sees to its JSON answer. */
  @Bean
  DefaultErrorAttributes errorAttributes() {
    return new DefaultErrorAttributes() {
      @Override
      public Map<String, Object> getErrorAttributes(WebRequest request, ErrorAttributeOptions options) {
        var attributes = super.getErrorAttributes(request, options);
        attributes.put("moduleName", BlueskyContextHolder.getContext().getModuleName());
        return attributes;
      }
    };
  }
}
