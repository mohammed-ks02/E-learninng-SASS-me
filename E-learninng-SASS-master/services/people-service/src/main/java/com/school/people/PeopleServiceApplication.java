package com.school.people;

import com.school.contracts.outbox.OutboxEvent;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;

@SpringBootApplication
@EntityScan(basePackageClasses = {PeopleServiceApplication.class, OutboxEvent.class})
public class PeopleServiceApplication {
  public static void main(String[] args) {
    SpringApplication.run(PeopleServiceApplication.class, args);
  }
}
