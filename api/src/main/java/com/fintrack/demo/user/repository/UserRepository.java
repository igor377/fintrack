package com.fintrack.demo.user.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.fintrack.demo.user.entity.User;

@Repository
public interface UserRepository extends JpaRepository<User, UUID> {
    
    boolean existsByCpf(String cpf);

    boolean existsByEmail(String email);

    Optional<User> findByEmail(String email);
}
