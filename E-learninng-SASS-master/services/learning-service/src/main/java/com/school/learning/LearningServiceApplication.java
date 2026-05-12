package com.school.learning;

import com.school.contracts.outbox.OutboxEvent;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;

@SpringBootApplication
@EntityScan(basePackageClasses = {LearningServiceApplication.class, OutboxEvent.class})
public class LearningServiceApplication {

  public static void main(String[] args) {
    SpringApplication.run(LearningServiceApplication.class, args);
  }
}
