package com.example.petservice.booking;

import com.example.petservice.pet.Pet;
import com.example.petservice.pet.PetRepository;
import com.example.petservice.servicecatalog.ServiceCatalog;
import com.example.petservice.servicecatalog.ServiceCatalogRepository;
import com.example.petservice.user.Role;
import com.example.petservice.user.User;
import com.example.petservice.user.UserRepository;
import java.math.BigDecimal;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class BookingTestDataFactory {
  private final UserRepository users;
  private final PetRepository pets;
  private final ServiceCatalogRepository services;

  BookingTestDataFactory(
      UserRepository users,
      PetRepository pets,
      ServiceCatalogRepository services
  ) {
    this.users = users;
    this.pets = pets;
    this.services = services;
  }

  TestData create(String label) {
    String suffix = label + "-" + UUID.randomUUID();

    User customer = createCustomer(suffix);
    Pet pet = createPet(customer, "Mochi " + suffix.substring(0, 8));
    ServiceCatalog service = createService(suffix, 90);

    return new TestData(customer, pet, service);
  }

  User createCustomer(String label) {
    User customer = new User();
    customer.setFullName("Integration Customer");
    customer.setEmail("customer-" + label + "@example.com");
    customer.setPasswordHash("{noop}Password123!");
    customer.setRole(Role.CUSTOMER);
    return users.saveAndFlush(customer);
  }

  User createStaff(String label) {
    return createUserWithRole("Staff " + label, "staff-" + label + "@example.com", Role.STAFF);
  }

  User createAdmin(String label) {
    return createUserWithRole("Admin " + label, "admin-" + label + "@example.com", Role.ADMIN);
  }

  private User createUserWithRole(String fullName, String email, Role role) {
    User user = new User();
    user.setFullName(fullName);
    user.setEmail(email);
    user.setPasswordHash("{noop}Password123!");
    user.setRole(role);
    return users.saveAndFlush(user);
  }

  Pet createPet(User owner, String name) {
    Pet pet = new Pet();
    pet.setOwner(owner);
    pet.setName(name);
    pet.setSpecies("Dog");
    pet.setBreed("Poodle");
    pet.setWeightKg(new BigDecimal("7.50"));
    return pets.saveAndFlush(pet);
  }

  Pet createSiblingPet(User owner, String label) {
    return createPet(owner, "Mochi " + label.substring(0, Math.min(label.length(), 8)));
  }

  ServiceCatalog createService(String label, int durationMinutes) {
    ServiceCatalog service = new ServiceCatalog();
    service.setName("Full Grooming " + label.substring(0, Math.min(label.length(), 8)));
    service.setDescription("Integration test service");
    service.setPrice(new BigDecimal("75.00"));
    service.setDurationMinutes(durationMinutes);
    service.setActive(true);
    return services.saveAndFlush(service);
  }

  record TestData(User customer, Pet pet, ServiceCatalog service) {}
}
