package rocks.drnd.vluent_example.persistence;

import jakarta.persistence.Embeddable;
import jakarta.persistence.Embedded;

@Embeddable
public record CoApplicantEmbeddable(String name, @Embedded AddressEmbeddable address) {}
