package rocks.drnd.vluent_example.validation;

import static io.github.drndivoje.vluent.api.Rules.notNull;
import static io.github.drndivoje.vluent.api.ValidationResult.invalid;
import static io.github.drndivoje.vluent.api.ValidationResult.valid;

import io.github.drndivoje.vluent.api.DelegatingValidator;
import io.github.drndivoje.vluent.api.Validator;
import io.github.drndivoje.vluent.api.Vluent;
import java.time.LocalDate;
import org.springframework.stereotype.Component;
import rocks.drnd.vluent_example.dto.User;
import rocks.drnd.vluent_example.service.UserService;

/**
 * A Spring bean: the Vluent starter applies it to every {@code @Valid User} argument. Because it is
 * a bean, its rules can use other beans, here the {@link UserService}.
 */
@Component
public class UserValidator extends DelegatingValidator<User> {

  static final Validator<LocalDate> LEGAL_AGE =
      birthDate ->
          !birthDate.isAfter(LocalDate.now().minusYears(18))
              ? valid()
              : invalid("age.min", "must be at least 18 years old", 18);

  public UserValidator(UserService users) {
    super(rules(users));
  }

  private static Validator<User> rules(UserService users) {
    return Vluent.validator(User.class)
        .field("birthDate", User::birthDate, notNull().andThen(LEGAL_AGE))
        .rule(
            user ->
                users.existsByName(user.firstName(), user.lastName())
                    ? invalid("user.exists", "a user with this name already exists")
                        .at("lastName")
                    : valid())
        .build();
  }
}
