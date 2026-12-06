package com.rentaly.auth.service;

import com.rentaly.auth.dto.RegistrationDto;
import com.rentaly.auth.dto.UserProfileDto;
import com.rentaly.auth.entity.Role;
import com.rentaly.auth.entity.User;
import com.rentaly.shared.exception.BusinessException;
import com.rentaly.shared.exception.ResourceNotFoundException;
import com.rentaly.auth.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Everything that has to do with user accounts.
 */
@Service
@Transactional
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final Path uploadDir;

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${rentaly.upload.dir:uploads/users}") String uploadDir
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        // Be defensive: unit tests (and some deployments) may pass null, and
        // Path.of(null) would otherwise throw during bean/instance creation.
        String resolved = (uploadDir == null || uploadDir.isBlank()) ? "uploads/users" : uploadDir;
        this.uploadDir = Path.of(resolved);
    }

    /** Register without a driving-license file (JSON API / tests). */
    public User register(RegistrationDto dto) {
        try {
            return register(dto, null);
        } catch (IOException ex) {
            // No file is involved here, but keep the public signature free of
            // checked exceptions for callers such as the JSON endpoint.
            throw new BusinessException("Could not complete registration. Please try again.");
        }
    }

    /**
     * Register a new customer.
     * - Email is normalised to lower case and must be unique.
     * - The password is hashed with BCrypt before saving.
     * - Role is always USER, so a customer can never register as admin.
     * - Driving license file is saved and path stored.
     */
    public User register(RegistrationDto dto, MultipartFile drivingLicense) throws IOException {
        if (dto == null || isBlank(dto.getEmail()) || isBlank(dto.getPassword())) {
            throw new BusinessException("Email and password are required.");
        }
        if (!dto.passwordsMatch()) {
            throw new BusinessException("Passwords do not match.");
        }
        String email = dto.getEmail().trim().toLowerCase();

        if (userRepository.existsByEmail(email)) {
            throw new BusinessException("An account with this email already exists.");
        }

        User user = new User();
        user.setFullName(dto.getFullName() == null ? "" : dto.getFullName().trim());
        user.setEmail(email);
        user.setPhone(dto.getPhone() == null ? null : dto.getPhone().trim());
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setRole(Role.USER);

        // Persist first so the license filename can include the real user id.
        User saved = userRepository.save(user);

        if (drivingLicense != null && !drivingLicense.isEmpty()) {
            String filename = saveDrivingLicense(drivingLicense, saved.getId());
            saved.setDrivingLicensePath(filename);
            saved.setDrivingLicenseVerified(false);
            saved = userRepository.save(saved);
        }

        return saved;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /**
     * Save the driving license file and return the stored path/filename.
     */
    private String saveDrivingLicense(MultipartFile file, Long userId) throws IOException {
        Files.createDirectories(uploadDir);
        String originalFilename = file.getOriginalFilename();
        String extension = "";
        if (originalFilename != null && originalFilename.contains(".")) {
            extension = originalFilename.substring(originalFilename.lastIndexOf('.'));
        }
        String filename = "dl_" + userId + "_" + System.currentTimeMillis() + extension;
        Path targetPath = uploadDir.resolve(filename);
        Files.copy(file.getInputStream(), targetPath);
        return filename;
    }

    public byte[] loadDrivingLicense(String filename) throws IOException {
        Path filePath = uploadDir.resolve(filename);
        return Files.readAllBytes(filePath);
    }

    public void verifyDrivingLicense(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        user.setDrivingLicenseVerified(true);
        userRepository.save(user);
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
                user.getCreatedAt(),
                user.getDrivingLicenseVerified(),
                user.getDrivingLicensePath()
        );
    }

    @Transactional(readOnly = true)
    public User findById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
    }
}
