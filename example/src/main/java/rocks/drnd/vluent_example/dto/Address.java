package rocks.drnd.vluent_example.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.github.drndivoje.vluent.api.ValidateBeanWith;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import rocks.drnd.vluent_example.validation.AddressValidator;

/** Simple checks are annotations; the zip code rules depend on the country, so they use Vluent. */
@ValidateBeanWith(AddressValidator.class)
public record Address(
    @NotBlank @Size(max = 200) String street,
    @NotBlank @Size(max = 200) String city,
    @JsonProperty("zip_code") String zipCode,
    @NotBlank @Size(max = 200) String country) {}
