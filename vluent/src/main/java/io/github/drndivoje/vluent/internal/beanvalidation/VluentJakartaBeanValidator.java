package io.github.drndivoje.vluent.internal.beanvalidation;

import io.github.drndivoje.vluent.api.ValidateBeanWith;
import io.github.drndivoje.vluent.api.ValidationError;
import io.github.drndivoje.vluent.api.ValidationResult;
import io.github.drndivoje.vluent.api.Validator;
import io.github.drndivoje.vluent.internal.Util;
import io.github.drndivoje.vluent.spi.ValidatorInstanceFactory;
import io.github.drndivoje.vluent.spi.ValidatorInstanceFactoryAware;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.ConstraintValidatorContext.ConstraintViolationBuilder;
import jakarta.validation.ConstraintValidatorContext.ConstraintViolationBuilder.NodeBuilderCustomizableContext;
import jakarta.validation.ConstraintValidatorContext.ConstraintViolationBuilder.NodeBuilderDefinedContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The Jakarta Bean Validation constraint validator for the {@link ValidateBeanWith} annotation.
 *
 * <p>It executes all configured Vluent validators. Each {@link ValidationError} is reported as a
 * separate constraint violation, with the error's path as the property path. The message is
 * escaped, so it is not interpreted as a message template. Codes and arguments cannot be carried by
 * a constraint violation and are not reported.
 *
 * <p>Validator instances are created by a {@link ValidatorInstanceFactory}. The default one uses
 * the public no-argument constructor; framework integrations can set another one through {@link
 * ValidatorInstanceFactoryAware}.
 */
public class VluentJakartaBeanValidator
    implements ConstraintValidator<ValidateBeanWith, Object>, ValidatorInstanceFactoryAware {

  private static final Pattern SEGMENT = Pattern.compile("([^\\[\\]]*)((?:\\[\\d+])*)");
  private static final Pattern INDEX = Pattern.compile("\\[(\\d+)]");

  private ValidatorInstanceFactory validatorInstanceFactory = Util::createValidatorInstance;
  private List<Validator<Object>> validators;

  /** Creates the validator. It is called by the Bean Validation provider. */
  public VluentJakartaBeanValidator() {}

  @Override
  public void setValidatorInstanceFactory(ValidatorInstanceFactory factory) {
    this.validatorInstanceFactory = Objects.requireNonNull(factory, "factory must not be null");
  }

  @Override
  public void initialize(ValidateBeanWith constraintAnnotation) {
    Class<? extends Validator>[] validatorClasses = constraintAnnotation.value();
    List<Validator<Object>> instances = new ArrayList<>(validatorClasses.length);
    for (Class<? extends Validator> validatorClass : validatorClasses) {
      instances.add(
          Objects.requireNonNull(
              validatorInstanceFactory.getInstance(validatorClass),
              () -> "No instance of " + validatorClass.getName()));
    }
    this.validators = List.copyOf(instances);
  }

  @Override
  public boolean isValid(Object value, ConstraintValidatorContext context) {
    boolean isValid = true;
    for (Validator<Object> validator : validators) {
      ValidationResult result = validator.validate(value);
      if (!result.isValid()) {
        // report Vluent's own errors instead of the generic ValidateBeanWith message
        context.disableDefaultConstraintViolation();
        for (ValidationError error : result.getErrors()) {
          addViolation(context, error);
        }
        isValid = false;
      }
    }
    return isValid;
  }

  private static void addViolation(ConstraintValidatorContext context, ValidationError error) {
    List<Node> nodes = parse(error.path());
    if (nodes == null) {
      // unparsable path: report on the object and keep the path in the message
      context
          .buildConstraintViolationWithTemplate(escape(error.path() + ": " + error.message()))
          .addConstraintViolation();
      return;
    }
    ConstraintViolationBuilder builder =
        context.buildConstraintViolationWithTemplate(escape(error.message()));
    // an index belongs to the element of the previous property, which in the Bean Validation API
    // is set on the following node (or on a bean node at the end)
    Object current = builder;
    Integer pendingIndex = null;
    for (Node node : nodes) {
      NodeBuilderCustomizableContext property = addPropertyNode(current, node.name());
      current = pendingIndex == null ? property : property.inIterable().atIndex(pendingIndex);
      pendingIndex = node.index();
    }
    if (pendingIndex != null) {
      addBeanNode(current).inIterable().atIndex(pendingIndex).addConstraintViolation();
    } else if (current instanceof NodeBuilderCustomizableContext c) {
      c.addConstraintViolation();
    } else if (current instanceof NodeBuilderDefinedContext c) {
      c.addConstraintViolation();
    } else {
      builder.addConstraintViolation();
    }
  }

  private static NodeBuilderCustomizableContext addPropertyNode(Object current, String name) {
    return switch (current) {
      case NodeBuilderCustomizableContext c -> c.addPropertyNode(name);
      case NodeBuilderDefinedContext c -> c.addPropertyNode(name);
      case ConstraintViolationBuilder c -> c.addPropertyNode(name);
      default -> throw new IllegalStateException("Unexpected builder " + current);
    };
  }

  private static ConstraintViolationBuilder.LeafNodeBuilderCustomizableContext addBeanNode(
      Object current) {
    return switch (current) {
      case NodeBuilderCustomizableContext c -> c.addBeanNode();
      case NodeBuilderDefinedContext c -> c.addBeanNode();
      default -> throw new IllegalStateException("Unexpected builder " + current);
    };
  }

  /** A property node with an optional index of the element, e.g. {@code emails[1]}. */
  private record Node(String name, Integer index) {}

  /**
   * Parses a path like {@code items[0].sku} into nodes. Only one index per segment is supported.
   *
   * @return the nodes, empty for an empty path, or {@code null} if the path cannot be parsed
   */
  static List<Node> parse(String path) {
    List<Node> nodes = new ArrayList<>();
    if (path.isEmpty()) {
      return nodes;
    }
    for (String segment : path.split("\\.", -1)) {
      Matcher matcher = SEGMENT.matcher(segment);
      if (!matcher.matches() || matcher.group(1).isEmpty()) {
        return null;
      }
      Matcher index = INDEX.matcher(matcher.group(2));
      List<Integer> indexes = new ArrayList<>();
      while (index.find()) {
        indexes.add(Integer.parseInt(index.group(1)));
      }
      if (indexes.size() > 1) {
        return null;
      }
      nodes.add(new Node(matcher.group(1), indexes.isEmpty() ? null : indexes.get(0)));
    }
    return nodes;
  }

  /** Escapes the characters that have a meaning in Bean Validation message templates. */
  static String escape(String message) {
    StringBuilder escaped = new StringBuilder(message.length());
    for (char c : message.toCharArray()) {
      if (c == '\\' || c == '{' || c == '}' || c == '$') {
        escaped.append('\\');
      }
      escaped.append(c);
    }
    return escaped.toString();
  }
}
