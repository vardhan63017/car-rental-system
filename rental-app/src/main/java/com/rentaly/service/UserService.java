package com.rentaly.service;

import com.rentaly.dto.RegistrationDto;
import com.rentaly.dto.UserProfileDto;
import com.rentaly.entity.Role;
import com.rentaly.entity.User;
import com.rentaly.exception.BusinessException;
import com.rentaly.exception.ResourceNotFoundException;
import com.rentaly.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Everything that has to do with user accounts.
 */
@Service
@Transactional
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Register a new customer.
     * - Email is normalised to lower case and must be unique.
     * - The password is hashed with BCrypt before saving.
     * - Role is always USER, so a customer can never register as admin.
     */
    public User register(RegistrationDto dto) {
        String email = dto.getEmail().trim().toLowerCase();

        if (userRepository.existsByEmail(email)) {
            throw new BusinessException("An account with this email already exists.");
        }

        User user = new User();
        user.setFullName(dto.getFullName().trim());
        user.setEmail(email);
        user.setPhone(dto.getPhone().trim());
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setRole(Role.USER);

        return userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public User findByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
    }

    @Transactional(readOnly = true)
    public List<User> getAllCustomers() {
        return userRepository.findByRole(Role.USER);
    }

    @Transactional(readOnly = true)
    public long countCustomers() {
        return userRepository.countByRole(Role.USER);
    }

    @Transactional(readOnly = true)
    public UserProfileDto findProfileByEmail(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        return new UserProfileDto(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                user.getRole().name(),
                user.getCreatedAt()
        );
    }

    @Transactional(readOnly = true)
    public User findById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
    }
}
