/**
 * Vluent: composable, testable Java validation rules.
 *
 * <p>The {@code io.github.drndivoje.vluent.api} package is the public API. The {@code
 * io.github.drndivoje.vluent.spi} package is a service provider interface for framework
 * integrations, such as the Vluent Spring Boot starter. Everything under {@code
 * io.github.drndivoje.vluent.internal} is an implementation detail and may change without notice.
 *
 * <p>Jakarta Bean Validation is an optional dependency. It is only needed when {@link
 * io.github.drndivoje.vluent.api.ValidateBeanWith} is used. Spring is an optional dependency as
 * well. It is only needed when {@link io.github.drndivoje.vluent.api.VluentSpringValidator} is
 * used.
 */
module io.github.drndivoje.vluent {
  requires static jakarta.validation;
  requires static spring.context;
  requires static spring.beans;

  exports io.github.drndivoje.vluent.api;
  exports io.github.drndivoje.vluent.spi;

  // Not exported (clients cannot compile against it), but opened so that a Bean Validation
  // provider (Hibernate Validator, Spring's ConstraintValidatorFactory, ...) can instantiate
  // VluentJakartaBeanValidator reflectively at runtime.
  opens io.github.drndivoje.vluent.internal.beanvalidation;
}
