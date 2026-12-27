package com.fincket.app;

import android.os.Bundle;
import android.view.WindowManager;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;

/** The system owns biometric templates and device PIN verification. */
public final class UnlockActivity extends AppCompatActivity {
  static final int OPTIONS =
      BiometricManager.Authenticators.BIOMETRIC_WEAK
          | BiometricManager.Authenticators.DEVICE_CREDENTIAL;
  static final String ENABLE = "enable";
  private boolean running;

  @Override
  protected void onCreate(Bundle state) {
    super.onCreate(state);
    getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
    LinearLayout l = new LinearLayout(this);
    l.setOrientation(android.widget.LinearLayout.VERTICAL);
    l.setGravity(android.view.Gravity.CENTER);
    int margin = SmartUi.dp(this, 24);
    l.setPadding(margin, margin, margin, margin);
    SmartUi.screen(l);
    SmartUi.title(l, R.string.app_name);
    Button retry = SmartUi.button(this, R.layout.glass_action);
    retry.setText(R.string.unlock);
    SmartUi.add(l, retry);
    Button cancel = SmartUi.button(this, R.layout.glass_secondary);
    cancel.setText(android.R.string.cancel);
    SmartUi.add(l, cancel);
    setContentView(l);
    cancel.setOnClickListener(v -> exit());
    getOnBackPressedDispatcher()
        .addCallback(
            this,
            new androidx.activity.OnBackPressedCallback(true) {
              @Override
              public void handleOnBackPressed() {
                exit();
              }
            });
    BiometricPrompt prompt =
        new BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            new BiometricPrompt.AuthenticationCallback() {
              @Override
              public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                if (isFinishing()) return;
                if (getIntent().getBooleanExtra(ENABLE, false)) {
                  FincketApp.prefs(UnlockActivity.this).edit().putBoolean("lock", true).apply();
                  getSystemService(android.app.NotificationManager.class).cancelAll();
                }
                ProtectedActivity.authorize();
                finish();
              }

              @Override
              public void onAuthenticationError(int code, CharSequence reason) {
                running = false;
                retry.setEnabled(true);
                Toast.makeText(UnlockActivity.this, reason, Toast.LENGTH_SHORT).show();
              }
            });
    retry.setOnClickListener(
        v -> {
          if (running) return;
          running = true;
          retry.setEnabled(false);
          prompt.authenticate(
              new BiometricPrompt.PromptInfo.Builder()
                  .setTitle(getString(R.string.unlock))
                  .setAllowedAuthenticators(OPTIONS)
                  .build());
        });
    if (state == null) retry.performClick();
  }

  private void exit() {
    if (getIntent().getBooleanExtra(ENABLE, false)) finish();
    else finishAffinity();
  }
}
