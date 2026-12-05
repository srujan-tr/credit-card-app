package com.zbank.creditcheck.service;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

@Component
public class CreditScoreCalculator {

    private static final BigDecimal HIGH_SALARY = BigDecimal.valueOf(200_000);
    private static final BigDecimal MID_SALARY = BigDecimal.valueOf(50_000);

    public record ApplicantProfile(BigDecimal annualSalary, int existingCreditCardCount) {}

    private record Rule(Predicate<ApplicantProfile> condition, int score) {}

    private static final List<Rule> RULES = List.of(
            new Rule(p -> p.existingCreditCardCount() >= 2, 300),
            new Rule(p -> p.annualSalary().compareTo(HIGH_SALARY) > 0, 500),
            new Rule(p -> p.annualSalary().compareTo(MID_SALARY) > 0, 150),
            new Rule(p -> true, 50)
    );

    public record ScoreEvaluation(int score, String source) {}

    public ScoreEvaluation evaluate(Optional<Integer> bureauScore, ApplicantProfile profile) {
        return bureauScore
                .map(score -> new ScoreEvaluation(score, "EXTERNAL_BUREAU"))
                .orElseGet(() -> RULES.stream()
                        .filter(rule -> rule.condition().test(profile))
                        .findFirst()
                        .map(rule -> new ScoreEvaluation(rule.score(), "CALCULATED"))
                        .orElse(new ScoreEvaluation(50, "CALCULATED")));
    }
}
