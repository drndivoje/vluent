package rocks.drnd.vluent_example.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rocks.drnd.vluent_example.dto.CoApplicant;
import rocks.drnd.vluent_example.dto.LoanApplicationRequest;
import rocks.drnd.vluent_example.dto.LoanApplicationResponse;
import rocks.drnd.vluent_example.persistence.LoanApplicationEntity;
import rocks.drnd.vluent_example.persistence.LoanApplicationRepository;
import rocks.drnd.vluent_example.persistence.UserRepository;

@Service
@Transactional
public class LoanApplicationService {

  private final LoanApplicationRepository loans;
  private final UserRepository users;

  public LoanApplicationService(LoanApplicationRepository loans, UserRepository users) {
    this.loans = loans;
    this.users = users;
  }

  /** Stores an application. Returns empty if the user does not exist. */
  public Optional<LoanApplicationResponse> submit(String userId, LoanApplicationRequest request) {
    return users
        .findById(userId)
        .map(user -> toResponse(loans.save(new LoanApplicationEntity(user, request))));
  }

  @Transactional(readOnly = true)
  public Optional<LoanApplicationResponse> findById(String id) {
    return loans.findById(id).map(LoanApplicationService::toResponse);
  }

  /**
   * Approves an amount. Returns empty if the application does not exist.
   *
   * <p>There is no check here: {@code LoanApplicationInvariants} rejects a wrong amount when the
   * change is written. {@code saveAndFlush} writes it now and not at commit, so the {@code
   * ConstraintViolationException} is thrown here and not wrapped in a transaction exception.
   */
  public Optional<LoanApplicationResponse> approve(String id, BigDecimal approvedAmount) {
    return loans
        .findById(id)
        .map(
            loan -> {
              loan.approve(approvedAmount);
              return toResponse(loans.saveAndFlush(loan));
            });
  }

  private static LoanApplicationResponse toResponse(LoanApplicationEntity loan) {
    return new LoanApplicationResponse(
        loan.getId(),
        loan.getUser().getId(),
        loan.getStatus().name(),
        loan.getAmount(),
        loan.getApprovedAmount(),
        loan.getPurpose(),
        loan.getEmployment(),
        loan.getIncome(),
        loan.getTaxId(),
        loan.getDesiredStart(),
        loan.getDesiredEnd(),
        // copied here, because the collections are loaded lazily
        List.copyOf(loan.getContactEmails()),
        Set.copyOf(loan.getTags()),
        loan.getCoApplicants().stream()
            .map(c -> new CoApplicant(c.name(), c.address().toAddress()))
            .toList());
  }
}
