package com.zbank.creditcard.service;

import com.zbank.creditcard.domain.CardType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.IntPredicate;

@Component
public class CardAllocationEngine {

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
        String prefix = switch (cardType) {
            case PLATINUM -> "4532";
            case GOLD -> "5425";
            case VISA -> "4111";
        };
        long suffix = ThreadLocalRandom.current().nextLong(100_000_000_000L, 999_999_999_999L);
        return prefix + suffix;
    }

    public String generateFirstTimePin() {
        return String.valueOf(ThreadLocalRandom.current().nextInt(1000, 10000));
    }
}
