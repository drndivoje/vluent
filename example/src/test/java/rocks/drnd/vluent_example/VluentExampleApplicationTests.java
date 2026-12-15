package rocks.drnd.vluent_example;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;

/** Sends real HTTP requests to the example application. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class VluentExampleApplicationTests {

  @Value("${local.server.port}")
  int port;

  private final HttpClient client = HttpClient.newHttpClient();

  private HttpResponse<String> post(String path, String json) throws Exception {
    HttpRequest request =
        HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json))
            .build();
    return client.send(request, HttpResponse.BodyHandlers.ofString());
  }

  @Test
  void reportsVluentAndBeanValidationErrorsAsProblemDetails() throws Exception {
    String tooYoung = java.time.LocalDate.now().minusYears(10).toString();

    HttpResponse<String> response =
        post("/users", "{\"firstName\":\" \",\"lastName\":\"Doe\",\"birthDate\":\"" + tooYoung + "\"}");

    assertThat(response.statusCode()).isEqualTo(400);
    assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(
        type -> assertThat(type).startsWith("application/problem+json"));
    assertThat(response.body())
        .contains("\"field\":\"birthDate\",\"code\":\"age.min\"")
        .contains("\"field\":\"firstName\",\"code\":\"NotBlank\"");
  }

  @Test
  void usesSpringBeansInValidatorBean() throws Exception {
    String user = "{\"firstName\":\"Ada\",\"lastName\":\"Lovelace\",\"birthDate\":\"1815-12-10\"}";

    assertThat(post("/users", user).statusCode()).isEqualTo(201);

    HttpResponse<String> duplicate = post("/users", user);
    assertThat(duplicate.statusCode()).isEqualTo(400);
    assertThat(duplicate.body()).contains("\"field\":\"lastName\",\"code\":\"user.exists\"");
  }

  @Test
  void runsValidateBeanWithThroughBeanValidation() throws Exception {
    HttpResponse<String> response =
        post(
            "/users/nobody/address",
            "{\"street\":\"Main 1\",\"city\":\"Berlin\",\"zip_code\":\"123\",\"country\":\"DE\"}");

    assertThat(response.statusCode()).isEqualTo(400);
    assertThat(response.body())
        .contains("\"code\":\"ValidateBeanWith\"")
        .contains("German zip code must have 5 digits");
  }
}
