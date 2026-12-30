package com.example.petservice.auth;

import com.example.petservice.user.Role;
import com.example.petservice.user.User;
import com.example.petservice.user.UserRepository;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates the first production admin from environment variables. Production must
 * never rely on demo seed migrations for an administrator account.
 */
@Component
@Profile("prod")
public class BootstrapAdminRunner implements ApplicationRunner {
  private static final Logger log = LoggerFactory.getLogger(BootstrapAdminRunner.class);

  private final UserRepository users;
  private final PasswordEncoder passwordEncoder;
  private final String email;
  private final String password;

  public BootstrapAdminRunner(
      UserRepository users,
      PasswordEncoder passwordEncoder,
      @Value("${app.bootstrap-admin.email:}") String email,
      @Value("${app.bootstrap-admin.password:}") String password
  ) {
    this.users = users;
    this.passwordEncoder = passwordEncoder;
    this.email = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    this.password = password == null ? "" : password;
  }

  @Override
  @Transactional
  public void run(ApplicationArguments args) {
    if (!users.findByRole(Role.ADMIN).isEmpty()) {
      return;
    }
    if (email.isBlank() || password.isBlank()) {
      throw new IllegalStateException(
          "No admin account exists. Set BOOTSTRAP_ADMIN_EMAIL and BOOTSTRAP_ADMIN_PASSWORD for the first production startup."
      );
    }
    if (password.length() < 12) {
      throw new IllegalStateException("BOOTSTRAP_ADMIN_PASSWORD must be at least 12 characters long");
    }
    if (users.existsByEmail(email)) {
      throw new IllegalStateException("Bootstrap admin email already belongs to a non-admin account");
    }

    User admin = new User();
    admin.setFullName("Shop Owner");
    admin.setEmail(email);
    admin.setPasswordHash(passwordEncoder.encode(password));
    admin.setRole(Role.ADMIN);
    users.save(admin);
    log.info("Bootstrapped initial admin account for {}", email);
  }
}
