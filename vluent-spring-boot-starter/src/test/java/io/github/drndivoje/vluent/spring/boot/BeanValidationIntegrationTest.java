package io.github.drndivoje.vluent.spring.boot;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.drndivoje.vluent.api.ValidateBeanWith;
import io.github.drndivoje.vluent.api.ValidationResult;
import io.github.drndivoje.vluent.api.Validator;
import jakarta.validation.ConstraintViolation;
import java.util.Set;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.testng.annotations.Test;

/** {@code @ValidateBeanWith} validators can use Spring beans. */
public class BeanValidationIntegrationTest {

  /** A Spring bean that a validator depends on. */
  public static class BlockedCustomers {
    public boolean isBlocked(String customer) {
      return "mallory".equals(customer);
    }
  }

  /** Has no no-argument constructor: it can only be created with constructor injection. */
  public static class NotBlockedValidator implements Validator<Order> {

    private final BlockedCustomers blockedCustomers;

    public NotBlockedValidator(BlockedCustomers blockedCustomers) {
      this.blockedCustomers = blockedCustomers;
    }

    @Override
    public ValidationResult validate(Order order) {
      return blockedCustomers.isBlocked(order.customer())
          ? ValidationResult.invalid("customer.blocked", "customer is blocked").at("customer")
          : ValidationResult.valid();
    }
  }

  @ValidateBeanWith(NotBlockedValidator.class)
  public record Order(String customer) {}

  /** A validator that is a Spring bean itself. */
  public static class CountingValidator implements Validator<Invoice> {

    int calls;

    @Override
    public ValidationResult validate(Invoice invoice) {
      calls++;
      return ValidationResult.valid();
    }
  }

  @ValidateBeanWith(CountingValidator.class)
  public record Invoice(String number) {}

  @Configuration(proxyBeanMethods = false)
  static class Beans {

    @Bean
    BlockedCustomers blockedCustomers() {
      return new BlockedCustomers();
    }

    @Bean
    CountingValidator countingValidator() {
      return new CountingValidator();
    }

    @Bean
    LocalValidatorFactoryBean validator() {
      return new LocalValidatorFactoryBean();
    }
  }

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner()
          .withConfiguration(AutoConfigurations.of(VluentAutoConfiguration.class))
          .withUserConfiguration(Beans.class);

  @Test
  public void shouldCreateValidatorWithConstructorInjection() {
    runner.run(
        context -> {
          jakarta.validation.Validator validator = context.getBean(LocalValidatorFactoryBean.class);

          Set<ConstraintViolation<Order>> violations = validator.validate(new Order("mallory"));

          assertThat(violations)
              .extracting(v -> v.getPropertyPath().toString(), ConstraintViolation::getMessage)
              .containsExactly(
                  org.assertj.core.groups.Tuple.tuple("customer", "customer is blocked"));
          assertThat(validator.validate(new Order("alice"))).isEmpty();
        });
  }

  @Test
  public void shouldUseValidatorBeanIfPresent() {
    runner.run(
        context -> {
          jakarta.validation.Validator validator = context.getBean(LocalValidatorFactoryBean.class);

          validator.validate(new Invoice("1"));

          assertThat(context.getBean(CountingValidator.class).calls).isEqualTo(1);
        });
  }
}
