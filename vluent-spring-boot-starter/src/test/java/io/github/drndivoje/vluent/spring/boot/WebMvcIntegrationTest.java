package io.github.drndivoje.vluent.spring.boot;

import static io.github.drndivoje.vluent.api.Rules.email;
import static io.github.drndivoje.vluent.api.Rules.min;
import static io.github.drndivoje.vluent.api.Rules.notBlank;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.drndivoje.vluent.api.Validator;
import io.github.drndivoje.vluent.api.Vluent;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.Locale;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.testng.annotations.Test;

/** End-to-end tests with Spring MVC: Vluent validator beans run for {@code @Valid} arguments. */
public class WebMvcIntegrationTest {

  public record Signup(@NotBlank String name, String email, Integer age) {}

  @RestController
  static class SignupController {

    @PostMapping("/form")
    String form(@Valid Signup signup) {
      return "ok";
    }

    @PostMapping("/json")
    String json(@RequestBody @Valid Signup signup) {
      return "ok";
    }
  }

  @Configuration(proxyBeanMethods = false)
  @EnableWebMvc
  static class WebConfig {

    @Bean
    SignupController signupController() {
      return new SignupController();
    }

    @Bean
    Validator<Signup> signupRules() {
      return Vluent.validator(Signup.class)
          .field("email", Signup::email, notBlank().andThen(email()))
          .field("age", Signup::age, min(18))
          .build();
    }
  }

  @Configuration(proxyBeanMethods = false)
  static class GermanMessages {

    @Bean
    StaticMessageSource messageSource() {
      StaticMessageSource messages = new StaticMessageSource();
      messages.addMessage("Email", Locale.GERMAN, "keine gültige E-Mail-Adresse");
      messages.addMessage("Min", Locale.GERMAN, "muss mindestens {0} sein");
      return messages;
    }
  }

  private final WebApplicationContextRunner runner =
      new WebApplicationContextRunner()
          .withConfiguration(AutoConfigurations.of(VluentAutoConfiguration.class))
          .withUserConfiguration(WebConfig.class);

  private static MockMvc mockMvc(WebApplicationContext context) {
    return MockMvcBuilders.webAppContextSetup(context).build();
  }

  @Test
  public void shouldReportVluentAndBeanValidationErrorsTogether() {
    runner.run(
        context -> {
          MvcResult result =
              mockMvc(context)
                  .perform(post("/form").param("name", " ").param("email", "x").param("age", "17"))
                  .andExpect(status().isBadRequest())
                  .andReturn();

          MethodArgumentNotValidException exception =
              (MethodArgumentNotValidException) result.getResolvedException();
          assertThat(exception.getBindingResult().getFieldErrors())
              .extracting(FieldError::getField, FieldError::getCode)
              .containsExactlyInAnyOrder(
                  org.assertj.core.groups.Tuple.tuple("name", "NotBlank"),
                  org.assertj.core.groups.Tuple.tuple("email", "Email"),
                  org.assertj.core.groups.Tuple.tuple("age", "Min"));
          FieldError age = exception.getBindingResult().getFieldError("age");
          assertThat(age.getArguments()).containsExactly(18);
        });
  }

  @Test
  public void shouldValidateRequestBody() {
    runner.run(
        context ->
            mockMvc(context)
                .perform(
                    post("/json")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Bob\",\"email\":\"bob\",\"age\":30}"))
                .andExpect(status().isBadRequest()));
  }

  @Test
  public void shouldAcceptValidRequest() {
    runner.run(
        context ->
            mockMvc(context)
                .perform(
                    post("/json")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Bob\",\"email\":\"bob@example.com\",\"age\":30}"))
                .andExpect(status().isOk())
                .andExpect(content().string("ok")));
  }

  @Test
  public void shouldNotApplyValidatorsWhenDisabled() {
    runner
        .withPropertyValues("vluent.web.enabled=false")
        .run(
            context ->
                mockMvc(context)
                    .perform(
                        post("/form").param("name", "Bob").param("email", "x").param("age", "1"))
                    .andExpect(status().isOk()));
  }

  @Test
  public void shouldReturnProblemDetailsWhenEnabled() {
    runner
        .withPropertyValues("vluent.web.problem-details.enabled=true")
        .run(
            context ->
                mockMvc(context)
                    .perform(
                        post("/form").param("name", " ").param("email", "x").param("age", "17"))
                    .andExpect(status().isBadRequest())
                    .andExpect(
                        content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.detail").value("Validation failed"))
                    .andExpect(jsonPath("$.errors.length()").value(3))
                    .andExpect(jsonPath("$.errors[?(@.field == 'age')].code").value("Min"))
                    .andExpect(
                        jsonPath("$.errors[?(@.field == 'age')].message")
                            .value("must be greater than or equal to 18"))
                    .andExpect(jsonPath("$.errors[?(@.field == 'name')].code").value("NotBlank")));
  }

  @Test
  public void shouldResolveProblemDetailMessagesWithMessageSource() {
    runner
        .withPropertyValues("vluent.web.problem-details.enabled=true")
        .withUserConfiguration(GermanMessages.class)
        .run(
            context ->
                mockMvc(context)
                    .perform(
                        post("/form")
                            .locale(Locale.GERMAN)
                            .param("name", "Bob")
                            .param("email", "x")
                            .param("age", "17"))
                    .andExpect(status().isBadRequest())
                    .andExpect(
                        jsonPath("$.errors[?(@.field == 'email')].message")
                            .value("keine gültige E-Mail-Adresse"))
                    .andExpect(
                        jsonPath("$.errors[?(@.field == 'age')].message")
                            .value("muss mindestens 18 sein")));
  }
}
