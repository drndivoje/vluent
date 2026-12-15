package io.github.drndivoje.vluent.spring.boot;

import io.github.drndivoje.vluent.api.Validator;
import io.github.drndivoje.vluent.api.VluentSpringValidator;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.BeanFactoryAware;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.core.ResolvableType;
import org.springframework.util.ClassUtils;

/**
 * Collects the Vluent {@link Validator} beans of the application context and the type each of them
 * validates.
 *
 * <p>The validated type is taken from the bean's generic type: from the return type of a
 * {@code @Bean} method ({@code Validator<User> userValidator()}) or from the bean class ({@code
 * class UserValidator implements Validator<User>}). If it cannot be determined, e.g. for a
 * {@code @Bean} method declared to return a raw {@code Validator}, the application fails to start.
 *
 * <p>Validators are kept in {@code @Order} / {@link org.springframework.core.Ordered} order. A
 * validator of a type also applies to its subtypes.
 */
public class VluentValidatorRegistry implements SmartInitializingSingleton, BeanFactoryAware {

  private static final Log LOG = LogFactory.getLog(VluentValidatorRegistry.class);

  /**
   * A validator bean and the type it validates.
   *
   * @param beanName the name of the bean
   * @param type the validated type
   * @param validator the validator
   */
  public record Registration(String beanName, Class<?> type, Validator<?> validator) {}

  private ConfigurableListableBeanFactory beanFactory;
  private volatile List<Registration> registrations = List.of();
  private volatile List<SpringAdapter> adapters = List.of();

  /** Creates the registry. It is registered by {@link VluentAutoConfiguration}. */
  public VluentValidatorRegistry() {}

  @Override
  public void setBeanFactory(BeanFactory beanFactory) throws BeansException {
    this.beanFactory = (ConfigurableListableBeanFactory) beanFactory;
  }

  @Override
  public void afterSingletonsInstantiated() {
    Map<Validator<?>, String> names = new IdentityHashMap<>();
    beanFactory.getBeansOfType(Validator.class).forEach((name, bean) -> names.put(bean, name));

    List<Registration> found = new ArrayList<>();
    beanFactory
        .getBeanProvider(Validator.class)
        .orderedStream()
        .forEach(
            validator -> {
              String name = names.get(validator);
              found.add(new Registration(name, validatedType(name, validator), validator));
            });
    warnAboutDuplicates(found);

    this.registrations = List.copyOf(found);
    this.adapters = found.stream().map(SpringAdapter::of).toList();
    if (LOG.isDebugEnabled()) {
      found.forEach(r -> LOG.debug("Vluent validator '" + r.beanName() + "' for " + r.type()));
    }
  }

  /**
   * Returns the registered validators, in order.
   *
   * @return the registrations
   */
  public List<Registration> getRegistrations() {
    return registrations;
  }

  /**
   * Returns the validators that apply to the given class, as Spring validators, in order.
   *
   * @param targetClass the class of the validated object
   * @return the matching validators, empty if there are none
   */
  public List<org.springframework.validation.Validator> springValidatorsFor(Class<?> targetClass) {
    List<org.springframework.validation.Validator> matching = new ArrayList<>();
    for (SpringAdapter adapter : adapters) {
      if (adapter.type().isAssignableFrom(targetClass)) {
        matching.add(adapter.validator());
      }
    }
    return matching;
  }

  private Class<?> validatedType(String beanName, Validator<?> validator) {
    ResolvableType declared = ResolvableType.NONE;
    if (beanName != null && beanFactory.containsBeanDefinition(beanName)) {
      declared = beanFactory.getMergedBeanDefinition(beanName).getResolvableType();
    }
    Class<?> type = declared.as(Validator.class).getGeneric(0).resolve();
    if (type == null) {
      type = ResolvableType.forInstance(validator).as(Validator.class).getGeneric(0).resolve();
    }
    if (type == null) {
      throw new IllegalStateException(
          "Cannot determine the type validated by the Vluent validator bean '"
              + beanName
              + "' ("
              + validator.getClass().getName()
              + "). Declare the type on the bean, e.g. a @Bean method returning Validator<User>,"
              + " or a class implementing Validator<User>.");
    }
    return type;
  }

  private void warnAboutDuplicates(List<Registration> found) {
    ClassLoader classLoader = beanFactory.getBeanClassLoader();
    if (!ClassUtils.isPresent("jakarta.validation.Constraint", classLoader)) {
      return;
    }
    for (Registration registration : found) {
      if (registration
          .type()
          .isAnnotationPresent(io.github.drndivoje.vluent.api.ValidateBeanWith.class)) {
        LOG.warn(
            registration.type().getName()
                + " is annotated with @ValidateBeanWith and also has the Vluent validator bean '"
                + registration.beanName()
                + "'. In Spring MVC both are applied to @Valid arguments; remove one of them if the"
                + " rules are the same.");
      }
    }
  }

  private record SpringAdapter(Class<?> type, org.springframework.validation.Validator validator) {

    @SuppressWarnings({"unchecked", "rawtypes"})
    static SpringAdapter of(Registration registration) {
      return new SpringAdapter(
          registration.type(),
          new VluentSpringValidator(registration.type(), registration.validator()));
    }
  }
}
