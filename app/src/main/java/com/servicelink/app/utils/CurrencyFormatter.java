package com.servicelink.app.utils;

import java.text.NumberFormat;
import java.util.Locale;

/**
 * Formats ServiceLink prices consistently with ETB as the primary marketplace currency.
 * Preserves explicit USD values without performing silent currency conversion.
 */
public final class CurrencyFormatter {

    public static final String DEFAULT_CURRENCY = "ETB";

    private CurrencyFormatter() {
    }

    public static String normalizeCurrency(String currency) {
        if (currency == null) {
            return DEFAULT_CURRENCY;
        }
        String trimmed = currency.trim().toUpperCase(Locale.ROOT);
        if ("USD".equals(trimmed)) {
            return "USD";
        }
        if ("ETB".equals(trimmed) || trimmed.isEmpty()) {
            return DEFAULT_CURRENCY;
        }
        return trimmed;
    }

    public static String format(double amount, String currency) {
        return format(amount, currency, null);
    }

    public static String format(double amount, String currency, String priceUnit) {
        String code = normalizeCurrency(currency);
        String unit = (priceUnit != null && !priceUnit.trim().isEmpty())
                ? " " + priceUnit.trim()
                : "";

        if ("USD".equals(code)) {
            NumberFormat nf = NumberFormat.getNumberInstance(Locale.US);
            nf.setMinimumFractionDigits(2);
            nf.setMaximumFractionDigits(2);
            return "$" + nf.format(amount) + unit;
        }

        NumberFormat nf = NumberFormat.getNumberInstance(Locale.US);
        boolean isWhole = Math.abs(amount - Math.rint(amount)) < 0.005;
        nf.setMinimumFractionDigits(isWhole ? 0 : 2);
        nf.setMaximumFractionDigits(2);
        return nf.format(amount) + " " + code + unit;
    }
}
