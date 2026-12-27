package com.qingji.weightlog;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

/** Friendly empty state, reused by both history and chart modes. */
final class EmptyCard {
    private final LayoutInflater inflater;

    EmptyCard(Context context) {
        this.inflater = LayoutInflater.from(context);
    }

    View create(int titleRes, int subtitleRes, ViewGroup parent) {
        View root = inflater.inflate(R.layout.item_empty, parent, false);
        ((TextView) root.findViewById(R.id.emptyTitle)).setText(titleRes);
        ((TextView) root.findViewById(R.id.emptySubtitle)).setText(subtitleRes);
        return root;
    }
}
