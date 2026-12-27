package com.qingji.weightlog;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.util.SparseArray;

import java.util.ArrayList;
import java.util.List;

/** The app's only persistence layer: one private, local SQLite database. */
final class WeightDb extends SQLiteOpenHelper {
    static final String DB_NAME = "weight_log.db";
    private static final int DB_VERSION = 1;

    WeightDb(Context context) {
        super(context.getApplicationContext(), DB_NAME, null, DB_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE weights ("
                + "_id INTEGER PRIMARY KEY, "
                + "day TEXT NOT NULL, "
                + "slot INTEGER NOT NULL CHECK(slot BETWEEN 1 AND 3), "
                + "kg REAL NOT NULL CHECK(kg >= 1.0 AND kg <= 500.0), "
                + "updated_at INTEGER NOT NULL, "
                + "UNIQUE(day, slot))");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Schema version 1. Future versions must migrate in place, never drop data.
    }

    /** All measurements in chart order: oldest day first, then slot 1..3. */
    List<WeightEntry> getAllEntries() {
        List<WeightEntry> entries = new ArrayList<>();
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT day, slot, kg FROM weights ORDER BY day ASC, slot ASC", null)) {
            while (cursor.moveToNext()) {
                entries.add(new WeightEntry(cursor.getString(0), cursor.getInt(1),
                        cursor.getDouble(2)));
            }
        }
        return entries;
    }

    /** Today's saved values indexed by slot - 1; NaN marks a missing slot. */
    double[] getDay(String day) {
        double[] values = {Double.NaN, Double.NaN, Double.NaN};
        try (Cursor cursor = getReadableDatabase().rawQuery(
                "SELECT slot, kg FROM weights WHERE day = ?", new String[]{day})) {
            while (cursor.moveToNext()) {
                int slot = cursor.getInt(0);
                if (slot >= 1 && slot <= 3) {
                    values[slot - 1] = cursor.getDouble(1);
                }
            }
        }
        return values;
    }

    /**
     * Replaces one day's measurements atomically. The editor always loads the
     * existing values first, so clearing a row and saving removes that slot.
     */
    void replaceDay(String day, SparseArray<Double> values) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("weights", "day = ?", new String[]{day});
            long now = System.currentTimeMillis();
            for (int i = 0; i < values.size(); i++) {
                ContentValues row = new ContentValues(4);
                row.put("day", day);
                row.put("slot", values.keyAt(i));
                row.put("kg", values.valueAt(i));
                row.put("updated_at", now);
                db.insertOrThrow("weights", null, row);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }
}
