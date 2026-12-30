package com.example.petservice.booking;

import com.example.petservice.pet.Pet;
import com.example.petservice.servicecatalog.ServiceCatalog;
import com.example.petservice.user.User;
import java.time.OffsetDateTime;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
class RollbackProbe {
  private final BookingRepository bookings;

  RollbackProbe(BookingRepository bookings) {
    this.bookings = bookings;
  }

  @Transactional
  void saveAndFlushThenFail(
      User customer,
      Pet pet,
      ServiceCatalog service,
      OffsetDateTime scheduledAt
  ) {
    Booking booking = new Booking();
    booking.setCustomer(customer);
    booking.setPet(pet);
    booking.setService(service);
    booking.setScheduledAt(scheduledAt);
    booking.setScheduledEndAt(scheduledAt.plusMinutes(service.getDurationMinutes()));
    booking.setDurationMinutes(service.getDurationMinutes());
    booking.setAddress("123 Paw Street");
    booking.setNotes("Rollback probe");
    booking.setStatus(BookingStatus.PENDING);
    booking.setPrice(service.getPrice());
    booking.setDeletedAt(null);

    bookings.saveAndFlush(booking);
    throw new RuntimeException("boom after saveAndFlush");
  }
}
