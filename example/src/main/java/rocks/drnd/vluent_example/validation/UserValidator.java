package rocks.drnd.vluent_example.validation;

import static io.github.drndivoje.vluent.api.Rules.check;
import static io.github.drndivoje.vluent.api.Rules.notNull;
import static io.github.drndivoje.vluent.api.ValidationResult.invalid;
import static io.github.drndivoje.vluent.api.ValidationResult.valid;

import io.github.drndivoje.vluent.api.DelegatingValidator;
import io.github.drndivoje.vluent.api.Validator;
import io.github.drndivoje.vluent.api.Vluent;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.stereotype.Component;
import rocks.drnd.vluent_example.dto.CreateUserRequest;
import rocks.drnd.vluent_example.persistence.UserRepository;

/**
 * A Spring bean: the Vluent starter applies it to every {@code @Valid CreateUserRequest} argument.
 * Because it is a bean, its rules can use other beans, here the {@link UserRepository}.
 */
@Component
public class UserValidator extends DelegatingValidator<CreateUserRequest> {

  private static final Validator<String> DISPOSABLE_EMAIL =
      check(email -> email.endsWith("@mailinator.com"), "email.disposable", "must be disposable");

  static final Validator<String> NOT_DISPOSABLE =
      DISPOSABLE_EMAIL
          .invert()
          .withCode("email.blocked")
          .withMessage("must not be a disposable address");

  public UserValidator(UserRepository users, Clock clock) {
    super(
        Vluent.validator(CreateUserRequest.class)
            .field("birthDate", CreateUserRequest::birthDate, notNull().andThen(legalAge(clock)))
            .field(
                "email",
                CreateUserRequest::email,
                // each step runs only if the previous one passed, so the database is asked last
                CommonRules.EMAIL.andThen(NOT_DISPOSABLE).andThen(notTaken(users)))
            .build());
  }

  static Validator<LocalDate> legalAge(Clock clock) {
    return birthDate ->
        !birthDate.isAfter(LocalDate.now(clock).minusYears(18))
            ? valid()
            : invalid("age.min", "must be at least 18 years old", 18);
  }

  private static Validator<String> notTaken(UserRepository users) {
    return check(
        email -> !users.existsByEmailIgnoreCase(email), "email.taken", "is already registered");
  }
}
