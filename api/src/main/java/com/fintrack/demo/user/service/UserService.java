package com.fintrack.demo.user.service;

import java.time.Clock;
import java.time.OffsetDateTime;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fintrack.demo.shared.util.CpfUtil;
import com.fintrack.demo.shared.util.EmailUtil;
import com.fintrack.demo.user.dto.CreateUserDTO;
import com.fintrack.demo.user.dto.UserResponseDTO;
import com.fintrack.demo.user.entity.User;
import com.fintrack.demo.user.exception.CPFAlreadyExistsException;
import com.fintrack.demo.user.exception.EmailAlreadyExistsException;
import com.fintrack.demo.user.mapper.UserMapper;
import com.fintrack.demo.user.repository.UserRepository;

@Service 
public class UserService {
    
    private final Clock clock;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final int LOCKOUT_DURATION_MINUTES = 15;

    public UserService(Clock clock, UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.clock = clock;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional 
    public UserResponseDTO registerUser(CreateUserDTO createUser) {
        assertAvailable(createUser);
        User user = UserMapper.toEntity(createUser, passwordEncoder.encode(createUser.password()));
        return UserMapper.toResponseDTO(userRepository.save(user));
    }

    private void assertAvailable(CreateUserDTO createUser) {
        if (userRepository.existsByCpf(CpfUtil.cleanCpf(createUser.cpf()))) {
            throw new CPFAlreadyExistsException(createUser.cpf());
        }
        if (userRepository.existsByEmail(EmailUtil.normalizeEmail(createUser.email()))) {
            throw new EmailAlreadyExistsException();
        }
    }

    @Transactional
    public void incrementFailedLoginAttempts(User user) {
        user.setFailedLoginAttempts(user.getFailedLoginAttempts() + 1);
        if (user.getFailedLoginAttempts() >= MAX_FAILED_ATTEMPTS) {
            user.setLockoutUntil(OffsetDateTime.now(clock).plusMinutes(LOCKOUT_DURATION_MINUTES));
            user.setFailedLoginAttempts(0);
        }
        userRepository.save(user);
    } 

    @Transactional
    public void resetFailedLoginAttempts(User user) {
        user.setFailedLoginAttempts(0);
        user.setLockoutUntil(null);
        userRepository.save(user);
    }

    @Transactional
    public UserResponseDTO resetPassword(User user, String newPassword) {
        user.setPassword(passwordEncoder.encode(newPassword));
        return UserMapper.toResponseDTO(userRepository.save(user));
    }

}
