package rocks.drnd.vluent_example.service;

import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rocks.drnd.vluent_example.dto.Address;
import rocks.drnd.vluent_example.persistence.AddressEmbeddable;
import rocks.drnd.vluent_example.persistence.UserRepository;

@Service
public class AddressService {

  private final UserRepository users;

  public AddressService(UserRepository users) {
    this.users = users;
  }

  /** Sets the address of a user. Returns empty if the user does not exist. */
  @Transactional
  public Optional<Address> addAddress(String userId, Address address) {
    return users
        .findById(userId)
        .map(
            user -> {
              user.setAddress(AddressEmbeddable.from(address));
              return address;
            });
  }
}
