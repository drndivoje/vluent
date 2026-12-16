package rocks.drnd.vluent_example.validation;

import static io.github.drndivoje.vluent.api.Rules.between;

import io.github.drndivoje.vluent.api.DelegatingValidator;
import io.github.drndivoje.vluent.api.Vluent;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import rocks.drnd.vluent_example.config.LoanLimits;
import rocks.drnd.vluent_example.dto.LoanApplicationRequest;

/**
 * A second validator bean for the same type, with limits from the configuration. All validators of
 * a type run, in {@code @Order} order.
 */
@Component
@Order(2)
public class LoanLimitsValidator extends DelegatingValidator<LoanApplicationRequest> {

  public LoanLimitsValidator(LoanLimits limits) {
    super(
        Vluent.validator(LoanApplicationRequest.class)
            .field(
                "amount",
                LoanApplicationRequest::amount,
                between(limits.minAmount(), limits.maxAmount()).withCode("loan.limit"))
            .build());
  }
}
