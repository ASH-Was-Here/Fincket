package com.fincket.app;

import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;

/** Covers every entry point, including activities opened directly from a notification. */
public abstract class ProtectedActivity extends AppCompatActivity {
  private static int visible;
  private static long leftAt = -1;
  static boolean unlocked;
  protected boolean contentReady;
  private boolean restarting;
  private boolean awaitingUnlock;

  private void restartOnce() {
    if (!restarting && !isFinishing()) {
      restarting = true;
      recreate();
    }
  }

  private boolean needsAuth() {
    return FincketApp.prefs(this).getBoolean("lock", false) && !unlocked;
  }

  private void protect() {
    boolean secure =
        FincketApp.prefs(this).getBoolean("secure", false)
            || FincketApp.prefs(this).getBoolean("lock", false);
    if (secure) getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
    else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
    if (android.os.Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(!secure);
  }

  @Override
  protected void onCreate(Bundle state) {
    super.onCreate(state);
    protect();
    contentReady = Boolean.TRUE.equals(FincketApp.ready.getValue()) && !needsAuth();
    if (!contentReady) {
      TextView view = new TextView(this);
      SmartUi.screen(view);
      view.setGravity(android.view.Gravity.CENTER);
      view.setText(R.string.app_name);
      setContentView(view);
      FincketApp.ready.observe(
          this,
          ok -> {
            if (!ok) view.setText(R.string.storage_unavailable);
            else if (!needsAuth()) restartOnce();
          });
    }
  }

  @Override
  protected void onStart() {
    super.onStart();
    protect();
    if (visible++ == 0
        && leftAt >= 0
        && SystemClock.elapsedRealtime() - leftAt >= FincketApp.prefs(this).getLong("timeout", 0L))
      unlocked = false;
    leftAt = -1;
    if (needsAuth()) {
      awaitingUnlock = true;
      getWindow().getDecorView().setVisibility(View.INVISIBLE);
      startActivity(new android.content.Intent(this, UnlockActivity.class));
    } else {
      if (awaitingUnlock && !contentReady && Boolean.TRUE.equals(FincketApp.ready.getValue()))
        restartOnce();
      awaitingUnlock = false;
      getWindow().getDecorView().setVisibility(View.VISIBLE);
    }
  }

  @Override
  protected void onStop() {
    if (--visible == 0 && !isChangingConfigurations()) leftAt = SystemClock.elapsedRealtime();
    if (FincketApp.prefs(this).getBoolean("lock", false))
      getWindow().getDecorView().setVisibility(View.INVISIBLE);
    super.onStop();
  }

  static void authorize() {
    unlocked = true;
    leftAt = -1;
  }
}
