package rocks.drnd.vluent_example.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<UserEntity, String> {

  boolean existsByEmailIgnoreCase(String email);
}
