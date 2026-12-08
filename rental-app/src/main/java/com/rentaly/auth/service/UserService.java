package com.rentaly.auth.service;

import com.rentaly.auth.dto.RegistrationDto;
import com.rentaly.auth.dto.UserProfileDto;
import com.rentaly.auth.entity.PendingRegistration;
import com.rentaly.auth.entity.Role;
import com.rentaly.auth.entity.User;
import com.rentaly.auth.repository.PendingRegistrationRepository;
import com.rentaly.auth.repository.UserRepository;
import com.rentaly.shared.exception.BusinessException;
import com.rentaly.shared.exception.ResourceNotFoundException;
import com.rentaly.shared.mail.EmailService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * Everything that has to do with user accounts.
 */
@Service
@Transactional
public class UserService {

    private static final SecureRandom OTP_RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final PendingRegistrationRepository pendingRegistrationRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailDomainValidator emailDomainValidator;
    private final EmailService emailService;
    private final EmailVerificationService emailVerificationService;
    private final Path uploadDir;
    private final int otpExpiryMinutes;
    private final int maxOtpAttempts;
    private final int resendCooldownSeconds;

    public UserService(
            UserRepository userRepository,
            PendingRegistrationRepository pendingRegistrationRepository,
            PasswordEncoder passwordEncoder,
            EmailDomainValidator emailDomainValidator,
            EmailService emailService,
            EmailVerificationService emailVerificationService,
            @Value("${rentaly.upload.dir:uploads/users}") String uploadDir,
            @Value("${rentaly.otp.expiry-minutes:5}") int otpExpiryMinutes,
            @Value("${rentaly.otp.max-attempts:5}") int maxOtpAttempts,
            @Value("${rentaly.otp.resend-cooldown-seconds:60}") int resendCooldownSeconds
    ) {
        this.userRepository = userRepository;
        this.pendingRegistrationRepository = pendingRegistrationRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailDomainValidator = emailDomainValidator;
        this.emailService = emailService;
        this.emailVerificationService = emailVerificationService;
        // Be defensive: unit tests (and some deployments) may pass null, and
        // Path.of(null) would otherwise throw during bean/instance creation.
        String resolved = (uploadDir == null || uploadDir.isBlank()) ? "uploads/users" : uploadDir;
        this.uploadDir = Path.of(resolved);
        this.otpExpiryMinutes = otpExpiryMinutes;
        this.maxOtpAttempts = maxOtpAttempts;
        this.resendCooldownSeconds = resendCooldownSeconds;
    }

    /**
     * Step 1 of registration: validate the form, save the driving license (if
     * any) and store a pending registration, then email a 6-digit OTP. The
     * real user row is not created until {@link #verifyRegistrationOtp}.
     */
    public PendingRegistration initiateRegistration(RegistrationDto dto, MultipartFile drivingLicense) throws IOException {
        validateRegistration(dto);
        String email = normalizeEmail(dto.getEmail());

        if (userRepository.existsByEmail(email)) {
            throw new BusinessException("Account already exists. Please login.");
        }

        int atIndex = email.lastIndexOf('@');
        if (atIndex <= 0 || atIndex == email.length() - 1) {
            throw new BusinessException("Please enter a valid email address.");
        }
        if (emailDomainValidator.validate(email.substring(atIndex + 1))
                == EmailDomainValidator.Result.DOMAIN_NOT_FOUND) {
            throw new BusinessException("Email address does not exist.");
        }

        LocalDateTime now = LocalDateTime.now();
        PendingRegistration pending = pendingRegistrationRepository.findByEmail(email).orElse(null);

        if (pending != null) {
            long secondsSinceLastSend = Duration.between(pending.getLastSentAt(), now).getSeconds();
            if (secondsSinceLastSend < resendCooldownSeconds) {
                long wait = Math.max(resendCooldownSeconds - secondsSinceLastSend, 1);
                throw new BusinessException(
                        "Please wait " + wait + " seconds before requesting a new verification code.");
            }
        }

        String licensePath = pending == null ? null : pending.getDrivingLicensePath();
        if (drivingLicense != null && !drivingLicense.isEmpty()) {
            String newPath = saveDrivingLicense(drivingLicense, null);
            if (licensePath != null) {
                deleteStoredFile(licensePath);
            }
            licensePath = newPath;
        }

        String otp = generateOtp();
        if (pending == null) {
            pending = new PendingRegistration();
            pending.setEmail(email);
            pending.setCreatedAt(now);
        }
        pending.setFullName(dto.getFullName().trim());
        pending.setPhone(dto.getPhone() == null ? null : dto.getPhone().trim());
        pending.setPasswordHash(passwordEncoder.encode(dto.getPassword()));
        pending.setDrivingLicensePath(licensePath);
        pending.setOtpHash(passwordEncoder.encode(otp));
        pending.setExpiresAt(now.plusMinutes(otpExpiryMinutes));
        pending.setAttempts(0);
        pending.setLastSentAt(now);
        pendingRegistrationRepository.save(pending);

        try {
            emailService.sendOtpEmail(email, pending.getFullName(), otp, otpExpiryMinutes);
        } catch (BusinessException ex) {
            // Do not leave an unusable pending registration behind.
            pendingRegistrationRepository.delete(pending);
            deleteStoredFile(licensePath);
            throw ex;
        }

        return pending;
    }

    /**
     * Step 2 of registration: check the OTP and only then persist the user.
     * Failed attempts are committed (noRollbackFor) so the attempt counter is
     * not lost when we throw a BusinessException back to the controller.
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public User verifyRegistrationOtp(String email, String otp) {
        String normalizedEmail = normalizeEmail(email);
        PendingRegistration pending = pendingRegistrationRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new BusinessException(
                        "No pending registration found for this email. Please register again."));

        LocalDateTime now = LocalDateTime.now();
        if (now.isAfter(pending.getExpiresAt())) {
            pendingRegistrationRepository.delete(pending);
            deleteStoredFile(pending.getDrivingLicensePath());
            throw new BusinessException("The verification code has expired. Please register again.");
        }

        if (pending.getAttempts() >= maxOtpAttempts) {
            pendingRegistrationRepository.delete(pending);
            deleteStoredFile(pending.getDrivingLicensePath());
            throw new BusinessException("Too many incorrect attempts. Please register again.");
        }

        if (!passwordEncoder.matches(otp, pending.getOtpHash())) {
            pending.setAttempts(pending.getAttempts() + 1);
            pendingRegistrationRepository.save(pending);
            int remaining = Math.max(maxOtpAttempts - pending.getAttempts(), 0);
            throw new BusinessException(remaining > 0
                    ? "Incorrect verification code. " + remaining + " attempt(s) remaining."
                    : "Too many incorrect attempts. Please register again.");
        }

        if (userRepository.existsByEmail(normalizedEmail)) {
            pendingRegistrationRepository.delete(pending);
            deleteStoredFile(pending.getDrivingLicensePath());
            throw new BusinessException("An account with this email already exists.");
        }

        User user = new User();
        user.setFullName(pending.getFullName());
        user.setEmail(normalizedEmail);
        user.setPhone(pending.getPhone());
        user.setPassword(pending.getPasswordHash());
        user.setRole(Role.USER);
        user.setEmailVerified(true);
        user.setDrivingLicensePath(pending.getDrivingLicensePath());
        user.setDrivingLicenseVerified(false);

        User saved = userRepository.save(user);
        pendingRegistrationRepository.delete(pending);
        return saved;
    }

    /**
     * Sends a fresh OTP for an existing pending registration (respects the
     * resend cooldown).
     */
    public void resendRegistrationOtp(String email) {
        String normalizedEmail = normalizeEmail(email);
        PendingRegistration pending = pendingRegistrationRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new BusinessException(
                        "No pending registration found for this email. Please register again."));

        LocalDateTime now = LocalDateTime.now();
        long secondsSinceLastSend = Duration.between(pending.getLastSentAt(), now).getSeconds();
        if (secondsSinceLastSend < resendCooldownSeconds) {
            long wait = Math.max(resendCooldownSeconds - secondsSinceLastSend, 1);
            throw new BusinessException(
                    "Please wait " + wait + " seconds before requesting a new verification code.");
        }

        String otp = generateOtp();
        pending.setOtpHash(passwordEncoder.encode(otp));
        pending.setExpiresAt(now.plusMinutes(otpExpiryMinutes));
        pending.setAttempts(0);
        pending.setLastSentAt(now);
        pendingRegistrationRepository.save(pending);

        emailService.sendOtpEmail(normalizedEmail, pending.getFullName(), otp, otpExpiryMinutes);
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

    /** Completes registration after the email-verification challenge succeeds. */
    public User register(RegistrationDto dto, MultipartFile drivingLicense) throws IOException {
        validateRegistration(dto);
        String email = normalizeEmail(dto.getEmail());

        if (userRepository.existsByEmail(email)) {
            throw new BusinessException("Account already exists. Please login.");
        }
        emailVerificationService.consumeVerifiedEmail(email);

        User user = new User();
        user.setFullName(dto.getFullName() == null ? "" : dto.getFullName().trim());
        user.setEmail(email);
        user.setEmailVerified(true);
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

    private void validateRegistration(RegistrationDto dto) {
        if (dto == null || isBlank(dto.getEmail()) || isBlank(dto.getPassword())) {
            throw new BusinessException("Email and password are required.");
        }
        if (!dto.passwordsMatch()) {
            throw new BusinessException("Passwords do not match.");
        }
    }

    private String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private String generateOtp() {
        return String.format("%06d", OTP_RANDOM.nextInt(1_000_000));
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /**
     * Save the driving license file and return the stored path/filename.
     * A null userId is used while the registration is still pending.
     */
    private String saveDrivingLicense(MultipartFile file, Long userId) throws IOException {
        Files.createDirectories(uploadDir);
        String originalFilename = file.getOriginalFilename();
        String extension = "";
        if (originalFilename != null && originalFilename.contains(".")) {
            extension = originalFilename.substring(originalFilename.lastIndexOf('.'));
        }
        String prefix = userId == null ? "dl_pending" : "dl_" + userId;
        String filename = prefix + "_" + System.currentTimeMillis() + extension;
        Path targetPath = uploadDir.resolve(filename);
        Files.copy(file.getInputStream(), targetPath);
        return filename;
    }

    private void deleteStoredFile(String filename) {
        if (filename == null || filename.isBlank()) {
            return;
        }
        try {
            Files.deleteIfExists(uploadDir.resolve(filename));
        } catch (IOException ignored) {
            // A stale upload is not worth failing the registration for.
        }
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
        return toProfile(user);
    }

    public UserProfileDto toProfile(User user) {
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
