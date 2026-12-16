package rocks.drnd.vluent_example.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * A loan application as sent by the client. It has no annotations: all rules are in {@code
 * LoanApplicationValidator} and {@code LoanLimitsValidator}.
 *
 * @param employment a string and not an enum, so that an unknown value is reported as a field error
 *     and not as unreadable JSON
 * @param income the yearly income
 */
public record LoanApplicationRequest(
    BigDecimal amount,
    String purpose,
    String employment,
    BigDecimal income,
    String taxId,
    LocalDate desiredStart,
    LocalDate desiredEnd,
    List<String> contactEmails,
    Set<String> tags,
    List<CoApplicant> coApplicants) {

  public LoanApplicationRequest {
    tags = tags == null ? Set.of() : tags;
    coApplicants = coApplicants == null ? List.of() : coApplicants;
  }
}
