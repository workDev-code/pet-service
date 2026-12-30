package com.example.petservice.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.petservice.auth.AuthDtos.AuthResponse;
import com.example.petservice.auth.AuthDtos.LoginRequest;
import com.example.petservice.auth.AuthDtos.RegisterRequest;
import com.example.petservice.auth.AuthDtos.UserResponse;
import com.example.petservice.common.GlobalExceptionHandler;
import com.example.petservice.common.TooManyRequestsException;
import com.example.petservice.user.Role;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class AuthControllerRegisterTest {
  @Mock
  private AuthService authService;

  @Test
  void clientSuppliedRoleCannotEscalatePublicRegistration() throws Exception {
    when(authService.register(any(RegisterRequest.class))).thenReturn(
        new AuthResponse(
            "token",
            "refresh-token",
            new UserResponse(7L, "New User", "new@example.com", Role.CUSTOMER, true, OffsetDateTime.now())
        )
    );
    MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AuthController(authService)).build();

    mockMvc.perform(post("/api/auth/register")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {
                  "fullName": "New User",
                  "email": "new@example.com",
                  "password": "Password123!",
                  "role": "STAFF"
                }
                """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.user.role").value("CUSTOMER"));

    ArgumentCaptor<RegisterRequest> captor = ArgumentCaptor.forClass(RegisterRequest.class);
    verify(authService).register(captor.capture());
    assertEquals("new@example.com", captor.getValue().email());
  }

  @Test
  void loginReturns429WhenRateLimited() throws Exception {
    when(authService.login(any(LoginRequest.class), anyString()))
        .thenThrow(new TooManyRequestsException("Too many login attempts. Please try again later."));
    MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new AuthController(authService))
        .setControllerAdvice(new GlobalExceptionHandler())
        .build();

    mockMvc.perform(post("/api/auth/login")
            .header("X-Real-IP", "203.0.113.5")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {
                  "email": "user@example.com",
                  "password": "Password123!"
                }
                """))
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"));

    verify(authService).login(any(LoginRequest.class), org.mockito.ArgumentMatchers.eq("203.0.113.5"));
  }
}
