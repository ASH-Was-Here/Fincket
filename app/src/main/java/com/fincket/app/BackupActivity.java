package com.fincket.app;

import android.os.Bundle;
import android.text.InputType;
import android.widget.*;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.lifecycle.ViewModelProvider;
import com.fincket.app.viewmodel.BackupViewModel;

public class BackupActivity extends ProtectedActivity {
  private BackupViewModel model;
  private final ActivityResultLauncher<String> save =
      registerForActivityResult(
          new ActivityResultContracts.CreateDocument("application/octet-stream"),
          uri -> model.run(uri, false));
  private final ActivityResultLauncher<String[]> open =
      registerForActivityResult(
          new ActivityResultContracts.OpenDocument(), uri -> model.run(uri, true));

  @Override
  public void onCreate(Bundle b) {
    super.onCreate(b);
    model = new ViewModelProvider(this).get(BackupViewModel.class);
    if (!contentReady) return;
    ScrollView scroll = new ScrollView(this);
    SmartUi.screen(scroll);
    SmartUi.insets(scroll);
    setContentView(scroll);
    LinearLayout l = new LinearLayout(this);
    l.setOrientation(android.widget.LinearLayout.VERTICAL);
    int pad = SmartUi.dp(this, 20);
    l.setPadding(pad, pad, pad, pad);
    scroll.addView(l);
    SmartUi.title(l, R.string.backup_title);
    TextView status = new TextView(this);
    SmartUi.panel(status, 0);
    SmartUi.add(l, status);
    Button export = SmartUi.button(this, R.layout.glass_action);
    export.setText(R.string.backup_export);
    SmartUi.add(l, export);
    Button restore = SmartUi.button(this, R.layout.glass_secondary);
    restore.setText(R.string.backup_restore);
    SmartUi.add(l, restore);
    export.setOnClickListener(v -> ask(false));
    restore.setOnClickListener(
        v ->
            SmartUi.dialog(this)
                .setMessage(R.string.backup_replace)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (d, w) -> ask(true))
                .show());
    androidx.activity.OnBackPressedCallback block =
        new androidx.activity.OnBackPressedCallback(false) {
          @Override
          public void handleOnBackPressed() {
            Toast.makeText(BackupActivity.this, R.string.operation_busy, Toast.LENGTH_SHORT).show();
          }
        };
    getOnBackPressedDispatcher().addCallback(this, block);
    model
        .status()
        .observe(
            this,
            message -> {
              boolean busy = message == R.string.backup_working;
              boolean available = android.os.Build.VERSION.SDK_INT >= 26;
              block.setEnabled(busy);
              export.setEnabled(available && !busy);
              restore.setEnabled(available && !busy);
              status.setText(available ? message : R.string.backup_min);
            });
  }

  private void ask(boolean restoring) {
    EditText e = SmartUi.field(this);
    e.setSaveEnabled(false);
    e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
    androidx.appcompat.app.AlertDialog dialog =
        SmartUi.dialog(this)
            .setTitle(R.string.backup_password)
            .setView(e)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok, null)
            .create();
    dialog.setOnDismissListener(d -> e.getText().clear());
    dialog.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
    dialog.show();
    dialog
        .getButton(-1)
        .setOnClickListener(
            v -> {
              if (e.length() < 8) {
                e.setError(getString(R.string.backup_password));
                return;
              }
              char[] p = new char[e.length()];
              e.getText().getChars(0, e.length(), p, 0);
              model.stage(p);
              dialog.dismiss();
              try {
                if (restoring) open.launch(new String[] {"*/*"});
                else save.launch("Fincket.pfb");
              } catch (RuntimeException failure) {
                model.clear();
                Toast.makeText(this, R.string.file_permission, Toast.LENGTH_LONG).show();
              }
            });
  }
}
