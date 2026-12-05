package com.zbank.creditcard.service;

import com.zbank.creditcard.domain.CardType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class CardAllocationEngineTest {

    private final CardAllocationEngine engine = new CardAllocationEngine();

    @Test
    void allocatesPlatinum40000ForScore500() {
        var decision = engine.decide(500).orElseThrow();
        assertThat(decision.cardType()).isEqualTo(CardType.PLATINUM);
        assertThat(decision.creditLimit()).isEqualByComparingTo(BigDecimal.valueOf(40_000));
    }

    @Test
    void allocatesGold20000ForScore300() {
        var decision = engine.decide(300).orElseThrow();
        assertThat(decision.cardType()).isEqualTo(CardType.GOLD);
        assertThat(decision.creditLimit()).isEqualByComparingTo(BigDecimal.valueOf(20_000));
    }

    @Test
    void allocatesVisa10000ForScore150() {
        var decision = engine.decide(150).orElseThrow();
        assertThat(decision.cardType()).isEqualTo(CardType.VISA);
        assertThat(decision.creditLimit()).isEqualByComparingTo(BigDecimal.valueOf(10_000));
    }

    @Test
    void requestsAdditionalDocumentsForScore50() {
        assertThat(engine.decide(50)).isEmpty();
    }

    @Test
    void generates16DigitCardNumberAnd4DigitPin() {
        assertThat(engine.generateCardNumber(CardType.PLATINUM)).matches("^[0-9]{16}$");
        assertThat(engine.generateFirstTimePin()).matches("^[0-9]{4}$");
    }
}
