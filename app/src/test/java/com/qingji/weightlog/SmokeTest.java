package com.qingji.weightlog;

/** Plain-JVM checks for the pure Java validation, formatting and date rules. */
public final class SmokeTest {
    private static int checks;

    private SmokeTest() {
    }

    public static void main(String[] args) {
        accepts("70.2", 70.2);
        accepts("70.", 70.0);
        accepts("70.25", 70.25);
        accepts(" 70.2 ", 70.2);
        accepts("070.20", 70.2);
        accepts("1", 1.0);
        accepts("500", 500.0);
        accepts("500.00", 500.0);
        accepts("499.99", 499.99);
        rejects("");
        rejects(".");
        rejects(".5");
        rejects("0.99");
        rejects("500.01");
        rejects("70.123");
        rejects("70.2.3");
        rejects("-70");
        rejects("abc");
        rejects("70,2");

        equal("70.2", WeightFormat.editable(70.20));
        equal("70", WeightFormat.editable(70.0));
        equal("70.25", WeightFormat.editable(70.25));
        equal("70.25", WeightFormat.readable(70.25));
        equal("70.0", WeightFormat.oneDecimal(70.0));
        equal("70.2", WeightFormat.oneDecimal(70.24));

        DayRecord day = new DayRecord("2026-12-27",
                new double[]{70.2, Double.NaN, 70.6});
        equal(2, day.count());
        near(70.4, day.average());
        equal(0, new DayRecord("2026-12-28",
                new double[]{Double.NaN, Double.NaN, Double.NaN}).count());

        equal("今天 · 12月27日 周日",
                DateLabels.dayTitle("2026-12-27", "2026-12-27"));
        equal("昨天 · 12月26日 周六",
                DateLabels.dayTitle("2026-12-26", "2026-12-27"));
        equal("2025年12月27日 周六",
                DateLabels.dayTitle("2025-12-27", "2026-12-27"));
        equal("昨天 · 12月27日 周日",
                DateLabels.dayTitle("2026-12-27", "2026-12-28"));
        equal("12月27日 周日",
                DateLabels.dayTitle("2026-12-27", "2026-12-29"));
        equal("12/27", DateLabels.shortDate("2026-12-27", false));
        equal("26/12/27", DateLabels.shortDate("2026-12-27", true));
        equal(1, DateLabels.epochDay("2026-12-28") - DateLabels.epochDay("2026-12-27"));
        equal(1, DateLabels.epochDay("2028-03-01") - DateLabels.epochDay("2028-02-29"));

        System.out.println("SmokeTest: " + checks + " checks passed");
    }

    private static void accepts(String raw, double expected) {
        Double parsed = WeightFormat.parse(raw);
        check(parsed != null, "Expected valid weight: " + raw);
        near(expected, parsed == null ? Double.NaN : parsed);
    }

    private static void rejects(String raw) {
        check(WeightFormat.parse(raw) == null, "Expected invalid weight: " + raw);
    }

    private static void near(double expected, double actual) {
        check(Math.abs(expected - actual) < 1e-9,
                "Expected " + expected + " but got " + actual);
    }

    private static void equal(Object expected, Object actual) {
        check(expected == null ? actual == null : expected.equals(actual),
                "Expected [" + expected + "] but got [" + actual + "]");
    }

    private static void check(boolean condition, String message) {
        checks++;
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
