package com.school.finance;

import com.school.contracts.outbox.OutboxEvent;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableAsync
@EnableScheduling
@EntityScan(basePackageClasses = {FinanceServiceApplication.class, OutboxEvent.class})
public class FinanceServiceApplication {

  public static void main(String[] args) {
    SpringApplication.run(FinanceServiceApplication.class, args);
  }

}
