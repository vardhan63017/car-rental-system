package com.rentaly.auth.service;

import com.rentaly.auth.entity.EmailVerification;
import com.rentaly.auth.repository.EmailVerificationRepository;
import com.rentaly.auth.repository.UserRepository;
import com.rentaly.shared.exception.BusinessException;
import com.rentaly.shared.exception.EmailDeliveryException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.mail.Address;
import jakarta.mail.SendFailedException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class EmailVerificationService {

    private final EmailVerificationRepository verificationRepository;
    private final UserRepository userRepository;
    private final EmailDomainValidator emailDomainValidator;
    private final PasswordEncoder passwordEncoder;
    private final JavaMailSender mailSender;
    private final String fromAddress;
    private final Duration codeLifetime;
    private final Duration resendDelay;
    private final int maxAttempts;
    private final SecureRandom secureRandom = new SecureRandom();

    public EmailVerificationService(
            EmailVerificationRepository verificationRepository,
            UserRepository userRepository,
            EmailDomainValidator emailDomainValidator,
            PasswordEncoder passwordEncoder,
            JavaMailSender mailSender,
            @Value("${rentaly.email.from:no-reply@rentaly.com}") String fromAddress,
            @Value("${rentaly.otp.expiry-minutes:5}") int expiryMinutes,
            @Value("${rentaly.otp.resend-cooldown-seconds:60}") int resendCooldownSeconds,
            @Value("${rentaly.otp.max-attempts:5}") int maxAttempts
    ) {
        this.verificationRepository = verificationRepository;
        this.userRepository = userRepository;
        this.emailDomainValidator = emailDomainValidator;
        this.passwordEncoder = passwordEncoder;
        this.mailSender = mailSender;
        this.fromAddress = fromAddress;
        this.codeLifetime = Duration.ofMinutes(expiryMinutes);
        this.resendDelay = Duration.ofSeconds(resendCooldownSeconds);
        this.maxAttempts = maxAttempts;
    }

    @Transactional(noRollbackFor = BusinessException.class)
    public void sendCode(String requestedEmail) {
        String email = normalize(requestedEmail);
        if (userRepository.existsByEmail(email)) {
            throw new BusinessException("Account already exists. Please login.");
        }

        String domain = email.substring(email.lastIndexOf('@') + 1);
        if (emailDomainValidator.validate(domain) == EmailDomainValidator.Result.DOMAIN_NOT_FOUND) {
            verificationRepository.deleteByEmail(email);
            throw new BusinessException("Email address does not exist.");
        }

        Instant now = Instant.now();
        EmailVerification verification = verificationRepository.findByEmail(email).orElse(null);
        if (verification != null && verification.getSentAt().plus(resendDelay).isAfter(now)) {
            throw new BusinessException("Please wait before requesting another verification code.");
        }

        String code = String.format(Locale.ROOT, "%06d", secureRandom.nextInt(1_000_000));
        if (verification == null) {
            verification = new EmailVerification();
            verification.setEmail(email);
        }
        verification.setCodeHash(passwordEncoder.encode(code));
        verification.setSentAt(now);
        verification.setExpiresAt(now.plus(codeLifetime));
        verification.setAttempts(0);
        verification.setVerified(false);
        verificationRepository.save(verification);

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(email);
        message.setSubject("Your Rentaly verification code");
        message.setText("Your Rentaly email verification code is " + code
                + ". It expires in " + codeLifetime.toMinutes()
                + " minutes. If you did not request this, you can ignore this email.");
        try {
            mailSender.send(message);
        } catch (MailException ex) {
            if (isRejectedAddress(ex, email)) {
                verificationRepository.delete(verification);
                throw new BusinessException("Email address does not exist.");
            }
            if (ex instanceof MailAuthenticationException) {
                throw new EmailDeliveryException(
                        "Gmail rejected SMTP authentication (535 5.7.8). Use a current Google App Password "
                                + "generated for the exact SMTP_USERNAME account, without spaces, then recreate "
                                + "the backend container.",
                        ex
                );
            }
            throw new EmailDeliveryException(
                    "Could not send the verification email. Set SMTP_USERNAME to your Gmail address and "
                            + "SMTP_PASSWORD to its Google App Password in rental-app/.env.",
                    ex
            );
        }
    }

    private boolean isRejectedAddress(MailException mailException, String email) {
        List<Throwable> failures = new ArrayList<>();
        failures.add(mailException);
        if (mailException instanceof MailSendException sendException
                && sendException.getFailedMessages() != null) {
            failures.addAll(sendException.getFailedMessages().values());
        }

        for (Throwable failure : failures) {
            for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
                if (cause instanceof SendFailedException sendFailure) {
                    Address[] invalidAddresses = sendFailure.getInvalidAddresses();
                    if (invalidAddresses != null) {
                        for (Address invalidAddress : invalidAddresses) {
                            if (email.equalsIgnoreCase(invalidAddress.toString())) {
                                return true;
                            }
                        }
                    }
                }
            }
        }
        return false;
    }

    @Transactional(noRollbackFor = BusinessException.class)
    public void verifyCode(String requestedEmail, String code) {
        String email = normalize(requestedEmail);
        EmailVerification verification = verificationRepository.findByEmail(email)
                .orElseThrow(() -> new BusinessException("Request an email verification code first."));

        if (verification.isVerified()) {
            return;
        }
        if (verification.getExpiresAt().isBefore(Instant.now())) {
            verificationRepository.delete(verification);
            throw new BusinessException("The verification code has expired. Request a new one.");
        }
        if (verification.getAttempts() >= maxAttempts) {
            throw new BusinessException("Too many incorrect codes. Request a new verification code.");
        }
        if (code == null || !passwordEncoder.matches(code, verification.getCodeHash())) {
            verification.setAttempts(verification.getAttempts() + 1);
            verificationRepository.save(verification);
            throw new BusinessException("The verification code is incorrect.");
        }

        verification.setVerified(true);
        verificationRepository.save(verification);
    }

    @Transactional
    public void consumeVerifiedEmail(String requestedEmail) {
        String email = normalize(requestedEmail);
        EmailVerification verification = verificationRepository.findByEmail(email)
                .orElseThrow(() -> new BusinessException("Verify your email before creating an account."));
        if (!verification.isVerified()) {
            throw new BusinessException("Verify your email before creating an account.");
        }
        verificationRepository.delete(verification);
    }

    private String normalize(String email) {
        if (email == null || email.isBlank()) {
            throw new BusinessException("Email is required.");
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
