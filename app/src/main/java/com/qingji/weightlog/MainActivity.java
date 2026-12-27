package com.qingji.weightlog;

import android.app.Activity;
import android.database.sqlite.SQLiteException;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.util.SparseArray;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The whole app: one page, one database, no library dependencies.
 *
 * Everything lives in one ScrollView: editor, history controls, and a content
 * column that switches between day cards, an empty state and the trend chart.
 * Keeping the fields out of a ListView avoids its focus quirks with EditTexts.
 */
public final class MainActivity extends Activity {
    private static final String TAG = "WeightLog";
    private static final String KEY_CHART_MODE = "chart_mode";
    private static final String KEY_TODAY = "today_key";
    private static final String KEY_INPUTS = "inputs";

    private ScrollView scrollView;
    private LinearLayout historyContent;
    private TextView todayLabel;
    private TextView historySummary;
    private Button saveButton;
    private Button modeButton;
    private EditText[] inputs;

    private WeightDb db;
    private DayCard dayCard;
    private ChartCard chartCard;
    private EmptyCard emptyCard;

    private final List<WeightEntry> entries = new ArrayList<>();
    private final List<DayRecord> days = new ArrayList<>();
    private boolean chartMode;
    private String todayKey;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        scrollView = findViewById(R.id.scroll);
        historyContent = findViewById(R.id.historyContent);
        db = new WeightDb(this);

        todayLabel = findViewById(R.id.todayLabel);
        historySummary = findViewById(R.id.historySummary);
        saveButton = findViewById(R.id.saveButton);
        modeButton = findViewById(R.id.modeButton);
        inputs = new EditText[]{
                findViewById(R.id.input1),
                findViewById(R.id.input2),
                findViewById(R.id.input3)
        };

        dayCard = new DayCard(this);
        chartCard = new ChartCard(this);
        emptyCard = new EmptyCard(this);

        setupInputs();
        todayKey = DateLabels.todayKey();
        loadTodayFields();
        if (savedInstanceState != null) {
            chartMode = savedInstanceState.getBoolean(KEY_CHART_MODE, false);
            String savedToday = savedInstanceState.getString(KEY_TODAY);
            if (todayKey.equals(savedToday)) {
                String[] savedInputs = savedInstanceState.getStringArray(KEY_INPUTS);
                if (savedInputs != null && savedInputs.length == inputs.length) {
                    for (int i = 0; i < inputs.length; i++) {
                        inputs[i].setText(savedInputs[i]);
                    }
                }
            }
        }

        saveButton.setOnClickListener(v -> saveToday());
        modeButton.setOnClickListener(v -> toggleMode());
        refreshData();
    }

    private void setupInputs() {
        for (final EditText input : inputs) {
            input.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                }

                @Override
                public void afterTextChanged(Editable s) {
                    if (input.getError() != null) {
                        input.setError(null);
                    }
                }
            });
        }
        inputs[2].setOnEditorActionListener((view, actionId, event) -> {
            boolean hardwareEnter = event != null
                    && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_DOWN;
            if (actionId == EditorInfo.IME_ACTION_DONE
                    || actionId == EditorInfo.IME_ACTION_GO || hardwareEnter) {
                saveToday();
                return true;
            }
            return false;
        });
    }

    private void loadTodayFields() {
        double[] values = db.getDay(todayKey);
        for (int i = 0; i < inputs.length; i++) {
            inputs[i].setText(Double.isNaN(values[i]) ? "" : WeightFormat.editable(values[i]));
        }
    }

    private void saveToday() {
        SparseArray<Double> values = new SparseArray<>();
        EditText firstInvalid = null;
        for (int i = 0; i < inputs.length; i++) {
            inputs[i].setError(null);
            String raw = inputs[i].getText().toString().trim();
            if (raw.isEmpty()) {
                continue;
            }
            Double kg = WeightFormat.parse(raw);
            if (kg == null) {
                inputs[i].setError(getString(R.string.error_weight));
                if (firstInvalid == null) {
                    firstInvalid = inputs[i];
                }
            } else {
                values.put(i + 1, kg);
            }
        }
        if (firstInvalid != null) {
            firstInvalid.requestFocus();
            return;
        }
        if (values.size() == 0) {
            inputs[0].setError(getString(R.string.error_empty));
            inputs[0].requestFocus();
            return;
        }

        try {
            db.replaceDay(todayKey, values);
        } catch (SQLiteException e) {
            Log.e(TAG, "Could not save today's measurements", e);
            Toast.makeText(this, R.string.error_save, Toast.LENGTH_SHORT).show();
            return;
        }

        for (int i = 0; i < inputs.length; i++) {
            Double kg = values.get(i + 1);
            inputs[i].setText(kg == null ? "" : WeightFormat.editable(kg));
        }
        refreshData();
        clearFocusAndKeyboard();
        Toast.makeText(this, getString(R.string.toast_saved, values.size()),
                Toast.LENGTH_SHORT).show();
    }

    private void refreshData() {
        entries.clear();
        entries.addAll(db.getAllEntries());

        Map<String, double[]> byDay = new LinkedHashMap<>();
        for (WeightEntry entry : entries) {
            double[] dayValues = byDay.get(entry.day);
            if (dayValues == null) {
                dayValues = new double[]{Double.NaN, Double.NaN, Double.NaN};
                byDay.put(entry.day, dayValues);
            }
            dayValues[entry.slot - 1] = entry.kg;
        }
        days.clear();
        List<String> dayKeys = new ArrayList<>(byDay.keySet());
        for (int i = dayKeys.size() - 1; i >= 0; i--) {
            String day = dayKeys.get(i);
            days.add(new DayRecord(day, byDay.get(day)));
        }

        todayLabel.setText(DateLabels.dayTitle(todayKey, todayKey));
        if (entries.isEmpty()) {
            historySummary.setText(R.string.summary_empty);
        } else {
            historySummary.setText(getString(R.string.history_summary,
                    days.size(), entries.size()));
        }
        updateModeUi();
        renderContent();
    }

    /**
     * Rebuilds the content below the history header. The header and footer are
     * part of the same ScrollView, so switching modes never moves them.
     */
    private void renderContent() {
        int previousScroll = scrollView.getScrollY();
        historyContent.removeAllViews();
        if (entries.isEmpty()) {
            int title = chartMode ? R.string.empty_chart_title : R.string.empty_list_title;
            int subtitle = chartMode
                    ? R.string.empty_chart_subtitle : R.string.empty_list_subtitle;
            historyContent.addView(emptyCard.create(title, subtitle, historyContent));
        } else if (chartMode) {
            historyContent.addView(chartCard.create(entries, historyContent));
        } else {
            for (DayRecord day : days) {
                historyContent.addView(dayCard.create(day, todayKey, historyContent));
            }
        }
        if (previousScroll > 0) {
            scrollView.post(() -> scrollView.scrollTo(0, previousScroll));
        }
    }

    private void updateModeUi() {
        modeButton.setText(chartMode ? R.string.mode_list : R.string.mode_chart);
        modeButton.setActivated(chartMode);
    }

    private void toggleMode() {
        chartMode = !chartMode;
        updateModeUi();
        renderContent();
    }

    private void clearFocusAndKeyboard() {
        InputMethodManager keyboard =
                (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (keyboard != null) {
            keyboard.hideSoftInputFromWindow(scrollView.getWindowToken(), 0);
        }
        View focus = getCurrentFocus();
        if (focus instanceof EditText) {
            focus.clearFocus();
            // Keep keyboard focus off the fields after a save; otherwise
            // Android may hand it to a neighbouring EditText when the IME
            // disappears. Do not clear focus from the non-editable page root.
            scrollView.requestFocus();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Handle crossing midnight while the app was in the background.
        String currentDay = DateLabels.todayKey();
        if (todayKey != null && !todayKey.equals(currentDay)) {
            todayKey = currentDay;
            loadTodayFields();
            refreshData();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        String[] values = new String[inputs.length];
        for (int i = 0; i < inputs.length; i++) {
            values[i] = inputs[i].getText().toString();
        }
        outState.putStringArray(KEY_INPUTS, values);
        outState.putString(KEY_TODAY, todayKey);
        outState.putBoolean(KEY_CHART_MODE, chartMode);
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onDestroy() {
        if (db != null) {
            db.close();
        }
        super.onDestroy();
    }
}
