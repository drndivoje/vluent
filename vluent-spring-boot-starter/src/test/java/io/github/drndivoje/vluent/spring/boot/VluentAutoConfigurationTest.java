package io.github.drndivoje.vluent.spring.boot;

import static io.github.drndivoje.vluent.api.Rules.notBlank;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.drndivoje.vluent.api.ValidationResult;
import io.github.drndivoje.vluent.api.Validator;
import io.github.drndivoje.vluent.api.Vluent;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.testng.annotations.Test;

public class VluentAutoConfigurationTest {

  private final WebApplicationContextRunner web =
      new WebApplicationContextRunner()
          .withConfiguration(AutoConfigurations.of(VluentAutoConfiguration.class));

  private final ApplicationContextRunner nonWeb =
      new ApplicationContextRunner()
          .withConfiguration(AutoConfigurations.of(VluentAutoConfiguration.class));

  public static class Person {
    public String getName() {
      return "";
    }
  }

  public static class Employee extends Person {}

  public static class Product {}

  public static class PersonValidator implements Validator<Person> {
    @Override
    public ValidationResult validate(Person value) {
      return ValidationResult.valid();
    }
  }

  @Configuration(proxyBeanMethods = false)
  static class ValidatorBeans {

    @Bean
    @Order(2)
    Validator<Person> personRules() {
      return Vluent.validator(Person.class).field("name", Person::getName, notBlank()).build();
    }

    @Bean
    @Order(1)
    PersonValidator personValidator() {
      return new PersonValidator();
    }

    @Bean
    Validator<Product> productRules() {
      return product -> ValidationResult.valid();
    }
  }

  @Configuration(proxyBeanMethods = false)
  static class RawValidatorBean {

    @Bean
    @SuppressWarnings("rawtypes")
    Validator rawValidator() {
      return value -> ValidationResult.valid();
    }
  }

  @Configuration(proxyBeanMethods = false)
  static class CustomProblemDetailsHandler {

    @Bean
    VluentProblemDetailsHandler customHandler() {
      return new VluentProblemDetailsHandler(null);
    }
  }

  @Test
  public void shouldRegisterWebIntegrationInServletApplication() {
    web.run(
        context -> {
          assertThat(context).hasSingleBean(VluentValidatorRegistry.class);
          assertThat(context).hasSingleBean(VluentValidatorBinderAdvice.class);
          assertThat(context).hasSingleBean(ValidatorInstanceFactoryPostProcessor.class);
          assertThat(context).doesNotHaveBean(VluentProblemDetailsHandler.class);
        });
  }

  @Test
  public void shouldNotRegisterWebIntegrationOutsideWebApplication() {
    nonWeb.run(
        context -> {
          assertThat(context).doesNotHaveBean(VluentValidatorRegistry.class);
          assertThat(context).doesNotHaveBean(VluentValidatorBinderAdvice.class);
          assertThat(context).hasSingleBean(ValidatorInstanceFactoryPostProcessor.class);
        });
  }

  @Test
  public void shouldNotRegisterWebIntegrationWithoutSpringMvc() {
    web.withClassLoader(new FilteredClassLoader("org.springframework.web.servlet"))
        .run(context -> assertThat(context).doesNotHaveBean(VluentValidatorBinderAdvice.class));
  }

  @Test
  public void shouldNotRegisterBeanValidationIntegrationWithoutBeanValidation() {
    nonWeb
        .withClassLoader(new FilteredClassLoader("jakarta.validation"))
        .run(
            context ->
                assertThat(context).doesNotHaveBean(ValidatorInstanceFactoryPostProcessor.class));
  }

  @Test
  public void shouldDisableWebIntegrationWithProperty() {
    web.withPropertyValues("vluent.web.enabled=false")
        .run(
            context -> {
              assertThat(context).doesNotHaveBean(VluentValidatorRegistry.class);
              assertThat(context).doesNotHaveBean(VluentValidatorBinderAdvice.class);
            });
  }

  @Test
  public void shouldEnableProblemDetailsWithProperty() {
    web.withPropertyValues("vluent.web.problem-details.enabled=true")
        .run(context -> assertThat(context).hasSingleBean(VluentProblemDetailsHandler.class));
  }

  @Test
  public void shouldPreferUserDefinedProblemDetailsHandler() {
    web.withPropertyValues("vluent.web.problem-details.enabled=true")
        .withUserConfiguration(CustomProblemDetailsHandler.class)
        .run(
            context -> {
              assertThat(context).hasSingleBean(VluentProblemDetailsHandler.class);
              assertThat(context).hasBean("customHandler");
            });
  }

  @Test
  public void shouldResolveValidatedTypesAndOrder() {
    web.withUserConfiguration(ValidatorBeans.class)
        .run(
            context -> {
              VluentValidatorRegistry registry = context.getBean(VluentValidatorRegistry.class);

              assertThat(registry.getRegistrations())
                  .extracting(
                      VluentValidatorRegistry.Registration::beanName,
                      VluentValidatorRegistry.Registration::type)
                  .containsExactly(
                      org.assertj.core.groups.Tuple.tuple("personValidator", Person.class),
                      org.assertj.core.groups.Tuple.tuple("personRules", Person.class),
                      org.assertj.core.groups.Tuple.tuple("productRules", Product.class));
            });
  }

  @Test
  public void shouldApplyValidatorsToSubtypes() {
    web.withUserConfiguration(ValidatorBeans.class)
        .run(
            context -> {
              VluentValidatorRegistry registry = context.getBean(VluentValidatorRegistry.class);

              assertThat(registry.springValidatorsFor(Employee.class)).hasSize(2);
              assertThat(registry.springValidatorsFor(Product.class)).hasSize(1);
              assertThat(registry.springValidatorsFor(String.class)).isEmpty();
            });
  }

  @Test
  public void shouldFailAtStartupIfValidatedTypeIsUnknown() {
    web.withUserConfiguration(RawValidatorBean.class)
        .run(
            context ->
                assertThat(context)
                    .getFailure()
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("rawValidator")
                    .hasMessageContaining("Validator<User>"));
  }
}
