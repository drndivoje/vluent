package io.github.drndivoje.vluent.spring.boot;

import static io.github.drndivoje.vluent.api.Rules.check;
import static io.github.drndivoje.vluent.api.Rules.notNull;
import static io.github.drndivoje.vluent.api.ValidationResult.invalid;
import static io.github.drndivoje.vluent.api.ValidationResult.valid;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.drndivoje.vluent.api.Validator;
import io.github.drndivoje.vluent.api.Vluent;
import io.github.drndivoje.vluent.api.VluentSpringValidator;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.Set;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.testng.annotations.Test;

/**
 * The Spring Boot examples of README.md, in compilable form. Keep them in sync: when an example in
 * the README changes, change it here too.
 */
public class ReadmeSpringExamplesTest {

  public record User(String email, LocalDate birthDate) {}

  public static class UserRepository {
    private final Set<String> emails = Set.of("taken@example.com");

    public boolean existsByEmail(String email) {
      return emails.contains(email);
    }
  }

  static final Validator<LocalDate> LEGAL_AGE =
      birthDate ->
          !birthDate.isAfter(LocalDate.now().minusYears(18))
              ? valid()
              : invalid("age.min", "must be at least 18 years old", 18);

  @Configuration
  static class ValidationConfig {

    @Bean
    Validator<User> userValidator(UserRepository users) {
      return Vluent.validator(User.class)
          .field("birthDate", User::birthDate, notNull().andThen(LEGAL_AGE))
          .field(
              "email",
              User::email,
              check(email -> !users.existsByEmail(email), "email.taken", "is already registered"))
          .build();
    }
  }

  @RestController
  static class UserController {

    @PostMapping("/users")
    ResponseEntity<User> create(@RequestBody @Valid User user) {
      return ResponseEntity.ok(user);
    }
  }

  @Configuration(proxyBeanMethods = false)
  @EnableWebMvc
  static class App {

    @Bean
    UserRepository userRepository() {
      return new UserRepository();
    }

    @Bean
    UserController userController() {
      return new UserController();
    }
  }

  @Test
  public void validatorBeanExample() {
    new WebApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(VluentAutoConfiguration.class))
        .withUserConfiguration(App.class, ValidationConfig.class)
        .withPropertyValues("vluent.web.problem-details.enabled=true")
        .run(
            context ->
                MockMvcBuilders.webAppContextSetup(context)
                    .build()
                    .perform(
                        post("/users")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(
                                "{\"email\":\"taken@example.com\",\"birthDate\":\"2020-01-01\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value("Validation failed"))
                    .andExpect(
                        jsonPath("$.errors[?(@.field == 'birthDate')].code").value("age.min"))
                    .andExpect(
                        jsonPath("$.errors[?(@.field == 'email')].code").value("email.taken")));
  }

  // --- "Without Spring Boot" ---

  static final Validator<User> USER = Vluent.validator(User.class).build();

  static class PlainSpringController {

    @InitBinder("user")
    void initBinder(WebDataBinder binder) {
      binder.addValidators(new VluentSpringValidator<>(User.class, USER));
    }
  }
}
