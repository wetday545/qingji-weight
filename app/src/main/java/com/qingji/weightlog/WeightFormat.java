package com.qingji.weightlog;

import java.util.Locale;

/** Parsing and display rules shared by the editor, history and chart. */
final class WeightFormat {
    static final double MIN_KG = 1.0;
    static final double MAX_KG = 500.0;

    private WeightFormat() {
    }

    /**
     * Parses a weight with at most two decimal places and one to three integer
     * digits. A trailing decimal point is accepted while editing. Returns null
     * for anything invalid.
     */
    static Double parse(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (value.endsWith(".")) {
            value = value.substring(0, value.length() - 1);
        }
        if (value.isEmpty()) {
            return null;
        }
        int dot = value.indexOf('.');
        if (dot >= 0 && value.indexOf('.', dot + 1) >= 0) {
            return null;
        }
        int integerDigits = dot >= 0 ? dot : value.length();
        int fractionDigits = dot >= 0 ? value.length() - dot - 1 : 0;
        if (integerDigits < 1 || integerDigits > 3 || fractionDigits > 2) {
            return null;
        }
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c != '.' && (c < '0' || c > '9')) {
                return null;
            }
        }
        try {
            double kg = Double.parseDouble(value);
            if (Double.isNaN(kg) || Double.isInfinite(kg)
                    || kg < MIN_KG || kg > MAX_KG) {
                return null;
            }
            return kg;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    /** Value shown inside an input, without unnecessary trailing zeroes. */
    static String editable(double kg) {
        return trimZeros(String.format(Locale.US, "%.2f", kg));
    }

    /** Value shown in a history row or a summary, with up to two decimals. */
    static String readable(double kg) {
        return trimZeros(String.format(Locale.US, "%.2f", kg));
    }

    /** Compact value for the chart and daily averages. */
    static String oneDecimal(double kg) {
        return String.format(Locale.US, "%.1f", kg);
    }

    private static String trimZeros(String value) {
        if (value.indexOf('.') < 0) {
            return value;
        }
        int end = value.length();
        while (end > 0 && value.charAt(end - 1) == '0') {
            end--;
        }
        if (end > 0 && value.charAt(end - 1) == '.') {
            end--;
        }
        return value.substring(0, end);
    }
}
