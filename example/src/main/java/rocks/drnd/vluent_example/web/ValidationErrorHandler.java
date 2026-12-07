package rocks.drnd.vluent_example.web;

import java.util.Comparator;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Returns validation errors as RFC 9457 problem details with a list of field errors. */
@RestControllerAdvice
public class ValidationErrorHandler {

  public record FieldProblem(String field, String code, String message) {}

  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ProblemDetail handle(MethodArgumentNotValidException exception) {
    List<FieldProblem> errors =
        exception.getBindingResult().getAllErrors().stream()
            .map(ValidationErrorHandler::toProblem)
            .sorted(Comparator.comparing(FieldProblem::field).thenComparing(FieldProblem::code))
            .toList();
    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Validation failed");
    problem.setProperty("errors", errors);
    return problem;
  }

  private static FieldProblem toProblem(ObjectError error) {
    String field = error instanceof FieldError fieldError ? fieldError.getField() : "";
    return new FieldProblem(field, error.getCode(), error.getDefaultMessage());
  }
}
