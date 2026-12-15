package io.github.drndivoje.vluent.spring.boot;

import io.github.drndivoje.vluent.api.Validator;
import io.github.drndivoje.vluent.spi.ValidatorInstanceFactory;
import io.github.drndivoje.vluent.spi.ValidatorInstanceFactoryAware;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.BeanFactoryAware;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.beans.factory.config.BeanPostProcessor;

/**
 * Gives Vluent components a {@link ValidatorInstanceFactory} backed by the application context.
 *
 * <p>Spring creates Bean Validation constraint validators as beans, so the constraint validator
 * behind {@link io.github.drndivoje.vluent.api.ValidateBeanWith} passes through this
 * post-processor. Its validator classes are then resolved like this:
 *
 * <ol>
 *   <li>if the context contains exactly one bean of the class, that bean is used;
 *   <li>otherwise a new instance is created with {@link AutowireCapableBeanFactory#createBean}, so
 *       its constructor can take Spring beans.
 * </ol>
 */
public class ValidatorInstanceFactoryPostProcessor implements BeanPostProcessor, BeanFactoryAware {

  private ValidatorInstanceFactory factory;

  /** Creates the post-processor. It is registered by {@link VluentAutoConfiguration}. */
  public ValidatorInstanceFactoryPostProcessor() {}

  @Override
  public void setBeanFactory(BeanFactory beanFactory) {
    AutowireCapableBeanFactory autowiring = (AutowireCapableBeanFactory) beanFactory;
    this.factory = new SpringValidatorInstanceFactory(autowiring);
  }

  @Override
  public Object postProcessBeforeInitialization(Object bean, String beanName) {
    if (bean instanceof ValidatorInstanceFactoryAware aware) {
      aware.setValidatorInstanceFactory(factory);
    }
    return bean;
  }

  private record SpringValidatorInstanceFactory(AutowireCapableBeanFactory beanFactory)
      implements ValidatorInstanceFactory {

    @Override
    @SuppressWarnings("unchecked")
    public <T> Validator<T> getInstance(Class<? extends Validator> validatorClass) {
      Object bean = beanFactory.getBeanProvider(validatorClass).getIfUnique();
      if (bean == null) {
        bean = beanFactory.createBean(validatorClass);
      }
      return (Validator<T>) bean;
    }
  }
}
