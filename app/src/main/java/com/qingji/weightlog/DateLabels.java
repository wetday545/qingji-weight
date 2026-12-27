package com.qingji.weightlog;

import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

/** All dates are local civil dates stored as sortable yyyy-MM-dd strings. */
final class DateLabels {
    private static final String[] WEEKDAYS = {
            "周日", "周一", "周二", "周三", "周四", "周五", "周六"
    };

    private DateLabels() {
    }

    static String todayKey() {
        Calendar now = Calendar.getInstance();
        return key(now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1,
                now.get(Calendar.DAY_OF_MONTH));
    }

    static int currentYear() {
        return Calendar.getInstance().get(Calendar.YEAR);
    }

    static String dayTitle(String day, String todayKey) {
        String base = month(day) + "月" + dayOfMonth(day) + "日 " + weekday(day);
        if (day.equals(todayKey)) {
            return "今天 · " + base;
        }
        if (day.equals(relativeKey(todayKey, -1))) {
            return "昨天 · " + base;
        }
        if (year(day) != year(todayKey)) {
            return year(day) + "年" + base;
        }
        return base;
    }

    /** Short axis label: 12/27, or 26/12/27 when the year matters. */
    static String shortDate(String day, boolean withYear) {
        if (withYear) {
            return String.format(Locale.US, "%02d/%d/%d", year(day) % 100,
                    month(day), dayOfMonth(day));
        }
        return month(day) + "/" + dayOfMonth(day);
    }

    static int year(String day) {
        return Integer.parseInt(day.substring(0, 4));
    }

    static int month(String day) {
        return Integer.parseInt(day.substring(5, 7));
    }

    static int dayOfMonth(String day) {
        return Integer.parseInt(day.substring(8, 10));
    }

    static String weekday(String day) {
        int index = utcCalendar(day).get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY;
        return WEEKDAYS[index];
    }

    /** Days since the Unix epoch, used to space points by real elapsed time. */
    static int epochDay(String day) {
        return (int) (utcCalendar(day).getTimeInMillis() / 86400000L);
    }

    private static Calendar utcCalendar(String day) {
        Calendar calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US);
        calendar.clear();
        calendar.set(year(day), month(day) - 1, dayOfMonth(day));
        return calendar;
    }

    private static String relativeKey(String dayKey, int offsetDays) {
        Calendar calendar = Calendar.getInstance();
        calendar.clear();
        calendar.set(year(dayKey), month(dayKey) - 1, dayOfMonth(dayKey));
        calendar.add(Calendar.DAY_OF_MONTH, offsetDays);
        return key(calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH) + 1,
                calendar.get(Calendar.DAY_OF_MONTH));
    }

    private static String key(int year, int month, int day) {
        return String.format(Locale.US, "%04d-%02d-%02d", year, month, day);
    }
}
