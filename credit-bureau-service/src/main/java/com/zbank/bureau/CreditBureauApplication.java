package com.zbank.bureau;

import com.zbank.bureau.domain.ExternalCreditRecord;
import com.zbank.bureau.repository.ExternalCreditRecordRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;

import java.time.Instant;
import java.util.List;

@SpringBootApplication
public class CreditBureauApplication {

    public static void main(String[] args) {
        SpringApplication.run(CreditBureauApplication.class, args);
    }

    @Bean
    @Profile("!test")
    CommandLineRunner seedBureauRecords(ExternalCreditRecordRepository repository) {
        return args -> List.of(
                new ExternalCreditRecord("PASSPORT", "BUREAU500", "alice.bureau@example.com", 500, Instant.now()),
                new ExternalCreditRecord("PASSPORT", "BUREAU300", "bob.bureau@example.com", 300, Instant.now()),
                new ExternalCreditRecord("SSN", "BUREAU150", "carol.bureau@example.com", 150, Instant.now())
        ).stream()
         .filter(r -> repository.findByDocumentTypeIgnoreCaseAndDocumentNumberIgnoreCase(
                 r.getDocumentType(), r.getDocumentNumber()).isEmpty())
         .forEach(repository::save);
    }
}
