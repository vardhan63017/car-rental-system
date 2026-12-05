package com.rentaly.security;

import com.rentaly.entity.Role;
import com.rentaly.entity.User;
import com.rentaly.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
    void adminLogin_returnsJsonWithAdminRole() throws Exception {
        mockMvc.perform(post("/api/auth/login").with(csrf())
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .param("email", "admin@rentaly.com")
                        .param("password", "Admin@123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Logged in."))
                .andExpect(jsonPath("$.user.email").value("admin@rentaly.com"))
                .andExpect(jsonPath("$.user.role").value("ADMIN"));
    }

    @Test
    void wrongPassword_isRejectedWithUnauthorized() throws Exception {
        mockMvc.perform(post("/api/auth/login").with(csrf())
                        .param("email", "admin@rentaly.com")
                        .param("password", "wrong-password"))
                .andExpect(status().isUnauthorized());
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
                .andExpect(status().isCreated());

        assertTrue(userRepository.existsByEmail(email));
        User saved = userRepository.findByEmail(email).orElseThrow();
        assertEquals(Role.USER, saved.getRole());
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
            userRepository.save(user);
        }

        mockMvc.perform(post("/api/auth/login").with(csrf())
                        .param("email", email)
                        .param("password", "Customer@123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("USER"));
    }

    @Test
    void unauthenticatedCurrentUser_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/auth/user"))
                .andExpect(status().isUnauthorized());
    }
}
