package com.example.petservice.pet;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Makes sure the sample pets shipped with the project have a real photo on disk.
 * Existing user-uploaded photos are never replaced; only missing/broken photos
 * of the known sample pets are filled from the bundled seed images.
 */
@Component
@Profile("demo")
public class SamplePetPhotoSeeder implements ApplicationRunner {
  private static final Logger log = LoggerFactory.getLogger(SamplePetPhotoSeeder.class);

  // IDs of the sample pets created by V2__seed_sample_data.sql.
  private static final Map<Long, String> SEED_PHOTO_BY_PET_ID = Map.of(
      1L, "seed-mochi.jpg",
      2L, "seed-luna.jpg"
  );

  private final PetRepository pets;
  private final Path petPhotosDir;

  public SamplePetPhotoSeeder(
      PetRepository pets,
      @Value("${app.uploads.pet-photos-dir}") String petPhotosDir
  ) {
    this.pets = pets;
    this.petPhotosDir = Path.of(petPhotosDir).toAbsolutePath().normalize();
  }

  @Override
  @Transactional
  public void run(ApplicationArguments args) {
    try {
      Files.createDirectories(petPhotosDir);
      for (String filename : new java.util.LinkedHashSet<>(SEED_PHOTO_BY_PET_ID.values())) {
        copySeedPhotoIfMissing(filename);
      }

      for (Pet pet : pets.findAll()) {
        String photoUrl = pet.getPhotoUrl();
        if (hasUsablePhoto(photoUrl)) {
          continue;
        }
        // Missing or broken photo: fall back to the bundled seed image (if any).
        String seedFilename = SEED_PHOTO_BY_PET_ID.get(pet.getId());
        if (seedFilename != null) {
          pet.setPhotoUrl("/uploads/pets/" + seedFilename);
        }
      }
    } catch (IOException ex) {
      log.warn("Could not prepare sample pet photos in {}", petPhotosDir, ex);
    }
  }

  private boolean hasUsablePhoto(String photoUrl) {
    if (photoUrl == null || !photoUrl.startsWith("/uploads/pets/")) {
      return false;
    }
    String filename = Path.of(photoUrl).getFileName().toString();
    return Files.isRegularFile(petPhotosDir.resolve(filename));
  }

  private void copySeedPhotoIfMissing(String filename) throws IOException {
    Path destination = petPhotosDir.resolve(filename).normalize();
    if (Files.isRegularFile(destination)) {
      return;
    }
    ClassPathResource resource = new ClassPathResource("seed/pets/" + filename);
    if (!resource.exists()) {
      log.warn("Seed pet photo is missing from classpath: {}", filename);
      return;
    }
    try (InputStream inputStream = resource.getInputStream()) {
      Files.copy(inputStream, destination, StandardCopyOption.REPLACE_EXISTING);
    }
    log.info("Copied sample pet photo {}", destination);
  }
}
