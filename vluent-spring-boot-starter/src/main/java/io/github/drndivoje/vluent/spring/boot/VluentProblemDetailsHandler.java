package io.github.drndivoje.vluent.spring.boot;

import java.util.List;
import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.context.NoSuchMessageException;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Returns validation errors of {@code @Valid} arguments as RFC 9457 problem details. Enable it with
 * {@code vluent.web.problem-details.enabled=true}; define your own bean of this type to replace it.
 *
 * <pre>{@code
 * HTTP/1.1 400 Bad Request
 * Content-Type: application/problem+json
 *
 * {
 *   "type": "about:blank",
 *   "title": "Bad Request",
 *   "status": 400,
 *   "detail": "Validation failed",
 *   "instance": "/users",
 *   "errors": [
 *     { "field": "birthDate", "code": "age.min", "message": "must be at least 18 years old" },
 *     { "field": "firstName", "code": "NotBlank", "message": "must not be blank" }
 *   ]
 * }
 * }</pre>
 *
 * <p>It handles the errors of Vluent and of Bean Validation alike. Messages are resolved through
 * the application's {@link MessageSource} with the request's locale, so error codes can be
 * translated in {@code messages.properties}; otherwise the default messages are used. Errors on the
 * object itself have an empty {@code field}.
 *
 * <p>It runs before advices with the default order, so that it takes precedence over a generic
 * handler, such as one extending {@code ResponseEntityExceptionHandler}.
 */
@RestControllerAdvice
@Order(-1)
public class VluentProblemDetailsHandler {

  /**
   * One validation error in the response.
   *
   * @param field the property path, or an empty string for errors on the object itself
   * @param code the error code
   * @param message the resolved message
   */
  public record FieldProblem(String field, String code, String message) {}

  private final MessageSource messageSource;

  /**
   * Creates the handler.
   *
   * @param messageSource the message source used to resolve messages; may be {@code null}, then the
   *     default messages are used
   */
  public VluentProblemDetailsHandler(MessageSource messageSource) {
    this.messageSource = messageSource;
  }

  /**
   * Converts the validation errors of a {@code @Valid} argument into a problem detail.
   *
   * @param exception the exception with the validation errors
   * @param locale the locale of the request
   * @return the problem detail, with status 400 and the errors in the {@code errors} property
   */
  @ExceptionHandler(MethodArgumentNotValidException.class)
  public ProblemDetail handleMethodArgumentNotValid(
      MethodArgumentNotValidException exception, Locale locale) {
    List<FieldProblem> errors =
        exception.getBindingResult().getAllErrors().stream()
            .map(error -> toProblem(error, locale))
            .toList();
    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Validation failed");
    problem.setProperty("errors", errors);
    return problem;
  }

  private FieldProblem toProblem(ObjectError error, Locale locale) {
    String field = error instanceof FieldError fieldError ? fieldError.getField() : "";
    return new FieldProblem(field, error.getCode(), message(error, locale));
  }

  private String message(ObjectError error, Locale locale) {
    if (messageSource != null) {
      try {
        return messageSource.getMessage(error, locale);
      } catch (NoSuchMessageException e) {
        // fall back to the default message
      }
    }
    return error.getDefaultMessage() != null ? error.getDefaultMessage() : error.getCode();
  }
}
