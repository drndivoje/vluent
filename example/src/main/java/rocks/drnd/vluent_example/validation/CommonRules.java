package rocks.drnd.vluent_example.validation;

import static io.github.drndivoje.vluent.api.Rules.check;
import static io.github.drndivoje.vluent.api.Rules.email;
import static io.github.drndivoje.vluent.api.Rules.maxLength;
import static io.github.drndivoje.vluent.api.Rules.notBlank;

import io.github.drndivoje.vluent.api.Validator;

/** Rules for single values, shared by several validators. */
final class CommonRules {

  /** {@code andThen}: the format is only checked if there is a value. */
  static final Validator<String> EMAIL = notBlank().andThen(email()).andThen(maxLength(254));

  /** {@code and}: both rules run. */
  static final Validator<String> PURPOSE = notBlank().and(maxLength(200));

  static final Validator<String> TAX_ID =
      check(id -> id.matches("\\d{11}"), "taxId.format", "must have 11 digits", 11);

  private CommonRules() {}
}
