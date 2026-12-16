package rocks.drnd.vluent_example.validation;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import rocks.drnd.vluent_example.FixedClockConfig;
import rocks.drnd.vluent_example.dto.Address;
import rocks.drnd.vluent_example.dto.CoApplicant;
import rocks.drnd.vluent_example.dto.LoanApplicationRequest;

/** Tests all rules of a loan application without Spring. */
class LoanApplicationValidatorTest {

  private static final LocalDate TODAY = LocalDate.now(FixedClockConfig.CLOCK);
  private static final CoApplicant CO_APPLICANT =
      new CoApplicant("Grace", new Address("Main 1", "Berlin", "10115", "DE"));

  private final LoanApplicationValidator validator =
      new LoanApplicationValidator(FixedClockConfig.CLOCK);

  // a valid application; each test changes what it is about
  private BigDecimal amount = new BigDecimal("20000");
  private String purpose = "New kitchen";
  private String employment = "EMPLOYED";
  private BigDecimal income = new BigDecimal("35000");
  private String taxId = null;
  private LocalDate start = TODAY;
  private LocalDate end = TODAY.plusYears(2);
  private List<String> contactEmails = List.of("ada@example.com");
  private Set<String> tags = Set.of("home");
  private List<CoApplicant> coApplicants = List.of();

  /** The errors as {@code path code}. */
  private List<String> errors() {
    LoanApplicationRequest request =
        new LoanApplicationRequest(
            amount,
            purpose,
            employment,
            income,
            taxId,
            start,
            end,
            contactEmails,
            tags,
            coApplicants);
    return validator.validate(request).getErrors().stream()
        .map(error -> error.path() + " " + error.code())
        .toList();
  }

  @Test
  void acceptsAValidApplication() {
    assertThat(errors()).isEmpty();
  }

  @Test
  void reportsAllMissingValuesAtOnce() {
    amount = null;
    purpose = null;
    employment = null;
    income = null;
    start = null;
    end = null;
    contactEmails = null;
    tags = null;
    coApplicants = null;

    assertThat(errors())
        .containsExactly(
            "amount NotNull",
            "purpose NotBlank",
            "employment NotNull",
            "income NotNull",
            "desiredStart NotNull",
            "desiredEnd NotNull",
            "contactEmails NotEmpty");
  }

  @Test
  void checksSingleValues() {
    purpose = "x".repeat(201);
    employment = "PIRATE";
    income = BigDecimal.ZERO;
    start = TODAY.minusDays(1);

    assertThat(errors())
        .containsExactly(
            "purpose Size", "employment OneOf", "income Positive", "desiredStart FutureOrPresent");
  }

  @Test
  void endMustBeAfterStart() {
    end = start;

    assertThat(errors()).containsExactly("desiredEnd date.order");
  }

  @Test
  void reportsTheIndexOfAListElementButNotOfASetElement() {
    contactEmails = List.of("ada@example.com", "nope");
    tags = Set.of("a tag with more than 20 characters");

    assertThat(errors()).containsExactly("contactEmails[1] Email", "tags Size");
  }

  @Test
  void reportsTheFullPathOfANestedValue() {
    coApplicants =
        Arrays.asList(
            new CoApplicant("Grace", new Address("Main 1", " ", "123", "DE")),
            new CoApplicant("", null),
            null);

    assertThat(errors())
        .containsExactly(
            "coApplicants[0].address.city NotBlank",
            "coApplicants[0].address.zipCode zip.de",
            "coApplicants[1].name NotBlank",
            "coApplicants[1].address NotNull",
            "coApplicants[2] NotNull");
  }

  @Test
  void selfEmployedNeedHigherIncomeOnlyWhenApplyingAlone() {
    employment = "SELF_EMPLOYED";
    taxId = "12345678901";
    assertThat(errors()).containsExactly("income income.selfEmployed");

    coApplicants = List.of(CO_APPLICANT);
    assertThat(errors()).isEmpty();
  }

  @Test
  void selfEmployedNeedATaxId() {
    employment = "SELF_EMPLOYED";
    income = new BigDecimal("90000");
    assertThat(errors()).containsExactly("taxId NotBlank");

    taxId = "123";
    assertThat(errors()).containsExactly("taxId taxId.format");
  }

  @Test
  void largeLoansOfSelfEmployedNeedADetailedPurpose() {
    amount = new BigDecimal("50001");
    purpose = "Machines";
    assertThat(errors()).isEmpty();

    employment = "SELF_EMPLOYED";
    income = new BigDecimal("90000");
    taxId = "12345678901";
    assertThat(errors()).containsExactly("purpose purpose.detailed");
  }
}
