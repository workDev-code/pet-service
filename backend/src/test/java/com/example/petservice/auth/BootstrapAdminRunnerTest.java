package com.example.petservice.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.petservice.user.Role;
import com.example.petservice.user.User;
import com.example.petservice.user.UserRepository;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class BootstrapAdminRunnerTest {
  @Mock
  private UserRepository users;

  @Mock
  private PasswordEncoder passwordEncoder;

  @Test
  void createsFirstAdminFromEnvironmentValues() {
    when(users.findByRole(Role.ADMIN)).thenReturn(List.of());
    when(users.existsByEmail("owner@example.com")).thenReturn(false);
    when(passwordEncoder.encode("StrongPassword123!")).thenReturn("encoded");
    BootstrapAdminRunner runner = new BootstrapAdminRunner(
        users,
        passwordEncoder,
        "Owner@Example.com",
        "StrongPassword123!"
    );

    runner.run(null);

    ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
    verify(users).save(captor.capture());
    assertEquals("owner@example.com", captor.getValue().getEmail());
    assertEquals("encoded", captor.getValue().getPasswordHash());
    assertEquals(Role.ADMIN, captor.getValue().getRole());
  }

  @Test
  void skipsWhenAnAdminAlreadyExists() {
    when(users.findByRole(Role.ADMIN)).thenReturn(List.of(new User()));
    BootstrapAdminRunner runner = new BootstrapAdminRunner(users, passwordEncoder, "", "");

    runner.run(null);

    verify(users, never()).save(any());
  }

  @Test
  void failsWhenProductionHasNoAdminAndNoBootstrapCredentials() {
    when(users.findByRole(Role.ADMIN)).thenReturn(List.of());
    BootstrapAdminRunner runner = new BootstrapAdminRunner(users, passwordEncoder, "", "");

    assertThrows(IllegalStateException.class, () -> runner.run(null));
    verify(users, never()).save(any());
  }

  @Test
  void rejectsWeakBootstrapPassword() {
    when(users.findByRole(Role.ADMIN)).thenReturn(List.of());
    BootstrapAdminRunner runner = new BootstrapAdminRunner(users, passwordEncoder, "owner@example.com", "short");

    assertThrows(IllegalStateException.class, () -> runner.run(null));
    verify(users, never()).save(any());
  }
}
