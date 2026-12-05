package com.rentaly.security;

import com.rentaly.entity.Role;
import com.rentaly.entity.User;
import com.rentaly.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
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
    void anonymousUser_isRedirectedToLogin_forAdminArea() throws Exception {
        mockMvc.perform(get("/admin/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    @WithMockUser(roles = "USER")
    void customer_isForbiddenFromAdminArea() throws Exception {
        mockMvc.perform(get("/admin/dashboard"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void admin_canOpenAdminDashboard() throws Exception {
        mockMvc.perform(get("/admin/dashboard"))
                .andExpect(status().isOk());
    }

    @Test
    void adminLogin_redirectsToAdminDashboard() throws Exception {
        mockMvc.perform(post("/login").with(csrf())
                        .param("email", "admin@rentaly.com")
                        .param("password", "Admin@123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/dashboard"));
    }

    @Test
    void wrongPassword_isRejected() throws Exception {
        mockMvc.perform(post("/login").with(csrf())
                        .param("email", "admin@rentaly.com")
                        .param("password", "wrong-password"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error=true"));
    }

    @Test
    void registration_createsCustomerWithEncodedPassword() throws Exception {
        String email = "newcustomer@example.com";

        mockMvc.perform(post("/register").with(csrf())
                        .param("fullName", "New Customer")
                        .param("email", email)
                        .param("phone", "9876543210")
                        .param("password", "Customer@123")
                        .param("confirmPassword", "Customer@123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        assertTrue(userRepository.existsByEmail(email));
        User saved = userRepository.findByEmail(email).orElseThrow();
        assertEquals(Role.USER, saved.getRole());
        assertTrue(passwordEncoder.matches("Customer@123", saved.getPassword()));
    }

    @Test
    void customerLogin_redirectsToUserDashboard() throws Exception {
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

        mockMvc.perform(post("/login").with(csrf())
                        .param("email", email)
                        .param("password", "Customer@123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/user/dashboard"));
    }
}
