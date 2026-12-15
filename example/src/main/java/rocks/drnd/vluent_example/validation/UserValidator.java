package rocks.drnd.vluent_example.validation;

import static io.github.drndivoje.vluent.api.Rules.notNull;
import static io.github.drndivoje.vluent.api.ValidationResult.invalid;
import static io.github.drndivoje.vluent.api.ValidationResult.valid;

import io.github.drndivoje.vluent.api.DelegatingValidator;
import io.github.drndivoje.vluent.api.Validator;
import io.github.drndivoje.vluent.api.Vluent;
import java.time.LocalDate;
import rocks.drnd.vluent_example.dto.User;

public class UserValidator extends DelegatingValidator<User> {

  static final Validator<LocalDate> LEGAL_AGE =
      birthDate ->
          !birthDate.isAfter(LocalDate.now().minusYears(18))
              ? valid()
              : invalid("age.min", "must be at least 18 years old", 18);

  static final Validator<User> RULES =
      Vluent.validator(User.class)
          .field("birthDate", User::birthDate, notNull().andThen(LEGAL_AGE))
          .build();

  public UserValidator() {
    super(RULES);
  }
}
