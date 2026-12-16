package rocks.drnd.vluent_example;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Today is always 2030-06-15, so the date rules have the same result on every run. */
@TestConfiguration
public class FixedClockConfig {

  public static final Clock CLOCK =
      Clock.fixed(Instant.parse("2030-06-15T10:00:00Z"), ZoneOffset.UTC);

  @Bean
  @Primary
  Clock fixedClock() {
    return CLOCK;
  }
}
