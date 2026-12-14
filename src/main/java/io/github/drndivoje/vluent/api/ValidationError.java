package io.github.drndivoje.vluent.api;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * A single validation error.
 *
 * <p>The structure follows Spring's {@code FieldError} and Bean Validation's {@code
 * ConstraintViolation}: a property path, a code that can be used as a message key, positional
 * message arguments and a default message.
 *
 * @param path the property path of the invalid value relative to the validated object, e.g. {@code
 *     address.zipCode} or {@code emails[1]}; empty if the error refers to the validated object
 *     itself
 * @param code the error code, e.g. {@code age.min}; it can be used as a key in {@code
 *     messages.properties}
 * @param message the default, human-readable message; it is plain text, not a message template
 * @param args the positional message arguments, referenced as {@code {0}}, {@code {1}}, ... in
 *     resolved messages
 */
public record ValidationError(String path, String code, String message, List<Object> args) {

  /** The code of errors created without an explicit code. */
  public static final String DEFAULT_CODE = "vluent.invalid";

  /**
   * Creates a validation error.
   *
   * @param path the property path; {@code null} is treated as empty
   * @param code the error code; must not be {@code null}
   * @param message the default message; must not be {@code null}
   * @param args the message arguments; {@code null} is treated as empty. The list is copied.
   * @throws NullPointerException if {@code code} or {@code message} is {@code null}
   */
  public ValidationError {
    Objects.requireNonNull(code, "code");
    Objects.requireNonNull(message, "message");
    path = path == null ? "" : path;
    args = args == null ? List.of() : Collections.unmodifiableList(new ArrayList<>(args));
  }

  /**
   * Returns this error with the given path placed in front of its own path, e.g. {@code zipCode}
   * under {@code address} becomes {@code address.zipCode}, and {@code [2]} under {@code emails}
   * becomes {@code emails[2]}.
   *
   * @param parent the parent path; if {@code null} or empty, this error is returned unchanged
   * @return a new error with the combined path, or this error if {@code parent} is empty
   */
  public ValidationError under(String parent) {
    if (parent == null || parent.isEmpty()) {
      return this;
    }
    if (path.isEmpty()) {
      return new ValidationError(parent, code, message, args);
    }
    String separator = path.startsWith("[") ? "" : ".";
    return new ValidationError(parent + separator + path, code, message, args);
  }
}
