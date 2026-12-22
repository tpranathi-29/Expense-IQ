package com.example.expense_tracker.controller;

import com.example.expense_tracker.jwt.JwtUtil;
import com.example.expense_tracker.model.User;
import com.example.expense_tracker.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AuthControllerMockMvcTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtUtil jwtUtil;

    @InjectMocks
    private AuthController authController;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(authController).build();
    }

    @Test
    void registerCreatesUserWithNormalizedEmailAndEncodedPassword() throws Exception {
        when(userRepository.findByEmail("jane@example.com"))
                .thenReturn(Optional.empty());
        when(passwordEncoder.encode("password123"))
                .thenReturn("encoded-password");

        mockMvc.perform(post("/auth/register")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Jane Doe",
                                  "email": "Jane@Example.com",
                                  "password": "password123"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(content().string("User registered successfully!"));

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        assertEquals("jane@example.com", userCaptor.getValue().getEmail());
        assertEquals("encoded-password", userCaptor.getValue().getPassword());
    }

    @Test
    void loginReturnsGeneratedJwtForValidCredentials() throws Exception {
        User user = new User();
        user.setEmail("jane@example.com");
        user.setPassword("encoded-password");
        when(userRepository.findByEmail("jane@example.com"))
                .thenReturn(Optional.of(user));
        when(passwordEncoder.matches("password123", "encoded-password"))
                .thenReturn(true);
        when(jwtUtil.generateToken("jane@example.com"))
                .thenReturn("test.jwt.token");
        when(jwtUtil.generateRefreshToken("jane@example.com"))
                .thenReturn("test.refresh.token");

        mockMvc.perform(post("/auth/login")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "Jane@Example.com",
                                  "password": "password123"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(content().contentType(APPLICATION_JSON))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .jsonPath("$.token").value("test.jwt.token"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .jsonPath("$.refreshToken").value("test.refresh.token"));

        verify(jwtUtil).generateToken("jane@example.com");
        verify(jwtUtil).generateRefreshToken("jane@example.com");
    }

    @Test
    void refreshReturnsANewTokenPairForAValidRefreshToken() throws Exception {
        when(jwtUtil.validateRefreshToken("test.refresh.token")).thenReturn(true);
        when(jwtUtil.extractEmail("test.refresh.token")).thenReturn("jane@example.com");
        User user = new User();
        user.setEmail("jane@example.com");
        when(userRepository.findByEmail("jane@example.com"))
                .thenReturn(Optional.of(user));
        when(jwtUtil.generateToken("jane@example.com")).thenReturn("new.access.token");
        when(jwtUtil.generateRefreshToken("jane@example.com")).thenReturn("new.refresh.token");

        mockMvc.perform(post("/auth/refresh")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"refreshToken":"test.refresh.token"}
                                """))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .jsonPath("$.token").value("new.access.token"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .jsonPath("$.refreshToken").value("new.refresh.token"));
    }
}
