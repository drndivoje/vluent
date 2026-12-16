package rocks.drnd.vluent_example;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** Sends real HTTP requests to the example application. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(FixedClockConfig.class)
class VluentExampleApplicationTests {

  private static final String VALID_LOAN =
      """
      {
        "amount": 20000, "purpose": "New kitchen", "employment": "EMPLOYED", "income": 35000,
        "desiredStart": "2030-07-01", "desiredEnd": "2032-07-01",
        "contactEmails": ["ada@example.com"], "tags": ["home"],
        "coApplicants": [{
          "name": "Grace",
          "address": {"street": "Main 1", "city": "Berlin", "zip_code": "10115", "country": "DE"}
        }]
      }
      """;

  @Value("${local.server.port}")
  int port;

  private final HttpClient client = HttpClient.newHttpClient();

  // --- users ---

  @Test
  void reportsVluentAndBeanValidationErrorsTogether() throws Exception {
    HttpResponse<String> response = post("/users", user(" ", "2020-01-01", newEmail()));

    assertThat(response.statusCode()).isEqualTo(400);
    assertThat(response.headers().firstValue("Content-Type"))
        .hasValueSatisfying(type -> assertThat(type).startsWith("application/problem+json"));
    assertThat(errors(response))
        .containsExactlyInAnyOrder(
            "birthDate | age.min | must be at least 18 years old",
            "firstName | NotBlank | must not be blank");
  }

  @Test
  void translatesMessages() throws Exception {
    HttpResponse<String> response =
        send("POST", "/users", user(" ", "2020-01-01", newEmail()), "de");

    assertThat(errors(response))
        .containsExactlyInAnyOrder(
            "birthDate | age.min | Mindestalter: 18 Jahre",
            "firstName | NotBlank | darf nicht leer sein");
  }

  @Test
  void createsAndListsAUser() throws Exception {
    String email = newEmail();

    assertThat(post("/users", user("Ada", "1990-01-01", email)).statusCode()).isEqualTo(201);
    assertThat(send("GET", "/users", null, "en").body()).contains(email);
  }

  @Test
  void rejectsATakenEmail() throws Exception {
    String email = newEmail();
    post("/users", user("Ada", "1990-01-01", email));

    HttpResponse<String> duplicate =
        post("/users", user("Ada", "1990-01-01", email.toUpperCase(java.util.Locale.ROOT)));

    assertThat(duplicate.statusCode()).isEqualTo(400);
    assertThat(errors(duplicate)).containsExactly("email | email.taken | is already registered");
  }

  // --- addresses ---

  @Test
  void storesAnAddress() throws Exception {
    String id = createUser();

    assertThat(post("/users/" + id + "/address", address("10115")).statusCode()).isEqualTo(201);

    List<String> zipCodes =
        JsonPath.read(
            send("GET", "/users", null, "en").body(),
            "$[?(@.id == '" + id + "')].address.zip_code");
    assertThat(zipCodes).containsExactly("10115");
  }

  @Test
  void runsValidateBeanWithThroughBeanValidation() throws Exception {
    HttpResponse<String> response = post("/users/" + createUser() + "/address", address("123"));

    assertThat(response.statusCode()).isEqualTo(400);
    // exactly one error: the rules do not run twice
    assertThat(errors(response))
        .containsExactly("zipCode | ValidateBeanWith | German zip code must have 5 digits");
  }

  @Test
  void reportsAMissingZipCode() throws Exception {
    HttpResponse<String> response =
        post("/users/" + createUser() + "/address", address("10115").replace("\"10115\"", "null"));

    assertThat(errors(response))
        .containsExactly("zipCode | ValidateBeanWith | zip code is required");
  }

  @Test
  void answersAnUnknownUserWithNotFound() throws Exception {
    assertThat(post("/users/nobody/address", address("10115")).statusCode()).isEqualTo(404);
    assertThat(post("/users/nobody/loan-applications", VALID_LOAN).statusCode()).isEqualTo(404);
  }

  // --- loan applications ---

  @Test
  void storesALoanApplication() throws Exception {
    String id = createLoan();

    HttpResponse<String> stored = send("GET", "/loan-applications/" + id, null, "en");

    assertThat(stored.statusCode()).isEqualTo(200);
    assertThat(JsonPath.<String>read(stored.body(), "$.status")).isEqualTo("SUBMITTED");
    assertThat(JsonPath.<List<String>>read(stored.body(), "$.contactEmails"))
        .containsExactly("ada@example.com");
    assertThat(JsonPath.<String>read(stored.body(), "$.coApplicants[0].address.zip_code"))
        .isEqualTo("10115");
  }

  @Test
  void reportsNestedPathsOfALoanApplication() throws Exception {
    String loan =
        VALID_LOAN
            .replace("\"10115\"", "\"123\"")
            .replace("[\"ada@example.com\"]", "[\"ada@example.com\", \"nope\"]")
            .replace("\"home\"", "\" \"")
            .replace("2032-07-01", "2030-07-01");

    HttpResponse<String> response = post("/users/" + createUser() + "/loan-applications", loan);

    assertThat(response.statusCode()).isEqualTo(400);
    assertThat(errors(response))
        .containsExactly(
            "desiredEnd | date.order | must be after the start date",
            "contactEmails[1] | Email | must be a well-formed email address",
            "tags | NotBlank | must not be blank",
            "coApplicants[0].address.zipCode | zip.de | German zip code must have 5 digits");
  }

  @Test
  void runsBothLoanValidatorsInOrder() throws Exception {
    String loan = VALID_LOAN.replace("20000", "500").replace("New kitchen", " ");

    assertThat(errors(post("/users/" + createUser() + "/loan-applications", loan)))
        .containsExactly(
            "purpose | NotBlank | must not be blank",
            "amount | loan.limit | must be between 1,000 and 100,000");
  }

  // --- approval: validated when the entity is saved ---

  @Test
  void approvesUpToTheRequestedAmount() throws Exception {
    HttpResponse<String> response =
        post("/loan-applications/" + createLoan() + "/approval", "{\"approvedAmount\": 20000}");

    assertThat(response.statusCode()).isEqualTo(200);
    assertThat(JsonPath.<String>read(response.body(), "$.status")).isEqualTo("APPROVED");
  }

  @Test
  void rejectsAnInvalidApprovalWhenSaving() throws Exception {
    String id = createLoan();

    HttpResponse<String> tooMuch =
        post("/loan-applications/" + id + "/approval", "{\"approvedAmount\": 20001}");
    HttpResponse<String> missing = post("/loan-applications/" + id + "/approval", "{}");

    assertThat(tooMuch.statusCode()).isEqualTo(422);
    assertThat(errors(tooMuch))
        .containsExactly(
            "approvedAmount | ValidateBeanWith | must not exceed the requested amount");
    assertThat(missing.statusCode()).isEqualTo(422);
    assertThat(errors(missing))
        .containsExactly("approvedAmount | ValidateBeanWith | must not be null");
    assertThat(send("GET", "/loan-applications/" + id, null, "en").body())
        .contains("\"status\":\"SUBMITTED\"");
  }

  // --- helpers ---

  private static String newEmail() {
    return UUID.randomUUID() + "@example.com";
  }

  private static String user(String firstName, String birthDate, String email) {
    return """
    {"firstName": "%s", "lastName": "Lovelace", "birthDate": "%s", "email": "%s"}
    """
        .formatted(firstName, birthDate, email);
  }

  private static String address(String zipCode) {
    return """
    {"street": "Main 1", "city": "Berlin", "zip_code": "%s", "country": "DE"}
    """
        .formatted(zipCode);
  }

  private String createUser() throws Exception {
    return JsonPath.read(post("/users", user("Ada", "1990-01-01", newEmail())).body(), "$.id");
  }

  private String createLoan() throws Exception {
    HttpResponse<String> response =
        post("/users/" + createUser() + "/loan-applications", VALID_LOAN);
    assertThat(response.statusCode()).isEqualTo(201);
    return JsonPath.read(response.body(), "$.id");
  }

  /** The errors of a problem detail as {@code field | code | message}. */
  private static List<String> errors(HttpResponse<String> response) {
    List<Map<String, String>> errors = JsonPath.read(response.body(), "$.errors");
    return errors.stream()
        .map(e -> e.get("field") + " | " + e.get("code") + " | " + e.get("message"))
        .toList();
  }

  private HttpResponse<String> post(String path, String json) throws Exception {
    return send("POST", path, json, "en");
  }

  private HttpResponse<String> send(String method, String path, String json, String language)
      throws Exception {
    HttpRequest request =
        HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
            .header("Content-Type", "application/json")
            .header("Accept-Language", language)
            .method(
                method,
                json == null
                    ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofString(json))
            .build();
    return client.send(request, HttpResponse.BodyHandlers.ofString());
  }
}
