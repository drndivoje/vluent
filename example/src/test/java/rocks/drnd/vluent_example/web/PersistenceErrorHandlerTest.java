package rocks.drnd.vluent_example.web;

import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.drndivoje.vluent.api.ValidateBeanWith;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import rocks.drnd.vluent_example.dto.Address;

/** The two cases that are hard to cause through the API. */
class PersistenceErrorHandlerTest {

  private final MockMvc mvc =
      MockMvcBuilders.standaloneSetup(new FailingController())
          .setControllerAdvice(new PersistenceErrorHandler())
          .build();

  @Test
  void findsTheViolationsInsideATransactionException() throws Exception {
    mvc.perform(get("/commit"))
        .andExpect(status().is(422))
        .andExpect(jsonPath("$.errors[0].field", is("zipCode")))
        .andExpect(jsonPath("$.errors[0].code", is(ValidateBeanWith.class.getSimpleName())));
  }

  @Test
  void answersABrokenDatabaseConstraintWithConflict() throws Exception {
    mvc.perform(get("/conflict")).andExpect(status().isConflict());
  }

  @RestController
  static class FailingController {

    @GetMapping("/commit")
    void commit() {
      try (var factory = Validation.buildDefaultValidatorFactory()) {
        var violations =
            factory.getValidator().validate(new Address("Main 1", "Berlin", "123", "DE"));
        throw new TransactionSystemException(
            "Could not commit",
            new RuntimeException("rollback", new ConstraintViolationException(violations)));
      }
    }

    @GetMapping("/conflict")
    void conflict() {
      throw new DataIntegrityViolationException("unique index violated");
    }
  }
}
