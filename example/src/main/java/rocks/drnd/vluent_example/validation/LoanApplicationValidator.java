package rocks.drnd.vluent_example.validation;

import static io.github.drndivoje.vluent.api.Rules.futureOrPresent;
import static io.github.drndivoje.vluent.api.Rules.max;
import static io.github.drndivoje.vluent.api.Rules.maxLength;
import static io.github.drndivoje.vluent.api.Rules.min;
import static io.github.drndivoje.vluent.api.Rules.minLength;
import static io.github.drndivoje.vluent.api.Rules.notBlank;
import static io.github.drndivoje.vluent.api.Rules.notEmpty;
import static io.github.drndivoje.vluent.api.Rules.notNull;
import static io.github.drndivoje.vluent.api.Rules.oneOf;
import static io.github.drndivoje.vluent.api.Rules.positive;
import static io.github.drndivoje.vluent.api.ValidationResult.invalid;
import static io.github.drndivoje.vluent.api.ValidationResult.valid;

import io.github.drndivoje.vluent.api.DelegatingValidator;
import io.github.drndivoje.vluent.api.Validator;
import io.github.drndivoje.vluent.api.Vluent;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.function.Predicate;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import rocks.drnd.vluent_example.dto.Address;
import rocks.drnd.vluent_example.dto.CoApplicant;
import rocks.drnd.vluent_example.dto.LoanApplicationRequest;

/** The business rules of a loan application. {@link LoanLimitsValidator} runs after it. */
@Component
@Order(1)
public class LoanApplicationValidator extends DelegatingValidator<LoanApplicationRequest> {

  // --- conditions ---

  static final Predicate<LoanApplicationRequest> IS_SELF_EMPLOYED =
      request -> "SELF_EMPLOYED".equals(request.employment());

  static final Predicate<LoanApplicationRequest> HAS_CO_APPLICANTS =
      request -> !request.coApplicants().isEmpty();

  static final Predicate<LoanApplicationRequest> IS_LARGE_LOAN =
      request ->
          request.amount() != null && request.amount().compareTo(new BigDecimal("50000")) > 0;

  // --- rules for one value ---

  static final Validator<BigDecimal> INCOME =
      notNull().andThen(positive()).andThen(max(new BigDecimal("1000000000")));

  static final Validator<BigDecimal> SELF_EMPLOYED_INCOME =
      min(new BigDecimal("40000"))
          .withCode("income.selfEmployed")
          .withMessage("must be at least 40,000 if you are self-employed and apply alone");

  // --- nested objects ---

  /**
   * The zip code rules of {@link AddressValidator}, plus what annotations check on {@link Address}.
   */
  static final Validator<Address> COMPLETE_ADDRESS =
      Vluent.validator(Address.class)
          .field("street", Address::street, notBlank().and(maxLength(200)))
          .field("city", Address::city, notBlank().and(maxLength(200)))
          .field("country", Address::country, notBlank().and(maxLength(200)))
          .rule(AddressValidator.RULES)
          .build();

  static final Validator<CoApplicant> CO_APPLICANT =
      Vluent.validator(CoApplicant.class)
          .field("name", CoApplicant::name, notBlank().and(maxLength(100)))
          .field("address", CoApplicant::address, notNull().andThen(COMPLETE_ADDRESS))
          .build();

  // --- cross-field rules ---

  static final Validator<LoanApplicationRequest> END_AFTER_START =
      request ->
          request.desiredStart() == null
                  || request.desiredEnd() == null
                  || request.desiredEnd().isAfter(request.desiredStart())
              ? valid()
              : invalid("date.order", "must be after the start date").at("desiredEnd");

  public LoanApplicationValidator(Clock clock) {
    super(
        Vluent.validator(LoanApplicationRequest.class)
            .field("amount", LoanApplicationRequest::amount, notNull())
            .field("purpose", LoanApplicationRequest::purpose, CommonRules.PURPOSE)
            .field(
                "employment",
                LoanApplicationRequest::employment,
                notNull().andThen(oneOf("EMPLOYED", "SELF_EMPLOYED", "RETIRED")))
            .field("income", LoanApplicationRequest::income, INCOME)
            .field(
                "desiredStart",
                LoanApplicationRequest::desiredStart,
                notNull().andThen(futureOrPresent(clock)))
            .field("desiredEnd", LoanApplicationRequest::desiredEnd, notNull())
            .rule(END_AFTER_START)
            .field("contactEmails", LoanApplicationRequest::contactEmails, notEmpty())
            .each("contactEmails", LoanApplicationRequest::contactEmails, CommonRules.EMAIL)
            .each("tags", LoanApplicationRequest::tags, notBlank().and(maxLength(20)))
            .each(
                "coApplicants",
                LoanApplicationRequest::coApplicants,
                notNull().andThen(CO_APPLICANT))
            .when(
                IS_SELF_EMPLOYED.and(HAS_CO_APPLICANTS.negate()),
                rules ->
                    rules.field("income", LoanApplicationRequest::income, SELF_EMPLOYED_INCOME))
            .when(
                IS_SELF_EMPLOYED,
                rules ->
                    rules
                        .field(
                            "taxId",
                            LoanApplicationRequest::taxId,
                            notBlank().andThen(CommonRules.TAX_ID))
                        .when(
                            IS_LARGE_LOAN,
                            large ->
                                large.field(
                                    "purpose",
                                    LoanApplicationRequest::purpose,
                                    minLength(20)
                                        .withCode("purpose.detailed")
                                        .withMessage("must be described in more detail"))))
            .build());
  }
}
