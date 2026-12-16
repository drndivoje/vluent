package rocks.drnd.vluent_example.dto;

import java.time.LocalDate;

/** The address is {@code null} until it is set. */
public record UserResponse(
    String id,
    String firstName,
    String lastName,
    LocalDate birthDate,
    String email,
    Address address) {}
