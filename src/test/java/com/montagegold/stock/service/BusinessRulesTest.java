package com.montagegold.stock.service;

import com.montagegold.stock.entity.Product;
import com.montagegold.stock.security.PasswordPolicy;
import com.montagegold.stock.util.Currency;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** Règles métier critiques du cahier des charges v1.1 (fonctions pures). */
class BusinessRulesTest {

    @Test
    void weightedAverageMatchesAcceptanceCriterion() {
        // CDC 8 : 10 unités à 100 puis 10 unités à 200 => PMP = 150.
        double pmp = StockMovementService.weightedAverage(0, 0.0, 10, 100.0);
        assertThat(pmp).isEqualTo(100.0);
        pmp = StockMovementService.weightedAverage(10, pmp, 10, 200.0);
        assertThat(pmp).isEqualTo(150.0);
    }

    @Test
    void weightedAverageKeepsCurrentValueWhenNothingInStock() {
        assertThat(StockMovementService.weightedAverage(0, 42.0, 0, 999.0)).isEqualTo(42.0);
    }

    @Test
    void entryWithoutPriceValuedAtCurrentAverageKeepsIt() {
        // Une entrée sans prix est valorisée au PMP courant : le PMP ne bouge pas.
        assertThat(StockMovementService.weightedAverage(7, 123.4, 5, 123.4)).isCloseTo(123.4, within(1e-9));
    }

    @Test
    void currencyConversionIsCentralised() {
        // CDC 8 : la valeur affichée en MRU = valeur MRO / 10.
        assertThat(Currency.toMru(1500.0)).isEqualTo(150.0);
        assertThat(Currency.toMro(150.0)).isEqualTo(1500.0);
        assertThat(Currency.toMru(null)).isNull();
    }

    @Test
    void referenceFormatIsCategoryCodePlusSequence() {
        assertThat(CategoryService.format("INF", 1)).isEqualTo("INF-001");
        assertThat(CategoryService.format("MOB", 1234)).isEqualTo("MOB-1234");
    }

    @Test
    void criticalityOrdersOutOfStockFirst() {
        Product empty = Product.builder().stockQuantity(0).minThreshold(5).build();
        Product half = Product.builder().stockQuantity(5).minThreshold(10).build();
        Product atThreshold = Product.builder().stockQuantity(3).minThreshold(3).build();
        assertThat(DashboardService.criticality(empty)).isZero();
        assertThat(DashboardService.criticality(half)).isLessThan(DashboardService.criticality(atThreshold));
    }

    @Test
    void temporaryPasswordsFollowThePolicy() {
        for (int i = 0; i < 200; i++) {
            assertThat(UserService.generateTemporaryPassword()).matches(PasswordPolicy.REGEX);
        }
    }

    @Test
    void passwordPolicyRequiresLengthLetterAndDigit() {
        assertThat("abc12345").matches(PasswordPolicy.REGEX);
        assertThat("abcdefgh").doesNotMatch(PasswordPolicy.REGEX);
        assertThat("12345678").doesNotMatch(PasswordPolicy.REGEX);
        assertThat("abc1234").doesNotMatch(PasswordPolicy.REGEX);
        assertThat("").matches(PasswordPolicy.OPTIONAL_REGEX);
    }
}
