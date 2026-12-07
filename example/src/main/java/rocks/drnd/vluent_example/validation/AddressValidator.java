package rocks.drnd.vluent_example.validation;

import static io.github.drndivoje.vluent.api.ValidationResult.invalid;
import static io.github.drndivoje.vluent.api.ValidationResult.valid;

import io.github.drndivoje.vluent.api.Precondition;
import io.github.drndivoje.vluent.api.ValidationResult;
import io.github.drndivoje.vluent.api.Validator;
import io.github.drndivoje.vluent.api.Vluent;
import rocks.drnd.vluent_example.dto.Address;

public class AddressValidator implements Validator<Address> {

  static final Validator<String> ZIP_CODE_PRESENT =
      zipCode ->
          zipCode != null && !zipCode.isBlank()
              ? valid()
              : invalid("required", "zip code is required");

  static final Validator<String> GERMAN_ZIP_CODE =
      zipCode ->
          zipCode == null || zipCode.matches("\\d{5}")
              ? valid()
              : invalid("zip.de", "German zip code must have 5 digits", 5);

  @Override
  public ValidationResult validate(Address address) {
    Precondition isGermany = () -> "DE".equals(address.country());

    return Vluent.createValidation()
        .on("zipCode", address.zipCode(), ZIP_CODE_PRESENT)
        .when(isGermany)
        .then("zipCode", address.zipCode(), GERMAN_ZIP_CODE)
        .validate();
  }
}
