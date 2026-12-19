package me.rexsystems.rexClans.logic;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

public final class Money {

    private Money() {
    }

    /** Parses "1500", "1.5k", "2m" or "1,000". Returns -1 when the text is not a positive amount. */
    public static double parse(String input) {
        if (input == null) {
            return -1D;
        }
        String value = input.trim().toLowerCase(Locale.ROOT).replace(",", "").replace("_", "").replace("$", "");
        if (value.isEmpty()) {
            return -1D;
        }
        double multiplier = 1D;
        char last = value.charAt(value.length() - 1);
        switch (last) {
            case 'k' -> multiplier = 1_000D;
            case 'm' -> multiplier = 1_000_000D;
            case 'b' -> multiplier = 1_000_000_000D;
            case 't' -> multiplier = 1_000_000_000_000D;
            default -> {
            }
        }
        if (multiplier > 1D) {
            value = value.substring(0, value.length() - 1);
        }
        try {
            double parsed = Double.parseDouble(value) * multiplier;
            if (Double.isNaN(parsed) || Double.isInfinite(parsed) || parsed <= 0D) {
                return -1D;
            }
            return BigDecimal.valueOf(parsed).setScale(2, RoundingMode.DOWN).doubleValue();
        } catch (NumberFormatException ignored) {
            return -1D;
        }
    }

    /** "1,234.5" style, or "1.2k" style when {@code compact}. */
    public static String format(double amount, boolean compact) {
        if (compact) {
            double abs = Math.abs(amount);
            String[] suffixes = {"", "k", "M", "B", "T"};
            int index = 0;
            double value = abs;
            while (value >= 1000D && index < suffixes.length - 1) {
                value /= 1000D;
                index++;
            }
            if (index > 0) {
                String number = BigDecimal.valueOf(value).setScale(value >= 100D ? 0 : value >= 10D ? 1 : 2,
                        RoundingMode.DOWN).stripTrailingZeros().toPlainString();
                return (amount < 0 ? "-" : "") + number + suffixes[index];
            }
        }
        BigDecimal value = BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP);
        String text = String.format(Locale.US, "%,.2f", value.doubleValue());
        if (text.endsWith(".00")) {
            text = text.substring(0, text.length() - 3);
        }
        return text;
    }
}
