package com.fincket.app;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.*;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public final class SmartUi {
  private SmartUi() {}

  static int dp(Context c, int n) {
    return Math.round(n * c.getResources().getDisplayMetrics().density);
  }

  static int color(Context c, int id) {
    return c.getColor(id);
  }

  static void screen(View v) {
    v.setBackgroundResource(R.drawable.glass_backdrop);
  }

  public static MaterialAlertDialogBuilder dialog(Context c) {
    return new MaterialAlertDialogBuilder(c).setBackground(androidx.appcompat.content.res.AppCompatResources.getDrawable(c, R.drawable.glass_alert));
  }

  static void panel(View v, int accent) {
    Context c = v.getContext();
    if (v instanceof EditText) {
      v.setBackgroundTintList(null);
      v.setBackgroundResource(R.drawable.glass_field);
    } else {
      GradientDrawable surface =
          (GradientDrawable) androidx.appcompat.content.res.AppCompatResources.getDrawable(c, R.drawable.finance_panel).mutate();
      if (accent != 0) surface.setStroke(dp(c, 2), accent);
      v.setBackground(surface);
      v.setElevation(dp(c, 2));
    }
    int pad = dp(c, 16);
    v.setPadding(pad, pad, pad, pad);
  }

  static EditText field(Context c) {
    EditText input = new EditText(c);
    input.setBackgroundTintList(null);
    input.setBackgroundResource(R.drawable.glass_field);
    input.setMinHeight(dp(c, 50));
    input.setPaddingRelative(dp(c, 14), dp(c, 10), dp(c, 14), dp(c, 10));
    input.setTextColor(color(c, R.color.text_primary));
    input.setHintTextColor(color(c, R.color.text_secondary));
    input.setTextSize(16);
    return input;
  }

  static Button button(Context c, int layout) {
    return (Button) LayoutInflater.from(c).inflate(layout, null, false);
  }

  static Button cardAction(Context c, int label) {
    boolean primary =
        label == R.string.debt_pay
            || label == R.string.goal_deposit
            || label == R.string.settlement_run
            || label == R.string.settlement_title;
    return button(
        c,
        label == R.string.debt_delete
            ? R.layout.glass_danger
            : primary ? R.layout.glass_action : R.layout.glass_secondary);
  }

  static ProgressBar meter(Context c) {
    ProgressBar bar = new ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
    bar.setProgressDrawable(androidx.appcompat.content.res.AppCompatResources.getDrawable(c, R.drawable.glass_meter));
    bar.setPadding(0, dp(c, 5), 0, dp(c, 5));
    bar.setMinimumHeight(dp(c, 18));
    return bar;
  }

  static void add(LinearLayout parent, View child) {
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
    lp.bottomMargin = dp(parent.getContext(), 12);
    parent.addView(child, lp);
  }

  static void text(TextView t, boolean heading) {
    t.setTextColor(color(t.getContext(), R.color.smart_text));
    if (heading) {
      t.setTypeface(null, Typeface.BOLD);
      t.setTextSize(20);
    }
  }

  static void insets(View v) {
    androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(
        v,
        (view, insets) -> {
          androidx.core.graphics.Insets i =
              insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars());
          view.setPadding(i.left, i.top, i.right, i.bottom);
          return insets;
        });
  }

  static void title(LinearLayout root, int res) {
    TextView t = new TextView(root.getContext());
    t.setText(res);
    text(t, true);
    t.setTextSize(26);
    t.setPadding(0, dp(root.getContext(), 4), 0, dp(root.getContext(), 4));
    add(root, t);
  }
}
