package com.example.petservice;

import org.springframework.boot.SpringApplication;
import com.example.petservice.auth.AuthProperties;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(AuthProperties.class)
public class PetServiceApplication {
  public static void main(String[] args) {
    SpringApplication.run(PetServiceApplication.class, args);
  }
}
