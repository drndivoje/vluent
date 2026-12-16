package rocks.drnd.vluent_example.persistence;

import io.github.drndivoje.vluent.api.ValidateBeanWith;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import rocks.drnd.vluent_example.dto.LoanApplicationRequest;
import rocks.drnd.vluent_example.validation.LoanApplicationInvariants;

/**
 * A stored loan application. Hibernate runs {@link LoanApplicationInvariants} before every insert
 * and update, no matter which code changed the entity.
 */
@Entity
@Table(name = "loan_applications")
@ValidateBeanWith(LoanApplicationInvariants.class)
public class LoanApplicationEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private String id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  private UserEntity user;

  @Enumerated(EnumType.STRING)
  private LoanStatus status = LoanStatus.SUBMITTED;

  private BigDecimal amount;
  private BigDecimal approvedAmount;
  private String purpose;
  private String employment;
  private BigDecimal income;
  private String taxId;
  private LocalDate desiredStart;
  private LocalDate desiredEnd;

  @ElementCollection @OrderColumn private List<String> contactEmails = new ArrayList<>();

  @ElementCollection private Set<String> tags = new HashSet<>();

  @ElementCollection @OrderColumn
  private List<CoApplicantEmbeddable> coApplicants = new ArrayList<>();

  protected LoanApplicationEntity() {}

  public LoanApplicationEntity(UserEntity user, LoanApplicationRequest request) {
    this.user = user;
    this.amount = request.amount();
    this.purpose = request.purpose();
    this.employment = request.employment();
    this.income = request.income();
    this.taxId = request.taxId();
    this.desiredStart = request.desiredStart();
    this.desiredEnd = request.desiredEnd();
    this.contactEmails.addAll(request.contactEmails());
    this.tags.addAll(request.tags());
    request
        .coApplicants()
        .forEach(
            c ->
                coApplicants.add(
                    new CoApplicantEmbeddable(c.name(), AddressEmbeddable.from(c.address()))));
  }

  /** Approves an amount. Whether it is allowed is checked when the entity is saved. */
  public void approve(BigDecimal approvedAmount) {
    this.status = LoanStatus.APPROVED;
    this.approvedAmount = approvedAmount;
  }

  public String getId() {
    return id;
  }

  public UserEntity getUser() {
    return user;
  }

  public LoanStatus getStatus() {
    return status;
  }

  public BigDecimal getAmount() {
    return amount;
  }

  public BigDecimal getApprovedAmount() {
    return approvedAmount;
  }

  public String getPurpose() {
    return purpose;
  }

  public String getEmployment() {
    return employment;
  }

  public BigDecimal getIncome() {
    return income;
  }

  public String getTaxId() {
    return taxId;
  }

  public LocalDate getDesiredStart() {
    return desiredStart;
  }

  public LocalDate getDesiredEnd() {
    return desiredEnd;
  }

  public List<String> getContactEmails() {
    return contactEmails;
  }

  public Set<String> getTags() {
    return tags;
  }

  public List<CoApplicantEmbeddable> getCoApplicants() {
    return coApplicants;
  }
}
