package rocks.drnd.vluent_example.web;

import io.github.drndivoje.vluent.spring.boot.VluentProblemDetailsHandler.FieldProblem;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Returns errors found while saving in the same format that the starter uses for invalid requests.
 */
@RestControllerAdvice
public class PersistenceErrorHandler {

  /**
   * An entity broke one of its rules. Spring also calls this method if the exception is the cause
   * of another one. That is the case when the entity is written at commit: the exception is then
   * wrapped in a {@code TransactionSystemException}.
   */
  @ExceptionHandler
  ProblemDetail handleInvalidEntity(ConstraintViolationException exception) {
    List<FieldProblem> errors =
        exception.getConstraintViolations().stream().map(this::toProblem).toList();
    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(
            HttpStatus.UNPROCESSABLE_CONTENT, "The change is not allowed");
    problem.setProperty("errors", errors);
    return problem;
  }

  /** A database constraint was broken, e.g. two requests registered the same email at once. */
  @ExceptionHandler
  ProblemDetail handleConflict(DataIntegrityViolationException exception) {
    return ProblemDetail.forStatusAndDetail(
        HttpStatus.CONFLICT, "The request conflicts with data that is already stored");
  }

  // A constraint violation does not carry the code of the Vluent rule, only its path and message.
  // The code is the annotation's name, "ValidateBeanWith", as in the starter.
  private FieldProblem toProblem(ConstraintViolation<?> violation) {
    return new FieldProblem(
        violation.getPropertyPath().toString(),
        violation.getConstraintDescriptor().getAnnotation().annotationType().getSimpleName(),
        violation.getMessage());
  }
}
