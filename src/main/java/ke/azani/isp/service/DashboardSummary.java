package ke.azani.isp.service;

import java.math.BigDecimal;

public record DashboardSummary(
        long institutionCount,
        BigDecimal paymentsReceived,
        BigDecimal outstandingCharges,
        long disconnectedCount) {
}
