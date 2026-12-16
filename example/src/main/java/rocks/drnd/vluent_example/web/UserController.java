package rocks.drnd.vluent_example.web;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import rocks.drnd.vluent_example.dto.CreateUserRequest;
import rocks.drnd.vluent_example.dto.UserResponse;
import rocks.drnd.vluent_example.service.UserService;

@RestController
@RequestMapping("/users")
public class UserController {

  private final UserService userService;

  public UserController(UserService userService) {
    this.userService = userService;
  }

  @GetMapping
  public List<UserResponse> getUsers() {
    return userService.getUsers();
  }

  // No @InitBinder needed: the Vluent starter applies the UserValidator bean to every @Valid
  // CreateUserRequest, next to its Bean Validation annotations.
  @PostMapping
  public ResponseEntity<UserResponse> createUser(@RequestBody @Valid CreateUserRequest request) {
    return new ResponseEntity<>(userService.createUser(request), HttpStatus.CREATED);
  }
}
