package rocks.drnd.vluent_example.config;

import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** The loan amounts we offer, see {@code application.properties}. */
@ConfigurationProperties("example.loan")
public record LoanLimits(BigDecimal minAmount, BigDecimal maxAmount) {}
