package com.example.petservice.pet;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.petservice.auth.CurrentUser;
import com.example.petservice.booking.BookingRepository;
import com.example.petservice.common.ForbiddenException;
import com.example.petservice.pet.PetDtos.CreatePetRequest;
import com.example.petservice.user.Role;
import com.example.petservice.user.User;
import com.example.petservice.user.UserRepository;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PetServiceAccessTest {
  @Mock
  private PetRepository pets;

  @Mock
  private UserRepository users;

  @Mock
  private BookingRepository bookings;

  @Mock
  private PetMapper mapper;

  @Mock
  private PetPhotoStorageService photoStorage;

  @Test
  void customerCannotDeleteAnotherCustomersPet() {
    PetService service = new PetService(pets, users, bookings, mapper, photoStorage);
    Pet pet = new Pet();
    pet.setId(10L);
    User owner = new User();
    owner.setId(2L);
    pet.setOwner(owner);
    when(pets.findById(10L)).thenReturn(Optional.of(pet));

    assertThrows(
        ForbiddenException.class,
        () -> service.delete(new CurrentUser(1L, "customer@example.com", Role.CUSTOMER), 10L)
    );

    verify(pets, never()).delete(pet);
    verify(pets, never()).hardDeleteByIdWithoutBookings(10L);
  }

  @Test
  void staffCannotCreatePet() {
    PetService service = new PetService(pets, users, bookings, mapper, photoStorage);

    assertThrows(
        ForbiddenException.class,
        () -> service.create(
            new CurrentUser(2L, "staff@example.com", Role.STAFF),
            new CreatePetRequest("Mochi", "Dog", "Poodle", new BigDecimal("6.40"), null)
        )
    );

    verify(pets, never()).save(org.mockito.ArgumentMatchers.any());
  }
}
