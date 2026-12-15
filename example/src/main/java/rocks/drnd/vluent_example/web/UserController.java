package rocks.drnd.vluent_example.web;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import rocks.drnd.vluent_example.dto.User;
import rocks.drnd.vluent_example.service.UserService;

@RestController
@RequestMapping("/users")
public class UserController {

  @Autowired private UserService userService;

  @GetMapping
  public ResponseEntity<List<User>> getUsers() {
    return ResponseEntity.ok(userService.getUsers());
  }

  // No @InitBinder needed: the Vluent starter applies the UserValidator bean to every @Valid User,
  // next to the Bean Validation annotations of User.
  @PostMapping
  public ResponseEntity<User> createUser(@RequestBody @Valid User user) {

    User createdUser = userService.createUser(user);
    return new ResponseEntity<>(createdUser, HttpStatus.CREATED);
  }
}
