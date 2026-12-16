package rocks.drnd.vluent_example;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class VluentExampleApplication {

  public static void main(String[] args) {
    SpringApplication.run(VluentExampleApplication.class, args);
  }
}
