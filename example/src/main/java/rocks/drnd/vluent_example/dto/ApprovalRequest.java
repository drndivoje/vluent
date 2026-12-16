package rocks.drnd.vluent_example.dto;

import java.math.BigDecimal;

/**
 * Approves an amount. It has no rules on purpose: the allowed amount depends on the stored
 * application, so it is checked when that is saved, by {@code LoanApplicationInvariants}.
 */
public record ApprovalRequest(BigDecimal approvedAmount) {}
