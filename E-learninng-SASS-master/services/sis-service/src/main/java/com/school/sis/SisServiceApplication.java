package com.school.sis;

import com.school.contracts.outbox.OutboxEvent;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;

@SpringBootApplication
@EntityScan(basePackageClasses = {SisServiceApplication.class, OutboxEvent.class})
public class SisServiceApplication {

  public static void main(String[] args) {
    SpringApplication.run(SisServiceApplication.class, args);
  }
}
