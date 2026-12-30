package com.example.petservice.booking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.petservice.auth.CurrentUser;
import com.example.petservice.booking.BookingDtos.BookingResponse;
import com.example.petservice.booking.BookingDtos.BookingStatsResponse;
import com.example.petservice.common.PageResponse;
import com.example.petservice.pet.Pet;
import com.example.petservice.servicecatalog.ServiceCatalog;
import com.example.petservice.user.Role;
import com.example.petservice.user.User;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

@ExtendWith(MockitoExtension.class)
class BookingQueryServiceTest {
  @Mock
  private BookingRepository bookings;

  private BookingQueryService service;

  @BeforeEach
  void setUp() {
    service = new BookingQueryService(bookings, new BookingMapper());
  }

  @Test
  void listClampsNegativePageAndOversizedPageSize() {
    when(bookings.searchNewest(any(), any(), any(), any(Pageable.class))).thenReturn(emptyPage());

    service.list(new CurrentUser(1L, "a@example.com", Role.CUSTOMER), null, BookingSort.NEWEST, -3, 500);

    ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
    verify(bookings).searchNewest(eq(1L), eq(null), eq(null), captor.capture());
    assertEquals(0, captor.getValue().getPageNumber());
    assertEquals(100, captor.getValue().getPageSize());
  }

  @Test
  void listClampsNonPositivePageSizeToOne() {
    when(bookings.searchNewest(any(), any(), any(), any(Pageable.class))).thenReturn(emptyPage());

    service.list(new CurrentUser(1L, "a@example.com", Role.ADMIN), null, BookingSort.NEWEST, 2, 0);

    ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
    verify(bookings).searchNewest(eq(null), eq(null), eq(null), captor.capture());
    assertEquals(2, captor.getValue().getPageNumber());
    assertEquals(1, captor.getValue().getPageSize());
  }

  @Test
  void listScopesCustomerBookingsToTheCurrentUser() {
    when(bookings.searchNewest(any(), any(), any(), any(Pageable.class))).thenReturn(emptyPage());

    service.list(new CurrentUser(7L, "customer@example.com", Role.CUSTOMER), null, BookingSort.NEWEST, 0, 10);

    verify(bookings).searchNewest(eq(7L), eq(null), eq(null), any(Pageable.class));
  }

  @Test
  void listScopesStaffBookingsToAssignedStaff() {
    when(bookings.searchNewest(any(), any(), any(), any(Pageable.class))).thenReturn(emptyPage());

    service.list(new CurrentUser(9L, "staff@example.com", Role.STAFF), null, BookingSort.NEWEST, 0, 10);

    verify(bookings).searchNewest(eq(null), eq(9L), eq(null), any(Pageable.class));
  }

  @Test
  void listUsesStatusQueryWhenSortingByStatus() {
    when(bookings.searchByStatus(any(), any(), any(), any(Pageable.class))).thenReturn(emptyPage());

    service.list(new CurrentUser(1L, "admin@example.com", Role.ADMIN), BookingStatus.PENDING, BookingSort.STATUS, 0, 10);

    verify(bookings).searchByStatus(eq(null), eq(null), eq(BookingStatus.PENDING), any(Pageable.class));
  }

  @Test
  void listReturnsPageMetadataAndMappedContent() {
    Booking booking = sampleBooking(42L);
    Pageable pageable = PageRequest.of(1, 2);
    when(bookings.searchNewest(any(), any(), any(), any(Pageable.class)))
        .thenReturn(new PageImpl<>(List.of(booking), pageable, 5));

    PageResponse<BookingResponse> result =
        service.list(new CurrentUser(1L, "a@example.com", Role.CUSTOMER), null, BookingSort.NEWEST, 1, 2);

    assertEquals(1, result.page());
    assertEquals(2, result.size());
    assertEquals(5, result.totalElements());
    assertEquals(3, result.totalPages());
    assertEquals(1, result.content().size());
    assertEquals(42L, result.content().getFirst().id());
    assertEquals("Mochi", result.content().getFirst().pet().name());
    assertEquals(BookingStatus.PENDING, result.content().getFirst().status());
  }

  @Test
  void statsAggregatesCountsByStatusForVisibleScope() {
    when(bookings.countByStatus(eq(null), eq(9L))).thenReturn(List.of(
        new Object[] {BookingStatus.PENDING, 2L},
        new Object[] {BookingStatus.ASSIGNED, 3L},
        new Object[] {BookingStatus.COMPLETED, 4L},
        new Object[] {BookingStatus.CANCELLED, 1L}
    ));

    BookingStatsResponse stats = service.stats(new CurrentUser(9L, "staff@example.com", Role.STAFF));

    assertEquals(10, stats.total());
    assertEquals(2, stats.pending());
    assertEquals(3, stats.assigned());
    assertEquals(4, stats.completed());
    assertEquals(1, stats.cancelled());
  }

  @Test
  void statsDefaultsMissingStatusesToZero() {
    when(bookings.countByStatus(eq(null), eq(null))).thenReturn(List.of());

    BookingStatsResponse stats = service.stats(new CurrentUser(1L, "admin@example.com", Role.ADMIN));

    assertEquals(0, stats.total());
    assertEquals(0, stats.pending());
    assertEquals(0, stats.assigned());
    assertEquals(0, stats.completed());
    assertEquals(0, stats.cancelled());
  }

  @Test
  void bookingSortAcceptsCaseInsensitiveValuesAndDefaultsToNewest() {
    assertEquals(BookingSort.NEWEST, BookingSort.from(null));
    assertEquals(BookingSort.NEWEST, BookingSort.from(" "));
    assertEquals(BookingSort.NEWEST, BookingSort.from("newest"));
    assertEquals(BookingSort.STATUS, BookingSort.from("STATUS"));
  }

  @Test
  void bookingSortRejectsUnknownValues() {
    com.example.petservice.common.BadRequestException ex = org.junit.jupiter.api.Assertions.assertThrows(
        com.example.petservice.common.BadRequestException.class,
        () -> BookingSort.from("oldest")
    );
    assertEquals("Unsupported booking sort: oldest", ex.getMessage());
  }

  private PageImpl<Booking> emptyPage() {
    return new PageImpl<>(List.of(), PageRequest.of(0, 10), 0);
  }

  private Booking sampleBooking(Long id) {
    User customer = new User();
    customer.setId(1L);
    customer.setFullName("Customer");
    customer.setEmail("customer@example.com");

    Pet pet = new Pet();
    pet.setId(3L);
    pet.setName("Mochi");
    pet.setSpecies("Dog");
    pet.setBreed("Poodle");

    ServiceCatalog serviceCatalog = new ServiceCatalog();
    serviceCatalog.setId(4L);
    serviceCatalog.setName("Grooming");
    serviceCatalog.setPrice(new BigDecimal("50.00"));
    serviceCatalog.setDurationMinutes(60);

    Booking booking = new Booking();
    booking.setId(id);
    booking.setCustomer(customer);
    booking.setPet(pet);
    booking.setService(serviceCatalog);
    booking.setScheduledAt(OffsetDateTime.now().plusDays(1));
    booking.setAddress("123 Paw Street");
    booking.setStatus(BookingStatus.PENDING);
    booking.setPrice(new BigDecimal("50.00"));
    booking.setCreatedAt(OffsetDateTime.now());
    booking.setUpdatedAt(OffsetDateTime.now());
    return booking;
  }
}
