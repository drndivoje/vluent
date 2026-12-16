package rocks.drnd.vluent_example.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** A stored loan application. The approved amount is {@code null} until it is approved. */
public record LoanApplicationResponse(
    String id,
    String userId,
    String status,
    BigDecimal amount,
    BigDecimal approvedAmount,
    String purpose,
    String employment,
    BigDecimal income,
    String taxId,
    LocalDate desiredStart,
    LocalDate desiredEnd,
    List<String> contactEmails,
    Set<String> tags,
    List<CoApplicant> coApplicants) {}
