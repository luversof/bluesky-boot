package io.github.luversof.boot.autoconfigure.uuid;

import java.security.SecureRandom;
import java.time.Instant;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import com.github.f4b6a3.uuid.alt.GUID;

import io.github.luversof.boot.context.BlueskyContextHolder;
import io.github.luversof.boot.uuid.UuidGenerator;
import io.github.luversof.boot.uuid.UuidGeneratorGroupProperties;
import io.github.luversof.boot.uuid.UuidGeneratorModuleProperties;
import io.github.luversof.boot.uuid.UuidGeneratorProperties;

@AutoConfiguration("blueskyBootUuidGeneratorAutoConfiguration")
@ConditionalOnClass(GUID.class)
@EnableConfigurationProperties({
  UuidGeneratorProperties.class,
  UuidGeneratorModuleProperties.class,
  UuidGeneratorGroupProperties.class
})
public class UuidGeneratorAutoConfiguration {

  // 인자 없는 GUID.vN() 은 ThreadLocalRandom(암호용 아님)이라 URL 에 나가는 id 를 짐작할 수 있다
  private static final SecureRandom RANDOM = new SecureRandom();

  @Bean
  UuidGenerator uuidGenerator() {
    return () ->
        switch (BlueskyContextHolder.getProperties(UuidGeneratorProperties.class).getVersion()) {
          case V1 -> GUID.v1(Instant.now(), RANDOM).toUUID();
          case V4 -> GUID.v4(RANDOM).toUUID();
          case V6 -> GUID.v6(Instant.now(), RANDOM).toUUID();
          case V7 -> GUID.v7(Instant.now(), RANDOM).toUUID();
        };
  }
}
