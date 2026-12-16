package rocks.drnd.vluent_example.validation;

import static io.github.drndivoje.vluent.api.Rules.matches;
import static io.github.drndivoje.vluent.api.Rules.maxLength;
import static io.github.drndivoje.vluent.api.Rules.notBlank;

import io.github.drndivoje.vluent.api.DelegatingValidator;
import io.github.drndivoje.vluent.api.Validator;
import io.github.drndivoje.vluent.api.Vluent;
import rocks.drnd.vluent_example.dto.Address;

/**
 * The zip code rules, applied through {@code @ValidateBeanWith} on {@link Address}. Not a Spring
 * bean: the starter would then apply it a second time.
 */
public class AddressValidator extends DelegatingValidator<Address> {

  static final Validator<String> ZIP_CODE =
      notBlank().withMessage("zip code is required").and(maxLength(20));

  static final Validator<String> GERMAN_ZIP_CODE =
      matches("\\d{5}").withCode("zip.de").withMessage("German zip code must have 5 digits");

  static final Validator<Address> RULES =
      Vluent.validator(Address.class)
          .field("zipCode", Address::zipCode, ZIP_CODE)
          .when(
              address -> "DE".equals(address.country()),
              rules -> rules.field("zipCode", Address::zipCode, GERMAN_ZIP_CODE))
          .build();

  public AddressValidator() {
    super(RULES);
  }
}
