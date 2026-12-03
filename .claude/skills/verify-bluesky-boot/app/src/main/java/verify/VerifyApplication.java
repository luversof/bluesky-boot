package verify;

import io.github.luversof.boot.context.BlueskyContextHolder;
import io.github.luversof.boot.exception.BlueskyException;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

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
}
