package rocks.drnd.vluent_example.validation;

import static io.github.drndivoje.vluent.api.Rules.notNull;
import static io.github.drndivoje.vluent.api.Rules.positive;
import static io.github.drndivoje.vluent.api.ValidationResult.invalid;
import static io.github.drndivoje.vluent.api.ValidationResult.valid;

import io.github.drndivoje.vluent.api.DelegatingValidator;
import io.github.drndivoje.vluent.api.Validator;
import io.github.drndivoje.vluent.api.Vluent;
import rocks.drnd.vluent_example.persistence.LoanApplicationEntity;
import rocks.drnd.vluent_example.persistence.LoanStatus;

/**
 * What must always be true for a stored loan application. Run by Hibernate on insert and update.
 *
 * <p>Two things differ from the request validators:
 *
 * <ul>
 *   <li>It needs a no-argument constructor. Hibernate creates it, not Spring, so it cannot take
 *       beans.
 *   <li>It only looks at the entity. It runs while Hibernate flushes, which is no time for queries.
 * </ul>
 */
public class LoanApplicationInvariants extends DelegatingValidator<LoanApplicationEntity> {

  static final Validator<LoanApplicationEntity> APPROVED_WITHIN_REQUESTED =
      loan ->
          loan.getApprovedAmount() == null
                  || loan.getAmount() == null
                  || loan.getApprovedAmount().compareTo(loan.getAmount()) <= 0
              ? valid()
              : invalid("approval.exceeds", "must not exceed the requested amount")
                  .at("approvedAmount");

  static final Validator<LoanApplicationEntity> RULES =
      Vluent.validator(LoanApplicationEntity.class)
          .field("amount", LoanApplicationEntity::getAmount, notNull().andThen(positive()))
          // the same rule as in the request validator
          .field("purpose", LoanApplicationEntity::getPurpose, CommonRules.PURPOSE)
          .when(
              loan -> loan.getStatus() == LoanStatus.APPROVED,
              rules ->
                  rules.field(
                      "approvedAmount",
                      LoanApplicationEntity::getApprovedAmount,
                      notNull().andThen(positive())))
          .rule(APPROVED_WITHIN_REQUESTED)
          .build();

  public LoanApplicationInvariants() {
    super(RULES);
  }
}
