package ke.azani.isp.model;

import java.math.BigDecimal;

public record Charge(int id, String type, String description, BigDecimal amount) {
    @Override
    public String toString() {
        return "#" + id + " | " + type + " | " + description + " | KSh " + amount;
    }
}
