package com.qingji.weightlog;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import java.util.List;

/** Builds the trend card shown in chart mode. */
final class ChartCard {
    private final Context context;
    private final LayoutInflater inflater;

    ChartCard(Context context) {
        this.context = context;
        this.inflater = LayoutInflater.from(context);
    }

    View create(List<WeightEntry> entries, ViewGroup parent) {
        View root = inflater.inflate(R.layout.item_chart, parent, false);
        int dayCount = 0;
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        String previousDay = null;
        for (WeightEntry entry : entries) {
            if (!entry.day.equals(previousDay)) {
                dayCount++;
                previousDay = entry.day;
            }
            min = Math.min(min, entry.kg);
            max = Math.max(max, entry.kg);
        }
        WeightEntry latest = entries.get(entries.size() - 1);
        ((TextView) root.findViewById(R.id.chartLatest)).setText(
                context.getString(R.string.value_kg, WeightFormat.readable(latest.kg)));
        ((TextView) root.findViewById(R.id.chartMeta)).setText(
                context.getString(R.string.chart_meta, entries.size(), dayCount));
        ((TextView) root.findViewById(R.id.chartRange)).setText(
                context.getString(R.string.chart_range,
                        WeightFormat.oneDecimal(min), WeightFormat.oneDecimal(max)));
        ((LineChartView) root.findViewById(R.id.lineChart)).setData(entries);
        return root;
    }
}
