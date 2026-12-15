package rocks.drnd.vluent_example.validation;

import static io.github.drndivoje.vluent.api.Rules.matches;
import static io.github.drndivoje.vluent.api.Rules.notBlank;

import io.github.drndivoje.vluent.api.DelegatingValidator;
import io.github.drndivoje.vluent.api.Validator;
import io.github.drndivoje.vluent.api.Vluent;
import rocks.drnd.vluent_example.dto.Address;

public class AddressValidator extends DelegatingValidator<Address> {

  static final Validator<String> ZIP_CODE_PRESENT =
      notBlank().withMessage("zip code is required");

  static final Validator<String> GERMAN_ZIP_CODE =
      matches("\\d{5}").withCode("zip.de").withMessage("German zip code must have 5 digits");

  static final Validator<Address> RULES =
      Vluent.validator(Address.class)
          .field("zipCode", Address::zipCode, ZIP_CODE_PRESENT)
          .when(
              address -> "DE".equals(address.country()),
              rules -> rules.field("zipCode", Address::zipCode, GERMAN_ZIP_CODE))
          .build();

  public AddressValidator() {
    super(RULES);
  }
}
