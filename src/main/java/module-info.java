/**
 * Vluent: composable, testable Java validation rules.
 *
 * <p>Only the {@code io.github.drndivoje.vluent.api} package is public API. Everything under {@code
 * io.github.drndivoje.vluent.internal} is an implementation detail and may change without notice.
 *
 * <p>Jakarta Bean Validation is an optional dependency. It is only needed when {@link
 * io.github.drndivoje.vluent.api.ValidateBeanWith} is used. Spring is an optional dependency as
 * well. It is only needed when {@link io.github.drndivoje.vluent.api.VluentSpringValidator} is
 * used.
 *
 * <p>{@link io.github.drndivoje.vluent.api.Vluent#scan(Object)} reads annotated fields
 * reflectively, so modules that use it must open the packages of the validated classes to this
 * module, e.g. {@code opens com.example.model to io.github.drndivoje.vluent;}.
 */
module io.github.drndivoje.vluent {
  requires static jakarta.validation;
  requires static spring.context;
  requires static spring.beans;

  exports io.github.drndivoje.vluent.api;

  // Not exported (clients cannot compile against it), but opened so that a Bean Validation
  // provider (Hibernate Validator, Spring's ConstraintValidatorFactory, ...) can instantiate
  // VluentJakartaBeanValidator reflectively at runtime.
  opens io.github.drndivoje.vluent.internal.beanvalidation;
}
