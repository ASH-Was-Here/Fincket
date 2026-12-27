package com.fincket.app;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.lifecycle.ViewModelProvider;
import com.fincket.app.util.ReportClient;
import com.fincket.app.viewmodel.ReportViewModel;

public class ReportProblemActivity extends ProtectedActivity {
  private EditText body;
  private boolean confirming;

  @Override
  protected void onCreate(Bundle saved) {
    super.onCreate(saved);
    if (!contentReady) return;
    setContentView(R.layout.activity_report_problem);
    setTitle(R.string.report_title);
    SmartUi.insets(findViewById(R.id.reportRoot));
    body = findViewById(R.id.reportBody);
    Button send = findViewById(R.id.reportSend);
    TextView status = findViewById(R.id.reportStatus);
    String endpoint = getString(R.string.report_endpoint).trim();
    boolean configured = ReportClient.configured(endpoint);
    ReportViewModel model = new ViewModelProvider(this).get(ReportViewModel.class);
    findViewById(R.id.reportBack).setOnClickListener(v -> finish());
    findViewById(R.id.reportCopy)
        .setOnClickListener(
            v -> {
              String text = validated();
              if (text.isEmpty()) return;
              ClipboardManager clipboard = getSystemService(ClipboardManager.class);
              if (clipboard != null) {
                ClipData clip = ClipData.newPlainText("Fincket Report", text);
                android.os.PersistableBundle options = new android.os.PersistableBundle();
                options.putBoolean("android.content.extra.IS_SENSITIVE", true);
                clip.getDescription().setExtras(options);
                clipboard.setPrimaryClip(clip);
                Toast.makeText(this, R.string.report_copied, Toast.LENGTH_SHORT).show();
              }
            });
    send.setEnabled(configured);
    send.setOnClickListener(
        v -> {
          if (!configured || confirming) return;
          String text = validated();
          if (text.isEmpty()) return;
          confirming = true;
          SmartUi.dialog(this)
              .setTitle(R.string.report_confirm)
              .setMessage(text)
              .setNegativeButton(android.R.string.cancel, null)
              .setPositiveButton(
                  R.string.report_send, (dialog, which) -> model.send(endpoint, text))
              .setOnDismissListener(dialog -> confirming = false)
              .show();
        });
    model
        .state()
        .observe(
            this,
            result -> {
              boolean busy = result == ReportClient.Result.SENDING;
              body.setEnabled(!busy);
              send.setEnabled(configured && !busy);
              switch (result) {
                case SENDING:
                  status.setText(R.string.report_busy);
                  break;
                case LIMITED:
                  status.setText(R.string.report_limit);
                  break;
                case MISCONFIGURED:
                  status.setText(R.string.report_unavailable);
                  break;
                case UNCERTAIN:
                  status.setText(R.string.report_uncertain);
                  break;
                case ERROR:
                  status.setText(
                      com.fincket.app.util.ExchangeRate.connected(this)
                          ? R.string.report_error
                          : R.string.report_offline);
                  break;
                case ACCEPTED:
                  body.setText("");
                  model.clearAccepted();
                  Toast.makeText(this, R.string.report_success, Toast.LENGTH_LONG).show();
                  finish();
                  break;
                default:
                  status.setText(
                      configured
                          ? R.string.report_ready
                          : endpoint.isEmpty() ? R.string.report_off : R.string.report_unavailable);
              }
            });
  }

  private String validated() {
    String text = body.getText().toString().trim();
    if (text.isEmpty()) body.setError(getString(R.string.report_empty));
    return text;
  }
}
