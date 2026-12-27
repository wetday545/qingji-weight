package com.qingji.weightlog;

/** One measured weight (one of up to three slots on a local calendar day). */
final class WeightEntry {
    final String day;
    final int slot;
    final double kg;

    WeightEntry(String day, int slot, double kg) {
        this.day = day;
        this.slot = slot;
        this.kg = kg;
    }
}
