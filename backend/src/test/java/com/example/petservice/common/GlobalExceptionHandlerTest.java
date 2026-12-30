package com.example.petservice.common;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;

class GlobalExceptionHandlerTest {
  private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

  @Test
  void mapsPetExclusionConstraintToDuplicatePetSlot() {
    assertConflict("ex_bookings_pet_time", "DUPLICATE_PET_SLOT");
  }

  @Test
  void mapsServiceExclusionConstraintToDuplicateServiceSlot() {
    assertConflict("ex_bookings_service_time", "DUPLICATE_SERVICE_SLOT");
  }

  @Test
  void mapsStaffExclusionConstraintToDuplicateStaffSlot() {
    assertConflict("ex_bookings_staff_time", "DUPLICATE_STAFF_SLOT");
  }

  @Test
  void mapsLegacyUniqueIndexesToDuplicateSlotErrors() {
    assertConflict("ux_bookings_pet_scheduled_active", "DUPLICATE_PET_SLOT");
    assertConflict("ux_bookings_service_scheduled_active", "DUPLICATE_SERVICE_SLOT");
    assertConflict("ux_bookings_staff_scheduled_active", "DUPLICATE_STAFF_SLOT");
  }

  @Test
  void keepsGenericConflictForUnrelatedIntegrityErrors() {
    assertConflict("some_other_constraint", "DATA_INTEGRITY_CONFLICT");
  }

  private void assertConflict(String constraintName, String expectedCode) {
    DataIntegrityViolationException exception = new DataIntegrityViolationException(
        "could not execute statement",
        new SQLException("ERROR: conflicting key value violates exclusion constraint \"" + constraintName + "\"")
    );

    ResponseEntity<ApiError> response = handler.handleDataIntegrity(exception);

    assertEquals(409, response.getStatusCode().value());
    assertEquals(expectedCode, response.getBody().code());
  }
}
