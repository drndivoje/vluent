package rocks.drnd.vluent_example.validation;

import static io.github.drndivoje.vluent.api.ValidationResult.invalid;
import static io.github.drndivoje.vluent.api.ValidationResult.valid;

import io.github.drndivoje.vluent.api.ValidationResult;
import io.github.drndivoje.vluent.api.Validator;
import io.github.drndivoje.vluent.api.Vluent;
import java.time.LocalDate;
import rocks.drnd.vluent_example.dto.User;

public class UserValidator implements Validator<User> {

  static final Validator<LocalDate> REQUIRED =
      birthDate -> birthDate != null ? valid() : invalid("required", "must not be null");

  static final Validator<LocalDate> LEGAL_AGE =
      birthDate ->
          birthDate == null || !birthDate.isAfter(LocalDate.now().minusYears(18))
              ? valid()
              : invalid("age.min", "must be at least 18 years old", 18);

  @Override
  public ValidationResult validate(User user) {
    return Vluent.createValidation()
        .on("birthDate", user.birthDate(), REQUIRED)
        .on("birthDate", user.birthDate(), LEGAL_AGE)
        .validate();
  }
}
