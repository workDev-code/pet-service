package com.example.petservice.auth;

import com.example.petservice.user.User;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public class AuthUserDetails implements UserDetails {
  private final User user;

  public AuthUserDetails(User user) {
    this.user = user;
  }

  public User user() {
    return user;
  }

  public CurrentUser currentUser() {
    return new CurrentUser(user.getId(), user.getEmail(), user.getRole());
  }

  @Override
  public Collection<? extends GrantedAuthority> getAuthorities() {
    return List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()));
  }

  @Override
  public String getPassword() {
    return user.getPasswordHash();
  }

  @Override
  public String getUsername() {
    return user.getEmail();
  }

  @Override
  public boolean isEnabled() {
    return user.getDeletedAt() == null && user.isEmailVerified();
  }
}
