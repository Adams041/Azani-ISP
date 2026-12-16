package ke.azani.isp.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Map;

/** Pure calculations based on rates stated in the Azani project brief. */
public final class BillingRules {
    public static final BigDecimal REGISTRATION_FEE = money("8500");
    public static final BigDecimal INSTALLATION_FEE = money("10000");
    public static final BigDecimal COMPUTER_PRICE = money("40000");
    public static final BigDecimal RECONNECTION_FEE = money("1000");
    public static final BigDecimal OVERDUE_RATE = new BigDecimal("0.15");
    public static final BigDecimal UPGRADE_DISCOUNT = new BigDecimal("0.10");

    private static final Map<Integer, BigDecimal> MONTHLY_RATES = Map.of(
            4, money("1200"),
            10, money("2000"),
            20, money("3500"),
            25, money("4000"),
            50, money("7000"));

    private BillingRules() {
    }

    public static BigDecimal monthlyRate(int bandwidthMbps) {
        BigDecimal amount = MONTHLY_RATES.get(bandwidthMbps);
        if (amount == null) {
            throw new IllegalArgumentException("Unsupported bandwidth: " + bandwidthMbps + " Mbps.");
        }
        return amount;
    }

    public static BigDecimal upgradedMonthlyRate(int bandwidthMbps) {
        return monthlyRate(bandwidthMbps).multiply(BigDecimal.ONE.subtract(UPGRADE_DISCOUNT))
                .setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal computerCost(int missingComputers) {
        if (missingComputers < 0) throw new IllegalArgumentException("Computer count cannot be negative.");
        return COMPUTER_PRICE.multiply(BigDecimal.valueOf(missingComputers));
    }

    /** LAN table amounts are tier/package prices; a single node has no specified price. */
    public static BigDecimal lanPackageCost(int missingNodes) {
        if (missingNodes == 0) return BigDecimal.ZERO.setScale(2);
        if (missingNodes >= 2 && missingNodes <= 10) return money("10000");
        if (missingNodes <= 20 && missingNodes >= 11) return money("20000");
        if (missingNodes <= 40 && missingNodes >= 21) return money("30000");
        if (missingNodes <= 100 && missingNodes >= 41) return money("40000");
        throw new IllegalArgumentException(
                "The assignment specifies LAN package prices only for 2–100 nodes.");
    }

    public static BigDecimal overdueFine(BigDecimal amountDue) {
        if (amountDue.signum() < 0) throw new IllegalArgumentException("Amount due cannot be negative.");
        return amountDue.multiply(OVERDUE_RATE).setScale(2, RoundingMode.HALF_UP);
    }

    public static LocalDate monthEnd(YearMonth month) {
        return month.atEndOfMonth();
    }

    public static LocalDate disconnectionDate(YearMonth billingMonth) {
        return billingMonth.plusMonths(1).atDay(10);
    }

    private static BigDecimal money(String amount) {
        return new BigDecimal(amount).setScale(2, RoundingMode.UNNECESSARY);
    }
}
