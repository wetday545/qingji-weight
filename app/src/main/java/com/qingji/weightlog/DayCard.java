package com.qingji.weightlog;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

/** Builds one history card. History is part of the single scrolling page. */
final class DayCard {
    private final Context context;
    private final LayoutInflater inflater;

    DayCard(Context context) {
        this.context = context;
        this.inflater = LayoutInflater.from(context);
    }

    View create(DayRecord record, String todayKey, ViewGroup parent) {
        View root = inflater.inflate(R.layout.item_day, parent, false);
        ((TextView) root.findViewById(R.id.dayTitle))
                .setText(DateLabels.dayTitle(record.day, todayKey));
        TextView average = root.findViewById(R.id.dayAverage);
        if (record.count() > 1) {
            average.setText(context.getString(R.string.day_average,
                    WeightFormat.oneDecimal(record.average())));
        } else {
            average.setText(R.string.day_single);
        }
        bindValue(root, R.id.weight1, record.kg[0], R.string.slot_1);
        bindValue(root, R.id.weight2, record.kg[1], R.string.slot_2);
        bindValue(root, R.id.weight3, record.kg[2], R.string.slot_3);
        return root;
    }

    private void bindValue(View root, int viewId, double kg, int slotLabel) {
        TextView view = root.findViewById(viewId);
        String slot = context.getString(slotLabel);
        if (Double.isNaN(kg)) {
            view.setText(R.string.value_missing);
            view.setTextColor(context.getColor(R.color.text_secondary));
            view.setContentDescription(context.getString(R.string.a11y_slot_value,
                    slot, context.getString(R.string.a11y_missing)));
        } else {
            String value = WeightFormat.readable(kg);
            view.setText(context.getString(R.string.value_kg, value));
            view.setTextColor(context.getColor(R.color.text_primary));
            view.setContentDescription(context.getString(R.string.a11y_slot_value,
                    slot, context.getString(R.string.a11y_value, value)));
        }
    }
}
