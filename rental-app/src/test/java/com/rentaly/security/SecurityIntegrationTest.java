package com.rentaly.security;

import com.rentaly.auth.entity.Role;
import com.rentaly.auth.entity.User;
import com.rentaly.auth.repository.UserRepository;
import com.rentaly.auth.service.EmailDomainValidator;
import jakarta.mail.Address;
import jakarta.mail.SendFailedException;
import jakarta.mail.internet.InternetAddress;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.MockMvc;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockBean
    private JavaMailSender mailSender;

    @MockBean
    private EmailDomainValidator emailDomainValidator;

    @BeforeEach
    void allowEmailDomainsByDefault() {
        when(emailDomainValidator.validate(any(String.class)))
                .thenReturn(EmailDomainValidator.Result.MAIL_ROUTE_FOUND);
    }

    @Test
    void anonymous_cannotAccessAdminApi() throws Exception {
        mockMvc.perform(get("/api/admin/dashboard"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "USER")
    void customer_isForbiddenFromAdminApi() throws Exception {
        mockMvc.perform(get("/api/admin/dashboard"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void admin_canAccessAdminDashboardApi() throws Exception {
        mockMvc.perform(get("/api/admin/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCars").exists());
    }

    @Test
    void publicCarsEndpoint_isAccessibleWithoutLogin() throws Exception {
        mockMvc.perform(get("/api/cars"))
                .andExpect(status().isOk());
    }

    @Test
    void adminLogin_keepsSessionForProtectedDashboard() throws Exception {
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("email", "admin@rentaly.com")
                        .param("password", "Admin@123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Logged in."))
                .andExpect(jsonPath("$.user.email").value("admin@rentaly.com"))
                .andExpect(jsonPath("$.user.role").value("ADMIN"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertNotNull(session);
        mockMvc.perform(get("/api/admin/dashboard").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCars").exists());
    }

    @Test
    void wrongPassword_isRejectedWithUnauthorized() throws Exception {
        mockMvc.perform(post("/api/auth/login").with(csrf())
                        .param("email", "admin@rentaly.com")
                        .param("password", "wrong-password"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void emailAlreadyRegistered_getsLoginGuidance() throws Exception {
        mockMvc.perform(post("/api/auth/email-verification/send").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"admin@rentaly.com\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(
                        "Account already exists. Please login."));
    }

    @Test
    void emailDeliveryFailure_returnsConfigurationMessage() throws Exception {
        doThrow(new MailSendException("SMTP unavailable"))
                .when(mailSender).send(any(SimpleMailMessage.class));

        mockMvc.perform(post("/api/auth/email-verification/send").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"delivery-failure@example.com\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value(
                        "Could not send the verification email. Set SMTP_USERNAME to your Gmail address and "
                                + "SMTP_PASSWORD to its Google App Password in rental-app/.env."));
    }

    @Test
    void gmailAuthenticationFailure_returnsSpecificGuidance() throws Exception {
        doThrow(new MailAuthenticationException("Authentication failed", new Exception("535 5.7.8")))
                .when(mailSender).send(any(SimpleMailMessage.class));

        mockMvc.perform(post("/api/auth/email-verification/send").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"gmail-auth-failure@example.com\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value(
                        "Gmail rejected SMTP authentication (535 5.7.8). Use a current Google App Password "
                                + "generated for the exact SMTP_USERNAME account, without spaces, then recreate "
                                + "the backend container."));
    }

    @Test
    void rejectedRecipient_reportsNonexistentEmail() throws Exception {
        String email = "unknown-mailbox@example.com";
        SendFailedException rejectedAddress = new SendFailedException(
                "Recipient rejected",
                null,
                null,
                null,
                new Address[]{new InternetAddress(email)}
        );
        doThrow(new MailSendException("Recipient rejected", rejectedAddress))
                .when(mailSender).send(any(SimpleMailMessage.class));

        mockMvc.perform(post("/api/auth/email-verification/send").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Email address does not exist."));
    }

    @Test
    void nonexistentDomain_isRejectedBeforeSendingOtp() throws Exception {
        when(emailDomainValidator.validate("nonexistent.invalid"))
                .thenReturn(EmailDomainValidator.Result.DOMAIN_NOT_FOUND);

        mockMvc.perform(post("/api/auth/email-verification/send").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"person@nonexistent.invalid\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Email address does not exist."));

        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void inconclusiveDomainCheck_stillRequiresOtpBySendingRealCode() throws Exception {
        when(emailDomainValidator.validate("unknown-dns.example"))
                .thenReturn(EmailDomainValidator.Result.INCONCLUSIVE);

        mockMvc.perform(post("/api/auth/email-verification/send").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"person@unknown-dns.example\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(
                        "Mail server accepted the verification request. Enter the code to confirm inbox access."));

        verify(mailSender).send(any(SimpleMailMessage.class));
    }

    @Test
    void registration_createsCustomerWithEncodedPassword() throws Exception {
        String email = "newcustomer@example.com";
        String body = """
                {
                  "fullName": "New Customer",
                  "email": "%s",
                  "phone": "9876543210",
                  "password": "Customer@123",
                  "confirmPassword": "Customer@123"
                }
                """.formatted(email);

        mockMvc.perform(post("/api/auth/register").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
        assertFalse(userRepository.existsByEmail(email));

        mockMvc.perform(post("/api/auth/email-verification/send").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isOk());

        ArgumentCaptor<SimpleMailMessage> mailCaptor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mailCaptor.capture());
        Matcher codeMatcher = Pattern.compile("code is (\\d{6})\\.")
                .matcher(mailCaptor.getValue().getText());
        assertTrue(codeMatcher.find());
        assertTrue(mailCaptor.getValue().getText().contains("expires in 5 minutes"));
        String code = codeMatcher.group(1);

        mockMvc.perform(post("/api/auth/email-verification/verify").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"code\":\"" + code + "\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/register").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());

        assertTrue(userRepository.existsByEmail(email));
        User saved = userRepository.findByEmail(email).orElseThrow();
        assertEquals(Role.USER, saved.getRole());
        assertTrue(saved.isEmailVerified());
        assertTrue(passwordEncoder.matches("Customer@123", saved.getPassword()));
    }

    @Test
    void customerLogin_returnsUserRole() throws Exception {
        String email = "customer2@example.com";
        if (!userRepository.existsByEmail(email)) {
            User user = new User();
            user.setFullName("Customer Two");
            user.setEmail(email);
            user.setPhone("9876543211");
            user.setPassword(passwordEncoder.encode("Customer@123"));
            user.setRole(Role.USER);
            user.setEmailVerified(true);
            userRepository.save(user);
        }

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login").with(csrf())
                        .param("email", email)
                        .param("password", "Customer@123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("USER"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertNotNull(session);
        mockMvc.perform(get("/api/bookings").session(session))
                .andExpect(status().isOk());
    }

    @Test
    void unverifiedAccountCannotLogin() throws Exception {
        String email = "unverified@example.com";
        if (!userRepository.existsByEmail(email)) {
            User user = new User();
            user.setFullName("Unverified Customer");
            user.setEmail(email);
            user.setPhone("9876543212");
            user.setPassword(passwordEncoder.encode("Customer@123"));
            user.setRole(Role.USER);
            user.setEmailVerified(false);
            userRepository.save(user);
        }

        mockMvc.perform(post("/api/auth/login").with(csrf())
                        .param("email", email)
                        .param("password", "Customer@123"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(
                        "Email verification is required before you can sign in."));
    }

    @Test
    void unauthenticatedCurrentUser_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/auth/user"))
                .andExpect(status().isUnauthorized());
    }
}
