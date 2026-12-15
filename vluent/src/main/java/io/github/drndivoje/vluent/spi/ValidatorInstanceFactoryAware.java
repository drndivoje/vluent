package io.github.drndivoje.vluent.spi;

/**
 * Implemented by Vluent components that create validators from their classes, e.g. the Bean
 * Validation constraint validator behind {@link io.github.drndivoje.vluent.api.ValidateBeanWith}.
 *
 * <p>A framework integration calls {@link #setValidatorInstanceFactory(ValidatorInstanceFactory)}
 * after it has created such a component and before the component is used. For example, the Vluent
 * Spring Boot starter does so with a Spring {@code BeanPostProcessor}, because Spring creates Bean
 * Validation constraint validators as beans.
 *
 * <p>This is a service provider interface for framework integrations, not for application code.
 */
public interface ValidatorInstanceFactoryAware {

  /**
   * Sets the factory that creates validator instances.
   *
   * @param factory the factory; must not be {@code null}
   */
  void setValidatorInstanceFactory(ValidatorInstanceFactory factory);
}
