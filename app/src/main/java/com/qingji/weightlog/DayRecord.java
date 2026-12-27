package com.qingji.weightlog;

/** The measurements of one day. Missing slots are represented by NaN. */
final class DayRecord {
    final String day;
    final double[] kg;

    DayRecord(String day, double[] kg) {
        this.day = day;
        this.kg = kg;
    }

    int count() {
        int count = 0;
        for (double value : kg) {
            if (!Double.isNaN(value)) {
                count++;
            }
        }
        return count;
    }

    double average() {
        double sum = 0;
        int count = 0;
        for (double value : kg) {
            if (!Double.isNaN(value)) {
                sum += value;
                count++;
            }
        }
        return count == 0 ? 0 : sum / count;
    }
}
