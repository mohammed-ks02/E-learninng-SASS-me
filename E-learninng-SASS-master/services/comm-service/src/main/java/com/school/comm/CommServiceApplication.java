package com.school.comm;

import com.school.contracts.outbox.OutboxEvent;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EntityScan(basePackageClasses = {CommServiceApplication.class, OutboxEvent.class})
public class CommServiceApplication {

  public static void main(String[] args) {
    SpringApplication.run(CommServiceApplication.class, args);
  }
}
