package rocks.drnd.vluent_example.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** The names are checked by annotations, the rest by the {@code UserValidator} bean. */
public record CreateUserRequest(
    @NotBlank @Size(max = 100) String firstName,
    @NotBlank @Size(max = 100) String lastName,
    LocalDate birthDate,
    String email) {}
