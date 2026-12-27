package com.qingji.weightlog;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * A small, dependency-free weight trend chart.
 *
 * Points are spaced by real elapsed time (day + slot) rather than by list
 * index. The y scale is chosen from the data so a 0.2 kg change is still
 * readable. Up to four non-overlapping date labels are drawn on the x axis.
 */
public final class LineChartView extends View {
    private final List<WeightEntry> entries = new ArrayList<>();

    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint axisTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint haloPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;

    public LineChartView(Context context) {
        this(context, null, 0);
    }

    public LineChartView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public LineChartView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        density = getResources().getDisplayMetrics().density;

        int primary = context.getColor(R.color.primary);
        int red = Color.red(primary);
        int green = Color.green(primary);
        int blue = Color.blue(primary);

        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setStrokeWidth(dp(1f));
        gridPaint.setColor(context.getColor(R.color.divider));

        axisTextPaint.setStyle(Paint.Style.FILL);
        axisTextPaint.setColor(context.getColor(R.color.text_secondary));
        axisTextPaint.setTextSize(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP, 10f, getResources().getDisplayMetrics()));
        axisTextPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));

        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setColor(Color.argb(24, red, green, blue));

        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(dp(2.3f));
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        linePaint.setStrokeJoin(Paint.Join.ROUND);
        linePaint.setColor(primary);

        dotPaint.setStyle(Paint.Style.FILL);
        dotPaint.setColor(primary);

        dotRingPaint.setStyle(Paint.Style.FILL);
        dotRingPaint.setColor(Color.WHITE);

        haloPaint.setStyle(Paint.Style.FILL);
        haloPaint.setColor(Color.argb(40, red, green, blue));

        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }

    void setData(List<WeightEntry> data) {
        entries.clear();
        if (data != null) {
            entries.addAll(data);
        }
        updateContentDescription();
        invalidate();
    }

    private void updateContentDescription() {
        if (entries.isEmpty()) {
            setContentDescription(null);
            return;
        }
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        for (WeightEntry entry : entries) {
            min = Math.min(min, entry.kg);
            max = Math.max(max, entry.kg);
        }
        WeightEntry latest = entries.get(entries.size() - 1);
        setContentDescription(getResources().getString(R.string.chart_desc,
                entries.size(), WeightFormat.readable(latest.kg),
                WeightFormat.readable(min), WeightFormat.readable(max)));
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(
                resolveSize((int) dp(280f), widthMeasureSpec),
                resolveSize((int) dp(248f), heightMeasureSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int count = entries.size();
        if (count == 0 || getWidth() == 0 || getHeight() == 0) {
            return;
        }

        final float plotLeft = dp(38f);
        final float plotTop = dp(12f);
        final float plotRight = getWidth() - dp(10f);
        final float plotBottom = getHeight() - dp(34f);
        final float plotWidth = plotRight - plotLeft;
        final float plotHeight = plotBottom - plotTop;
        if (plotWidth <= 1f || plotHeight <= 1f) {
            return;
        }

        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        for (WeightEntry entry : entries) {
            min = Math.min(min, entry.kg);
            max = Math.max(max, entry.kg);
        }
        double range = max - min;
        double padding = range > 0 ? Math.max(range * 0.15, 0.2) : 0.3;
        double step = niceStep((range + padding * 2) / 4.0);
        double yMin = floorTo(min - padding, step);
        double yMax = ceilTo(max + padding, step);
        if (yMin < 0) {
            yMin = 0;
        }
        int intervals = (int) Math.round((yMax - yMin) / step);
        int guard = 0;
        while (intervals > 6 && guard++ < 5) {
            step = nextNiceStep(step);
            yMin = floorTo(min - padding, step);
            yMax = ceilTo(max + padding, step);
            if (yMin < 0) {
                yMin = 0;
            }
            intervals = (int) Math.round((yMax - yMin) / step);
        }
        if (intervals < 1) {
            intervals = 1;
            yMax = yMin + step;
        }
        double span = yMax - yMin;

        // Horizontal grid and y labels.
        axisTextPaint.setTextAlign(Paint.Align.RIGHT);
        for (int i = 0; i <= intervals; i++) {
            double value = yMin + i * step;
            float y = plotBottom - (i / (float) intervals) * plotHeight;
            canvas.drawLine(plotLeft, y, plotRight, y, gridPaint);
            String label = String.format(Locale.US, "%.1f", value);
            float baseline = y - (axisTextPaint.ascent() + axisTextPaint.descent()) / 2f;
            canvas.drawText(label, plotLeft - dp(7f), baseline, axisTextPaint);
        }

        // X position is based on calendar day * 3 + slot, preserving real gaps.
        float[] xs = new float[count];
        float[] ys = new float[count];
        long firstOrdinal = ordinal(entries.get(0));
        long lastOrdinal = ordinal(entries.get(count - 1));
        for (int i = 0; i < count; i++) {
            WeightEntry entry = entries.get(i);
            double fraction = count == 1 || lastOrdinal == firstOrdinal
                    ? 0.5 : (ordinal(entry) - firstOrdinal) / (double) (lastOrdinal - firstOrdinal);
            xs[i] = plotLeft + (float) fraction * plotWidth;
            ys[i] = plotBottom - (float) ((entry.kg - yMin) / span) * plotHeight;
        }

        // Soft area fill and the main trend line.
        Path line = new Path();
        line.moveTo(xs[0], ys[0]);
        for (int i = 1; i < count; i++) {
            line.lineTo(xs[i], ys[i]);
        }
        if (count > 1) {
            Path area = new Path(line);
            area.lineTo(xs[count - 1], plotBottom);
            area.lineTo(xs[0], plotBottom);
            area.close();
            canvas.drawPath(area, fillPaint);
            canvas.drawPath(line, linePaint);
        }

        // Highlight the latest measurement, then draw the remaining points.
        canvas.drawCircle(xs[count - 1], ys[count - 1], dp(8.5f), haloPaint);
        float ringExtra = dp(1.6f);
        if (count <= 120) {
            float dotRadius = count <= 40 ? dp(3f) : dp(2.2f);
            for (int i = 0; i < count; i++) {
                canvas.drawCircle(xs[i], ys[i], dotRadius + ringExtra, dotRingPaint);
                canvas.drawCircle(xs[i], ys[i], dotRadius, dotPaint);
            }
        }
        float latestRadius = count <= 40 ? dp(4.2f) : dp(3.4f);
        canvas.drawCircle(xs[count - 1], ys[count - 1], latestRadius + ringExtra, dotRingPaint);
        canvas.drawCircle(xs[count - 1], ys[count - 1], latestRadius, dotPaint);

        drawDateLabels(canvas, xs, plotLeft, plotWidth, plotBottom);
    }

    private void drawDateLabels(Canvas canvas, float[] xs, float plotLeft,
                                float plotWidth, float plotBottom) {
        List<String> days = new ArrayList<>();
        List<Float> centers = new ArrayList<>();
        int start = 0;
        while (start < entries.size()) {
            int end = start + 1;
            while (end < entries.size() && entries.get(end).day.equals(entries.get(start).day)) {
                end++;
            }
            float sum = 0;
            for (int i = start; i < end; i++) {
                sum += xs[i];
            }
            days.add(entries.get(start).day);
            centers.add(sum / (end - start));
            start = end;
        }

        int dayCount = days.size();
        boolean withYear = DateLabels.year(days.get(0)) != DateLabels.year(days.get(dayCount - 1))
                || DateLabels.year(days.get(dayCount - 1)) != DateLabels.currentYear();
        String[] labels = new String[dayCount];
        float[] widths = new float[dayCount];
        axisTextPaint.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < dayCount; i++) {
            labels[i] = DateLabels.shortDate(days.get(i), withYear);
            widths[i] = axisTextPaint.measureText(labels[i]);
        }

        // Always label the first and last day. Then add up to two interior
        // labels near fixed fractions of the width, skipping any that would
        // collide with an already selected label.
        List<Integer> selected = new ArrayList<>();
        selected.add(0);
        if (dayCount > 1) {
            selected.add(dayCount - 1);
        }
        float[] targetFractions = {0.5f, 0.33f, 0.67f, 0.20f, 0.80f};
        for (float fraction : targetFractions) {
            if (selected.size() >= 4) {
                break;
            }
            float targetX = plotLeft + plotWidth * fraction;
            int best = -1;
            float bestDistance = Float.MAX_VALUE;
            for (int d = 0; d < dayCount; d++) {
                if (selected.contains(d) || isTooClose(d, selected, centers, widths)) {
                    continue;
                }
                float distance = Math.abs(centers.get(d) - targetX);
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = d;
                }
            }
            if (best >= 0) {
                selected.add(best);
            }
        }
        Collections.sort(selected);

        float baseline = plotBottom + dp(20f);
        for (int index : selected) {
            float halfWidth = widths[index] / 2f;
            float center = centers.get(index);
            center = Math.max(dp(2f) + halfWidth,
                    Math.min(getWidth() - dp(2f) - halfWidth, center));
            canvas.drawText(labels[index], center, baseline, axisTextPaint);
        }
    }

    private boolean isTooClose(int candidate, List<Integer> selected,
                               List<Float> centers, float[] widths) {
        for (int index : selected) {
            float minimumGap = (widths[candidate] + widths[index]) / 2f + dp(10f);
            if (Math.abs(centers.get(candidate) - centers.get(index)) < minimumGap) {
                return true;
            }
        }
        return false;
    }

    private static long ordinal(WeightEntry entry) {
        return (long) DateLabels.epochDay(entry.day) * 3L + (entry.slot - 1);
    }

    private static double niceStep(double value) {
        if (!(value > 0) || Double.isInfinite(value)) {
            return 0.1;
        }
        double exponent = Math.floor(Math.log10(value));
        double fraction = value / Math.pow(10, exponent);
        double nice;
        if (fraction < 1.5) {
            nice = 1;
        } else if (fraction < 3) {
            nice = 2;
        } else if (fraction < 7) {
            nice = 5;
        } else {
            nice = 10;
        }
        return nice * Math.pow(10, exponent);
    }

    private static double nextNiceStep(double step) {
        double exponent = Math.floor(Math.log10(step));
        double fraction = step / Math.pow(10, exponent);
        double nice = fraction < 1.5 ? 2 : (fraction < 3.5 ? 5 : 10);
        return nice * Math.pow(10, exponent);
    }

    private static double floorTo(double value, double step) {
        return Math.floor(value / step + 1e-9) * step;
    }

    private static double ceilTo(double value, double step) {
        return Math.ceil(value / step - 1e-9) * step;
    }

    private float dp(float value) {
        return value * density;
    }
}
