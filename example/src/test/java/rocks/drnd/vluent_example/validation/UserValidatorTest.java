package rocks.drnd.vluent_example.validation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.drndivoje.vluent.api.ValidationError;
import io.github.drndivoje.vluent.api.Validator;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import rocks.drnd.vluent_example.FixedClockConfig;
import rocks.drnd.vluent_example.dto.CreateUserRequest;
import rocks.drnd.vluent_example.persistence.UserRepository;

/** Rules are plain objects: no Spring context needed. */
class UserValidatorTest {

  private static final LocalDate ADULT = LocalDate.of(1990, 1, 1);

  private final UserRepository users = mock(UserRepository.class);
  private final UserValidator validator = new UserValidator(users, FixedClockConfig.CLOCK);

  @Test
  void legalAgeStartsOnThe18thBirthday() {
    Validator<LocalDate> legalAge = UserValidator.legalAge(FixedClockConfig.CLOCK);

    assertThat(legalAge.validate(LocalDate.of(2012, 6, 15)).isValid()).isTrue();
    assertThat(legalAge.validate(LocalDate.of(2012, 6, 16)).getErrors())
        .containsExactly(
            new ValidationError("", "age.min", "must be at least 18 years old", List.of(18)));
  }

  @Test
  void disposableAddressesAreBlocked() {
    assertThat(UserValidator.NOT_DISPOSABLE.validate("ada@example.com").isValid()).isTrue();
    assertThat(UserValidator.NOT_DISPOSABLE.validate("ada@mailinator.com").getErrors())
        .extracting(ValidationError::code)
        .containsExactly("email.blocked");
  }

  @Test
  void emailMustNotBeTaken() {
    when(users.existsByEmailIgnoreCase("ada@example.com")).thenReturn(true);

    assertThat(validator.validate(user("ada@example.com")).getErrors())
        .extracting(ValidationError::path, ValidationError::code)
        .containsExactly(tuple("email", "email.taken"));
  }

  @Test
  void databaseIsNotAskedForAMalformedEmail() {
    assertThat(validator.validate(user("not an email")).getErrors())
        .extracting(ValidationError::code)
        .containsExactly("Email");
    verifyNoInteractions(users);
  }

  private static CreateUserRequest user(String email) {
    return new CreateUserRequest("Ada", "Lovelace", ADULT, email);
  }
}
