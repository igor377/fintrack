package com.fintrack.demo.user.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fintrack.demo.shared.exception.BusinessRuleException;
import com.fintrack.demo.shared.exception.ResourceNotFoundException;
import com.fintrack.demo.user.dto.UpdateRoleDTO;
import com.fintrack.demo.user.dto.UserResponseDTO;
import com.fintrack.demo.user.entity.User;
import com.fintrack.demo.user.mapper.UserMapper;
import com.fintrack.demo.user.repository.UserRepository;

@Service
public class AdminService {

    private final UserRepository userRepository;

    public AdminService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional
    public UserResponseDTO updateUserRole(String loggedEmail, UpdateRoleDTO updateRoleDTO) {
        User targetUser = userRepository.findById(updateRoleDTO.userId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        if (targetUser.getEmail().equals(loggedEmail)) {
            throw new BusinessRuleException("You cannot change your own role.");
        }

        targetUser.setRole(updateRoleDTO.newRole());

        return UserMapper.toResponseDTO(targetUser);
    }
}
