package rocks.drnd.vluent_example.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.validation.ConstraintViolationException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.support.TransactionTemplate;
import rocks.drnd.vluent_example.FixedClockConfig;
import rocks.drnd.vluent_example.dto.LoanApplicationRequest;

/** Uses the repositories directly: the rules hold even if no controller is involved. */
@SpringBootTest
@Import(FixedClockConfig.class)
class LoanApplicationStorageTest {

  @Autowired LoanApplicationRepository loans;
  @Autowired UserRepository users;
  @Autowired TransactionTemplate transaction;

  private UserEntity user;

  @BeforeEach
  void createUser() {
    user = users.save(newUser(UUID.randomUUID() + "@example.com"));
  }

  @Test
  void storesAValidApplication() {
    String id = loans.save(loan("1000", "Car")).getId();

    assertThat(loans.findById(id)).get().extracting("purpose").isEqualTo("Car");
  }

  @Test
  void rejectsAnInvalidInsert() {
    long before = loans.count();

    assertThatThrownBy(() -> loans.saveAndFlush(loan("-1", " ")))
        .isInstanceOfSatisfying(
            ConstraintViolationException.class,
            e ->
                assertThat(e.getConstraintViolations())
                    .extracting(v -> v.getPropertyPath() + ": " + v.getMessage())
                    .containsExactlyInAnyOrder(
                        "amount: must be greater than 0", "purpose: must not be blank"));
    assertThat(loans.count()).isEqualTo(before);
  }

  @Test
  void rejectsAnInvalidUpdateAtCommitAndKeepsTheStoredRow() {
    String id = loans.save(loan("1000", "Car")).getId();

    // a managed entity is written at commit, without any call to save
    assertThatThrownBy(
            () ->
                transaction.executeWithoutResult(
                    status -> loans.findById(id).orElseThrow().approve(new BigDecimal("1000.01"))))
        .isInstanceOf(TransactionSystemException.class)
        .hasRootCauseInstanceOf(ConstraintViolationException.class);

    LoanApplicationEntity stored = loans.findById(id).orElseThrow();
    assertThat(stored.getStatus()).isEqualTo(LoanStatus.SUBMITTED);
    assertThat(stored.getApprovedAmount()).isNull();
  }

  @Test
  void databaseRejectsADuplicateEmail() {
    assertThatThrownBy(() -> users.saveAndFlush(newUser(user.getEmail())))
        .isInstanceOf(DataIntegrityViolationException.class);
  }

  private static UserEntity newUser(String email) {
    return new UserEntity("Ada", "Lovelace", LocalDate.of(1990, 1, 1), email);
  }

  private LoanApplicationEntity loan(String amount, String purpose) {
    return new LoanApplicationEntity(
        user,
        new LoanApplicationRequest(
            new BigDecimal(amount),
            purpose,
            "EMPLOYED",
            new BigDecimal("35000"),
            null,
            LocalDate.of(2030, 7, 1),
            LocalDate.of(2032, 7, 1),
            List.of("ada@example.com"),
            Set.of(),
            List.of()));
  }
}
