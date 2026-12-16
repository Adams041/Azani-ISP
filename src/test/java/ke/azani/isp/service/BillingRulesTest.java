package ke.azani.isp.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BillingRulesTest {
    @Test
    void monthlyRatesMatchTheAssignment() {
        assertEquals(new BigDecimal("1200.00"), BillingRules.monthlyRate(4));
        assertEquals(new BigDecimal("2000.00"), BillingRules.monthlyRate(10));
        assertEquals(new BigDecimal("3500.00"), BillingRules.monthlyRate(20));
        assertEquals(new BigDecimal("4000.00"), BillingRules.monthlyRate(25));
        assertEquals(new BigDecimal("7000.00"), BillingRules.monthlyRate(50));
    }

    @Test
    void rejectsUnsupportedBandwidth() {
        assertThrows(IllegalArgumentException.class, () -> BillingRules.monthlyRate(30));
    }

    @Test
    void upgradedRateAppliesTenPercentDiscount() {
        assertEquals(new BigDecimal("6300.00"), BillingRules.upgradedMonthlyRate(50));
    }

    @Test
    void lanPackagePricesMatchEachBandAndRejectUnpricedCounts() {
        assertEquals(new BigDecimal("10000.00"), BillingRules.lanPackageCost(10));
        assertEquals(new BigDecimal("20000.00"), BillingRules.lanPackageCost(11));
        assertEquals(new BigDecimal("30000.00"), BillingRules.lanPackageCost(21));
        assertEquals(new BigDecimal("40000.00"), BillingRules.lanPackageCost(41));
        assertThrows(IllegalArgumentException.class, () -> BillingRules.lanPackageCost(1));
        assertThrows(IllegalArgumentException.class, () -> BillingRules.lanPackageCost(101));
    }

    @Test
    void computesFineAndDeadlines() {
        assertEquals(new BigDecimal("1050.00"),
                BillingRules.overdueFine(new BigDecimal("7000.00")));
        assertEquals(LocalDate.of(2026, 11, 30),
                BillingRules.monthEnd(YearMonth.of(2026, 11)));
        assertEquals(LocalDate.of(2026, 12, 10),
                BillingRules.disconnectionDate(YearMonth.of(2026, 11)));
    }
}
