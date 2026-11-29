package com.outliers.repo;

import com.outliers.model.User;
import com.outliers.util.enums.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    List<User> findTop200ByRoleAndIdNotOrderByCreatedAtDesc(Role role, Long id);

    List<User> findTop200ByIdNotOrderByCreatedAtDesc(Long id);
}
