package com.fincket.app.util;

import com.fincket.app.SmartUi;
import android.content.Context;
import android.icu.util.Calendar;
import android.icu.util.ULocale;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import com.fincket.app.R;
import java.text.SimpleDateFormat;
import java.util.Locale;

public final class PersianDatePicker {
  private PersianDatePicker() {}

  public interface Callback {
    void selected(String iso);
  }

  public static void show(Context context, String iso, Callback callback) {
    Calendar cal = Calendar.getInstance(new ULocale("fa_IR@calendar=persian"));
    SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
    format.setLenient(false);
    try {
      cal.setTime(format.parse(DateKey.normalize(iso)));
    } catch (Exception ignored) {
    }
    LinearLayout row = new LinearLayout(context);
    row.setOrientation(LinearLayout.HORIZONTAL);
    row.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_LTR);
    NumberPicker year =
        picker(
            row,
            Math.min(1200, cal.get(Calendar.YEAR)),
            Math.max(1600, cal.get(Calendar.YEAR)),
            cal.get(Calendar.YEAR));
    NumberPicker month = picker(row, 1, 12, cal.get(Calendar.MONTH) + 1);
    NumberPicker day =
        picker(row, 1, cal.getActualMaximum(Calendar.DAY_OF_MONTH), cal.get(Calendar.DAY_OF_MONTH));
    Runnable refresh =
        () -> {
          cal.clear();
          cal.set(year.getValue(), month.getValue() - 1, 1);
          day.setMaxValue(cal.getActualMaximum(Calendar.DAY_OF_MONTH));
        };
    year.setOnValueChangedListener((p, o, n) -> refresh.run());
    month.setOnValueChangedListener((p, o, n) -> refresh.run());
    SmartUi.dialog(context)
        .setTitle(R.string.p4_persian_date)
        .setView(row)
        .setNegativeButton(android.R.string.cancel, null)
        .setPositiveButton(
            android.R.string.ok,
            (d, w) -> {
              year.clearFocus();
              month.clearFocus();
              day.clearFocus();
              refresh.run();
              cal.clear();
              cal.set(year.getValue(), month.getValue() - 1, day.getValue());
              callback.selected(format.format(cal.getTime()));
            })
        .show();
  }

  private static NumberPicker picker(LinearLayout row, int min, int max, int value) {
    NumberPicker p = new NumberPicker(row.getContext());
    p.setMinValue(min);
    p.setMaxValue(max);
    p.setValue(value);
    p.setWrapSelectorWheel(false);
    row.addView(p, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
    return p;
  }
}
