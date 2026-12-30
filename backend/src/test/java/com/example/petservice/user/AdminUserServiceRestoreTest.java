package com.example.petservice.user;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.petservice.booking.BookingRepository;
import com.example.petservice.common.NotFoundException;
import com.example.petservice.common.PageResponse;
import com.example.petservice.user.AdminUserDtos.AdminUserResponse;
import com.example.petservice.user.AdminUserDtos.DeletedAdminUserResponse;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AdminUserServiceRestoreTest {
  @Mock
  private UserRepository users;

  @Mock
  private BookingRepository bookings;

  @Mock
  private PasswordEncoder passwordEncoder;

  @Mock
  private JdbcTemplate jdbcTemplate;

  @Test
  void listDeletedQueriesDeletedManagedUsersWithLimitAndOffset() {
    AdminUserService service = new AdminUserService(users, bookings, passwordEncoder, jdbcTemplate);
    when(jdbcTemplate.queryForObject(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.eq(Long.class)))
        .thenReturn(12L);
    when(jdbcTemplate.query(
        org.mockito.ArgumentMatchers.anyString(),
        org.mockito.ArgumentMatchers.<RowMapper<DeletedAdminUserResponse>>any(),
        org.mockito.ArgumentMatchers.eq(5),
        org.mockito.ArgumentMatchers.eq(5L)
    )).thenReturn(List.of(new DeletedAdminUserResponse(
        7L,
        "Deleted Customer",
        "deleted.customer@example.com",
        Role.CUSTOMER,
        OffsetDateTime.now().minusDays(2),
        OffsetDateTime.now().minusDays(1),
        OffsetDateTime.now()
    )));

    PageResponse<DeletedAdminUserResponse> result = service.listDeleted(1, 5);

    assertEquals(1, result.content().size());
    assertEquals(7L, result.content().getFirst().id());
    assertEquals(Role.CUSTOMER, result.content().getFirst().role());
    assertEquals(1, result.page());
    assertEquals(5, result.size());
    assertEquals(12, result.totalElements());
    assertEquals(3, result.totalPages());
  }

  @Test
  void listFiltersByRoleAndUsesNewestFirstPaging() {
    AdminUserService service = new AdminUserService(users, bookings, passwordEncoder, jdbcTemplate);
    User staff = new User();
    staff.setId(3L);
    staff.setFullName("Staff Member");
    staff.setEmail("staff@example.com");
    staff.setRole(Role.STAFF);
    staff.setCreatedAt(OffsetDateTime.now());
    when(users.findByRole(org.mockito.ArgumentMatchers.eq(Role.STAFF), org.mockito.ArgumentMatchers.any(Pageable.class)))
        .thenReturn(new PageImpl<>(List.of(staff), PageRequest.of(0, 10), 1));

    PageResponse<AdminUserResponse> result = service.list(Role.STAFF, 0, 10);

    assertEquals(1, result.content().size());
    assertEquals("staff@example.com", result.content().getFirst().email());
    assertEquals(1, result.totalElements());

    ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
    verify(users).findByRole(org.mockito.ArgumentMatchers.eq(Role.STAFF), captor.capture());
    assertEquals(0, captor.getValue().getPageNumber());
    assertEquals(10, captor.getValue().getPageSize());
    assertEquals("createdAt: DESC,id: DESC", captor.getValue().getSort().toString());
  }

  @Test
  void restoreClearsDeletedFlagThroughRepository() {
    AdminUserService service = new AdminUserService(users, bookings, passwordEncoder, jdbcTemplate);
    when(users.restoreManagedUserById(7L)).thenReturn(1);

    service.restore(7L);

    verify(users).restoreManagedUserById(7L);
  }

  @Test
  void restoreReturnsNotFoundWhenNoDeletedManagedUserMatches() {
    AdminUserService service = new AdminUserService(users, bookings, passwordEncoder, jdbcTemplate);
    when(users.restoreManagedUserById(999L)).thenReturn(0);

    assertThrows(NotFoundException.class, () -> service.restore(999L));
  }

}
