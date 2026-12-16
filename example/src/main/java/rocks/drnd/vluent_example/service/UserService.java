package rocks.drnd.vluent_example.service;

import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rocks.drnd.vluent_example.dto.CreateUserRequest;
import rocks.drnd.vluent_example.dto.UserResponse;
import rocks.drnd.vluent_example.persistence.UserEntity;
import rocks.drnd.vluent_example.persistence.UserRepository;

@Service
@Transactional
public class UserService {

  private final UserRepository users;

  public UserService(UserRepository users) {
    this.users = users;
  }

  public UserResponse createUser(CreateUserRequest request) {
    UserEntity user =
        new UserEntity(
            request.firstName(),
            request.lastName(),
            request.birthDate(),
            // the unique constraint is case-sensitive
            request.email().toLowerCase(Locale.ROOT));
    return toResponse(users.save(user));
  }

  @Transactional(readOnly = true)
  public List<UserResponse> getUsers() {
    return users.findAll().stream().map(UserService::toResponse).toList();
  }

  private static UserResponse toResponse(UserEntity user) {
    return new UserResponse(
        user.getId(),
        user.getFirstName(),
        user.getLastName(),
        user.getBirthDate(),
        user.getEmail(),
        user.getAddress() == null ? null : user.getAddress().toAddress());
  }
}
