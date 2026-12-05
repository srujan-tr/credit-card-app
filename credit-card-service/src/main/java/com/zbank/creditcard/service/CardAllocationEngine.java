package com.zbank.creditcard.service;

import com.zbank.creditcard.domain.CardType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.util.List;
import java.util.Optional;
import java.util.function.IntPredicate;

@Component
public class CardAllocationEngine {

    private final SecureRandom random = new SecureRandom();

    public record AllocationDecision(CardType cardType, BigDecimal creditLimit) {}

    private record Rule(IntPredicate predicate, AllocationDecision decision) {}

    private static final List<Rule> RULES = List.of(
            new Rule(score -> score >= 500, new AllocationDecision(CardType.PLATINUM, BigDecimal.valueOf(40_000))),
            new Rule(score -> score >= 300, new AllocationDecision(CardType.GOLD, BigDecimal.valueOf(20_000))),
            new Rule(score -> score >= 150, new AllocationDecision(CardType.VISA, BigDecimal.valueOf(10_000)))
    );

    public Optional<AllocationDecision> decide(int creditScore) {
        return RULES.stream()
                .filter(rule -> rule.predicate().test(creditScore))
                .findFirst()
                .map(Rule::decision);
    }

    public String generateCardNumber(CardType cardType) {
        String bin = switch (cardType) {
            case PLATINUM -> "453201";
            case GOLD -> "542523";
            case VISA -> "411111";
        };
        StringBuilder sb = new StringBuilder(bin);
        for (int i = 0; i < 9; i++) {
            sb.append(random.nextInt(10));
        }
        sb.append(computeLuhnCheckDigit(sb.toString()));
        return sb.toString();
    }

    public String generateFirstTimePin() {
        return String.format("%04d", 1000 + random.nextInt(9000));
    }

    private int computeLuhnCheckDigit(String first15) {
        int sum = 0;
        for (int i = 0; i < first15.length(); i++) {
            int digit = first15.charAt(first15.length() - 1 - i) - '0';
            if (i % 2 == 0) {
                digit *= 2;
                if (digit > 9) digit -= 9;
            }
            sum += digit;
        }
        return (10 - (sum % 10)) % 10;
    }
}
