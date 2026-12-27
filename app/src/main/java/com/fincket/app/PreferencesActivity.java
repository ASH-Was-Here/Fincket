package com.fincket.app;

import android.app.ActivityManager;
import android.content.*;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.biometric.BiometricManager;
import com.fincket.app.util.ExchangeRate;
import com.google.android.material.materialswitch.MaterialSwitch;

/** Local display choices and device security settings are not copied between installations. */
public class PreferencesActivity extends ProtectedActivity {
  private LinearLayout root;
  private SharedPreferences prefs;
  private TextView status;
  private MaterialSwitch lock;
  private LinearLayout group;
  private Button timeout;

  private int dp(int size) {
    return SmartUi.dp(this, size);
  }

  private void section(int title) {
    TextView header = new TextView(this);
    header.setText(title);
    header.setTextSize(15);
    header.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
    header.setTextColor(getColor(R.color.glass_action));
    header.setPaddingRelative(dp(5), dp(10), dp(5), dp(9));
    androidx.core.view.ViewCompat.setAccessibilityHeading(header, true);
    root.addView(header);
    group = new LinearLayout(this);
    group.setOrientation(LinearLayout.VERTICAL);
    group.setBackgroundResource(R.drawable.finance_panel);
    group.setClipToOutline(true);
    group.setElevation(dp(2));
    group.setDividerDrawable(androidx.appcompat.content.res.AppCompatResources.getDrawable(this, R.drawable.glass_divider));
    group.setShowDividers(LinearLayout.SHOW_DIVIDER_MIDDLE);
    group.setDividerPadding(dp(16));
    SmartUi.add(root, group);
  }

  @Override
  protected void onCreate(Bundle saved) {
    super.onCreate(saved);
    if (!contentReady) return;
    prefs = FincketApp.prefs(this);
    ScrollView scroll = new ScrollView(this);
    SmartUi.screen(scroll);
    SmartUi.insets(scroll);
    setContentView(scroll);
    root = new LinearLayout(this);
    root.setOrientation(android.widget.LinearLayout.VERTICAL);
    int pad = SmartUi.dp(this, 18);
    root.setPadding(pad, pad, pad, pad);
    scroll.addView(root);
    SmartUi.title(root, R.string.preferences);
    section(R.string.display_choice);
    action(
        R.string.phase3_91,
        () ->
            SmartUi.dialog(this)
                .setTitle(R.string.phase3_91)
                .setSingleChoiceItems(
                    new String[] {"English", "فارسی"},
                    ExchangeRate.english(this) ? 0 : 1,
                    (d, w) -> {
                      d.dismiss();
                      AppCompatDelegate.setApplicationLocales(
                          androidx.core.os.LocaleListCompat.forLanguageTags(w == 0 ? "en" : "fa"));
                    })
                .show());
    choice(
        "currency",
        R.string.currency_choice,
        new int[] {R.string.currency_auto, R.string.currency_toman, R.string.currency_usd});
    choice(
        "theme",
        R.string.theme_choice,
        new int[] {R.string.theme_system, R.string.theme_day, R.string.theme_dark});
    status = new TextView(this);
    status.setTextColor(getColor(R.color.text_secondary));
    status.setTextSize(14);
    status.setLineSpacing(dp(2), 1);
    status.setPaddingRelative(dp(17), dp(14), dp(17), dp(14));
    status.setBackgroundColor(getColor(R.color.glass_lens));
    status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
    group.addView(status);
    action(
        R.string.refresh_rate,
        () -> {
          status.setText(R.string.rate_loading);
          ExchangeRate.request(
              this,
              true,
              ok -> {
                if (ok) FincketApp.uiVersion++;
                if (!isDestroyed())
                  status.setText(ok ? ExchangeRate.status(this) : getString(R.string.rate_status_error,
                      ExchangeRate.status(this), getString(R.string.rate_error)));
              });
        });
    section(R.string.app_protection);
    lock = toggle("lock", R.string.lock_title);
    timeout =
        action(
            R.string.autolock,
            () -> {
              long[] times = {0, 60000, 300000};
              long t = prefs.getLong("timeout", 0);
              SmartUi.dialog(this)
                  .setTitle(R.string.autolock)
                  .setSingleChoiceItems(
                      new String[] {
                        getString(R.string.lock_now),
                        getString(R.string.lock_min),
                        getString(R.string.lock_five)
                      },
                      t == 0 ? 0 : t == 60000 ? 1 : 2,
                      (d, w) -> {
                        prefs.edit().putLong("timeout", times[w]).apply();
                        showTimeout();
                        d.dismiss();
                      })
                  .show();
            });
    action(
        R.string.android_channels,
        () -> {
          Intent settings =
              new Intent(
                  android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                  android.net.Uri.parse("package:" + getPackageName()));
          if (android.os.Build.VERSION.SDK_INT >= 26)
            settings =
                new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName());
          try {
            startActivity(settings);
          } catch (android.content.ActivityNotFoundException ignored) {
          }
        });
    toggle("mask", R.string.hide_home);
    toggle("secure", R.string.secure_window);
    toggle("private", R.string.private_notifications);
    section(R.string.help_section);
    info(R.string.about_title, R.string.about_text);
    info(R.string.guide, R.string.guide_text);
    info(R.string.privacy_settings, R.string.privacy_text);
    action(
        R.string.notices,
        () -> {
          try (java.io.InputStream in = getAssets().open("notices.txt")) {
            String text =
                new String(
                    com.fincket.app.util.LocalBackup.read(in, 120000),
                    java.nio.charset.StandardCharsets.UTF_8);
            SmartUi.dialog(this)
                .setTitle(R.string.notices)
                .setMessage(text)
                .setPositiveButton(android.R.string.ok, null)
                .show();
          } catch (java.io.IOException failure) {
            Toast.makeText(this, R.string.file_io, Toast.LENGTH_SHORT).show();
          }
        });
    action(
        R.string.erase,
        () ->
            SmartUi.dialog(this)
                .setTitle(R.string.erase)
                .setMessage(R.string.erase_warning)
                .setPositiveButton(R.string.erase_continue, (d, w) -> confirmErase())
                .setNegativeButton(android.R.string.cancel, null)
                .show());
  }

  @Override
  protected void onResume() {
    super.onResume();
    if (!contentReady) return;
    showTimeout();
    lock.setChecked(prefs.getBoolean("lock", false));
    status.setText(ExchangeRate.status(this));
  }

  private void info(int title, int msg) {
    action(
        title,
        () ->
            SmartUi.dialog(this)
                .setTitle(title)
                .setMessage(msg)
                .setPositiveButton(android.R.string.ok, null)
                .show());
  }

  private Button action(int title, Runnable run) {
    Button button = new Button(this);
    button.setBackgroundTintList(null);
    button.setBackgroundResource(R.drawable.glass_row);
    button.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
    button.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
    button.setMinHeight(dp(56));
    button.setTextSize(16);
    button.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
    button.setLetterSpacing(0);
    button.setSingleLine(false);
    button.setPaddingRelative(dp(16), dp(13), dp(14), dp(13));
    boolean destructive = title == R.string.erase;
    button.setTextColor(getColor(destructive ? R.color.expense_color : R.color.text_primary));
    Drawable lead = androidx.appcompat.content.res.AppCompatResources.getDrawable(this, symbol(title)).mutate();
    if (destructive) lead.setTint(getColor(R.color.expense_color));
    Drawable arrow = androidx.appcompat.content.res.AppCompatResources.getDrawable(this, R.drawable.ic_pref_next).mutate();
    arrow.setTint(getColor(R.color.text_secondary));
    button.setCompoundDrawablesRelativeWithIntrinsicBounds(
        lead, null, destructive ? null : arrow, null);
    button.setCompoundDrawablePadding(dp(12));
    button.setText(title);
    button.setAllCaps(false);
    button.setOnClickListener(v -> run.run());
    group.addView(button);
    return button;
  }

  private void choice(String key, int res, int[] choices) {
    String[] names = new String[choices.length];
    for (int i = 0; i < names.length; i++) names[i] = getString(choices[i]);
    Button b =
        action(
            res,
            () ->
                SmartUi.dialog(this)
                    .setTitle(res)
                    .setSingleChoiceItems(
                        names,
                        prefs.getInt(key, 0),
                        (d, w) -> {
                          d.dismiss();
                          if (w == prefs.getInt(key, 0)) return;
                          prefs.edit().putInt(key, w).apply();
                          FincketApp.uiVersion++;
                          if (key.equals("theme")) FincketApp.applyTheme(this);
                          recreate();
                        })
                    .show());
    withValue(b, res, names[prefs.getInt(key, 0)]);
  }

  private void showTimeout() {
    long t = prefs.getLong("timeout", 0);
    int value = t == 0 ? R.string.lock_now : t == 60000 ? R.string.lock_min : R.string.lock_five;
    withValue(timeout, R.string.autolock, getString(value));
  }

  private void withValue(Button button, int res, String value) {
    String title = getString(res);
    SpannableString label = new SpannableString(title + "\n" + value);
    int start = title.length() + 1;
    label.setSpan(
        new RelativeSizeSpan(.88f), start, label.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    label.setSpan(
        new ForegroundColorSpan(getColor(R.color.text_secondary)),
        start,
        label.length(),
        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    button.setText(label);
  }

  private static int symbol(int title) {
    if (title == R.string.phase3_91) return R.drawable.ic_pref_language;
    if (title == R.string.currency_choice) return R.drawable.ic_pref_cash;
    if (title == R.string.theme_choice) return R.drawable.ic_pref_light;
    if (title == R.string.refresh_rate) return R.drawable.ic_pref_refresh;
    if (title == R.string.autolock) return R.drawable.ic_pref_time;
    if (title == R.string.android_channels) return R.drawable.ic_pref_notify;
    if (title == R.string.guide) return R.drawable.ic_pref_book;
    if (title == R.string.privacy_settings) return R.drawable.ic_pref_shield;
    if (title == R.string.notices) return R.drawable.ic_pref_code;
    if (title == R.string.erase) return R.drawable.ic_pref_trash;
    return R.drawable.ic_pref_info;
  }

  private MaterialSwitch toggle(String key, int label) {
    MaterialSwitch box = new MaterialSwitch(this);
    box.setBackgroundResource(R.drawable.glass_row);
    box.setTextColor(getColor(R.color.text_primary));
    box.setTextSize(16);
    box.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
    box.setSingleLine(false);
    box.setSwitchPadding(dp(12));
    box.setPaddingRelative(dp(16), dp(12), dp(14), dp(12));
    box.setMinHeight(dp(60));
    box.setText(label);
    box.setChecked(prefs.getBoolean(key, false));
    group.addView(box);
    box.setOnClickListener(
        v -> {
          if (key.equals("lock") && box.isChecked()) {
            box.setChecked(false);
            if (BiometricManager.from(this).canAuthenticate(UnlockActivity.OPTIONS)
                != BiometricManager.BIOMETRIC_SUCCESS) {
              Toast.makeText(this, R.string.lock_missing, Toast.LENGTH_LONG).show();
              return;
            }
            startActivity(
                new Intent(this, UnlockActivity.class).putExtra(UnlockActivity.ENABLE, true));
            return;
          }
          prefs.edit().putBoolean(key, box.isChecked()).apply();
          FincketApp.uiVersion++;
          if (key.equals("private") && box.isChecked())
            getSystemService(android.app.NotificationManager.class).cancelAll();
          if (key.equals("secure") || key.equals("lock")) recreate();
        });
    return box;
  }

  private void confirmErase() {
    EditText confirm = SmartUi.field(this);
    confirm.setHint("DELETE");
    confirm.setSaveEnabled(false);
    SmartUi.dialog(this)
        .setTitle(R.string.erase)
        .setMessage(R.string.erase_code)
        .setView(confirm)
        .setNegativeButton(android.R.string.cancel, null)
        .setPositiveButton(
            R.string.erase,
            (d, w) -> {
              if (!"DELETE".equals(confirm.getText().toString().trim())) return;
              try {
                if (getSystemService(ActivityManager.class).clearApplicationUserData()) return;
              } catch (RuntimeException ignored) {
              }
              Toast.makeText(this, R.string.erase_failed, Toast.LENGTH_LONG).show();
            })
        .show();
  }
}
