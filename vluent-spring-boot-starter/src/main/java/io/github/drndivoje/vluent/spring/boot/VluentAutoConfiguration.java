package io.github.drndivoje.vluent.spring.boot;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Auto-configuration of Vluent for Spring Boot.
 *
 * <ul>
 *   <li>With Jakarta Bean Validation: validators declared in {@link
 *       io.github.drndivoje.vluent.api.ValidateBeanWith} are taken from the application context, or
 *       created with constructor injection, so they can use Spring beans.
 *   <li>In Spring MVC applications: every {@link io.github.drndivoje.vluent.api.Validator} bean is
 *       applied to the {@code @Valid} arguments of its type, next to Bean Validation. Disable this
 *       with {@code vluent.web.enabled=false}.
 *   <li>Optionally, with {@code vluent.web.problem-details.enabled=true}: validation errors are
 *       returned as RFC 9457 problem details, see {@link VluentProblemDetailsHandler}.
 * </ul>
 */
@AutoConfiguration
public class VluentAutoConfiguration {

  /** Creates the auto-configuration. Called by Spring Boot. */
  public VluentAutoConfiguration() {}

  /** Lets {@code @ValidateBeanWith} validators use Spring beans. */
  @Configuration(proxyBeanMethods = false)
  @ConditionalOnClass(name = "jakarta.validation.ConstraintValidator")
  static class BeanValidationConfiguration {

    // static: a BeanPostProcessor must not depend on its declaring configuration instance
    @Bean
    static ValidatorInstanceFactoryPostProcessor vluentValidatorInstanceFactoryPostProcessor() {
      return new ValidatorInstanceFactoryPostProcessor();
    }
  }

  /** Applies Vluent validator beans to {@code @Valid} arguments in Spring MVC. */
  @Configuration(proxyBeanMethods = false)
  @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
  @ConditionalOnClass(name = "org.springframework.web.servlet.DispatcherServlet")
  @ConditionalOnProperty(
      prefix = "vluent.web",
      name = "enabled",
      havingValue = "true",
      matchIfMissing = true)
  static class WebMvcConfiguration {

    @Bean
    @ConditionalOnMissingBean
    VluentValidatorRegistry vluentValidatorRegistry() {
      return new VluentValidatorRegistry();
    }

    @Bean
    VluentValidatorBinderAdvice vluentValidatorBinderAdvice(VluentValidatorRegistry registry) {
      return new VluentValidatorBinderAdvice(registry);
    }

    @Bean
    @ConditionalOnProperty(
        prefix = "vluent.web.problem-details",
        name = "enabled",
        havingValue = "true")
    @ConditionalOnMissingBean
    VluentProblemDetailsHandler vluentProblemDetailsHandler(
        ObjectProvider<MessageSource> messageSource) {
      return new VluentProblemDetailsHandler(messageSource.getIfAvailable());
    }
  }
}
