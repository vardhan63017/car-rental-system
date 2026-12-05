package com.rentaly.service;

import com.rentaly.dto.RegistrationDto;
import com.rentaly.entity.Role;
import com.rentaly.entity.User;
import com.rentaly.exception.BusinessException;
import com.rentaly.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    private RegistrationDto registration(String email) {
        RegistrationDto dto = new RegistrationDto();
        dto.setFullName("John Doe");
        dto.setEmail(email);
        dto.setPhone("9876543210");
        dto.setPassword("Secret@123");
        dto.setConfirmPassword("Secret@123");
        return dto;
    }

    @Test
    void register_encodesPassword_and_assignsUserRole() {
        when(userRepository.existsByEmail("john@example.com")).thenReturn(false);
        when(passwordEncoder.encode("Secret@123")).thenReturn("bcrypt-hash");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User saved = userService.register(registration("John@Example.com"));

        assertEquals("bcrypt-hash", saved.getPassword());
        assertEquals(Role.USER, saved.getRole());
        assertEquals("john@example.com", saved.getEmail());
        assertEquals("John Doe", saved.getFullName());
        verify(userRepository).save(any(User.class));
    }

    @Test
    void register_duplicateEmail_throwsBusinessException() {
        when(userRepository.existsByEmail("john@example.com")).thenReturn(true);

        assertThrows(BusinessException.class,
                () -> userService.register(registration("john@example.com")));

        verify(userRepository, never()).save(any(User.class));
    }
}
