package in.maturfpark.domain.repository;

import in.maturfpark.domain.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

	Optional<User> findByMobileNumber(String mobileNumber);

	Optional<User> findByEmail(String email);

	boolean existsByMobileNumber(String mobileNumber);

	boolean existsByEmail(String email);

	List<User> findByActiveTrueAndMobileVerifiedTrue();

	List<User> findAllByOrderByCreatedAtDesc();

	Page<User> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
