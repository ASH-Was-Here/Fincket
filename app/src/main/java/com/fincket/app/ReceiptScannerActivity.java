package com.fincket.app;

import android.content.Intent;
import android.graphics.*;
import android.net.Uri;
import android.os.Bundle;
import android.widget.*;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import com.fincket.app.data.database.AppDatabase;
import com.fincket.app.data.entity.Receipt;
import com.fincket.app.ocr.ReceiptParser;
import com.googlecode.tesseract.android.TessBaseAPI;
import java.io.*;
import java.util.concurrent.*;

public class ReceiptScannerActivity extends ProtectedActivity {
  private final ExecutorService worker = Executors.newSingleThreadExecutor();
  private volatile boolean closed;
  private EditText raw;
  private TextView status;
  private Button scan, camera, review;
  private ImageView preview;
  private Button history;
  private final ActivityResultLauncher<String> gallery =
      registerForActivityResult(
          new ActivityResultContracts.GetContent(),
          u -> {
            if (u != null && contentReady) process(u, false);
          });
  private final ActivityResultLauncher<Uri> capture =
      registerForActivityResult(
          new ActivityResultContracts.TakePicture(),
          ok -> {
            if (ok && contentReady) process(cameraUri(), true);
            else cameraFile().delete();
          });

  private File cameraFile() {
    File d = new File(getCacheDir(), "receipt_capture");
    d.mkdirs();
    return new File(d, "receipt-camera.jpg");
  }

  private Uri cameraUri() {
    return androidx.core.content.FileProvider.getUriForFile(
        this, getPackageName() + ".receiptfiles", cameraFile());
  }

  @Override
  public void onCreate(Bundle b) {
    super.onCreate(b);
    if (!contentReady) return;
    ScrollView scroll = new ScrollView(this);
    LinearLayout root = new LinearLayout(this);
    root.setOrientation(android.widget.LinearLayout.VERTICAL);
    int pad = SmartUi.dp(this, 16);
    root.setPadding(pad, pad, pad, pad);
    scroll.addView(root);
    SmartUi.screen(scroll);
    SmartUi.insets(scroll);
    setContentView(scroll);
    SmartUi.title(root, R.string.receipt_title);
    scan = SmartUi.button(this, R.layout.glass_secondary);
    scan.setText(R.string.receipt_gallery);
    root.addView(scan);
    camera = SmartUi.button(this, R.layout.glass_action);
    camera.setText(R.string.receipt_camera);
    root.addView(camera);
    preview = new ImageView(this);
    preview.setAdjustViewBounds(true);
    preview.setScaleType(ImageView.ScaleType.FIT_CENTER);
    SmartUi.panel(preview, 0);
    root.addView(preview, new LinearLayout.LayoutParams(-1, SmartUi.dp(this, 240)));
    status = new TextView(this);
    SmartUi.text(status, false);
    SmartUi.add(root, status);
    raw = new EditText(this);
    raw.setHint(R.string.receipt_text);
    raw.setMinLines(5);
    SmartUi.panel(raw, 0);
    SmartUi.text(raw, false);
    SmartUi.add(root, raw);
    review = SmartUi.button(this, R.layout.glass_action);
    review.setText(R.string.receipt_review);
    root.addView(review);
    history = SmartUi.button(this, R.layout.glass_secondary);
    history.setText(R.string.receipt_history);
    root.addView(history);
    history.setOnClickListener(v -> startActivity(new Intent(this, ReceiptHistoryActivity.class)));
    scan.setOnClickListener(v -> gallery.launch("image/*"));
    camera.setOnClickListener(
        v -> {
          try {
            capture.launch(cameraUri());
          } catch (Exception e) {
            status.setText(R.string.receipt_error);
          }
        });
    review.setOnClickListener(v -> review());
  }

  private void busy(boolean b) {
    scan.setEnabled(!b);
    camera.setEnabled(!b);
    review.setEnabled(!b);
    status.setText(b ? R.string.receipt_working : R.string.receipt_check);
  }

  private void process(Uri uri, boolean captured) {
    long revision = FincketApp.revision;
    busy(true);
    preview.setImageDrawable(null);
    raw.setText("");
    worker.execute(
        () -> {
          Bitmap bitmap = null;
          TessBaseAPI api = null;
          try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
              BitmapFactory.decodeStream(in, null, o);
            }
            if (o.outWidth <= 0 || o.outHeight <= 0) throw new IOException("Invalid image");
            int sample = 1;
            while (Math.max(o.outWidth, o.outHeight) / sample > 2400) sample *= 2;
            o.inJustDecodeBounds = false;
            o.inSampleSize = sample;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
              bitmap = BitmapFactory.decodeStream(in, null, o);
            }
            if (bitmap == null) throw new IOException();
            try (InputStream in = getContentResolver().openInputStream(uri)) {
              androidx.exifinterface.media.ExifInterface ex = new androidx.exifinterface.media.ExifInterface(in);
              int angle = ex.getAttributeInt(androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION, 1);
              int deg = angle == 6 ? 90 : angle == 3 ? 180 : angle == 8 ? 270 : 0;
              if (deg != 0) {
                Matrix m = new Matrix();
                m.postRotate(deg);
                Bitmap rotated =
                    Bitmap.createBitmap(
                        bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), m, true);
                if (rotated != bitmap) bitmap.recycle();
                bitmap = rotated;
              }
            } catch (Exception ignored) {
            }
            File dir = new File(getFilesDir(), "ocr/tessdata");
            dir.mkdirs();
            for (String lang : new String[] {"fas", "eng", "ara"}) {
              File f = new File(dir, lang + ".traineddata");
              if (!f.exists()) {
                File tmp = new File(dir, lang + ".tmp");
                try (InputStream in = getAssets().open("tessdata/" + lang + ".traineddata");
                    OutputStream out = new FileOutputStream(tmp)) {
                  byte[] buf = new byte[8192];
                  int n;
                  while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
                }
                if (!tmp.renameTo(f)) throw new IOException();
              }
            }
            api = new TessBaseAPI();
            if (!api.init(dir.getParent(), "fas+eng+ara")) throw new IOException();
            api.setImage(bitmap);
            String text = api.getUTF8Text();
            if (closed) return;
            int notice = saveReceipt(bitmap, text, revision);
            int w = bitmap.getWidth(), h = bitmap.getHeight();
            double scale = Math.min(1.0, 960.0 / Math.max(w, h));
            Bitmap display =
                Bitmap.createScaledBitmap(
                    bitmap, Math.max(1, (int) (w * scale)), Math.max(1, (int) (h * scale)), true);
            if (display == bitmap) bitmap = null;
            runOnUiThread(
                () -> {
                  if (closed || isDestroyed()) {
                    display.recycle();
                    return;
                  }
                  preview.setImageBitmap(display);
                  raw.setText(text);
                  busy(false);
                  if (notice != 0) status.setText(notice);
                });
          } catch (Exception | LinkageError | OutOfMemoryError e) {
            runOnUiThread(
                () -> {
                  if (!closed && !isDestroyed()) {
                    busy(false);
                    status.setText(R.string.receipt_error);
                  }
                });
          } finally {
            if (captured) cameraFile().delete();
            if (api != null) api.recycle();
            if (bitmap != null) bitmap.recycle();
          }
        });
  }

  private int saveReceipt(Bitmap bitmap, String text, long revision) throws Exception {
    ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 88, bytes)) throw new IOException();
    byte[] image = bytes.toByteArray();
    String hash = com.fincket.app.util.ReceiptImages.digest(image);
    ReceiptParser parsed = ReceiptParser.parse(text);
    String shop = parsed.shop == null ? "" : parsed.shop,
        amount = parsed.amount == null ? "" : parsed.amount;
    String currency = parsed.currency == null ? "unknown" : parsed.currency,
        date = parsed.date == null ? "" : parsed.date;
    String category = ReceiptCategoryClassifier.suggest(text);
    Receipt row =
        new Receipt(
            "receipt_" + java.util.UUID.randomUUID() + ".jpg",
            hash,
            shop,
            amount,
            currency,
            date,
            text,
            category,
            System.currentTimeMillis(),
            -1);
    AppDatabase db = AppDatabase.getInstance(this);
    synchronized (com.fincket.app.util.LocalBackup.class) {
      if (closed || revision != FincketApp.revision) return 0;
      return db.runInTransaction(
          () -> {
            long id = db.receiptDao().insert(row);
            if (id == -1) return R.string.receipt_duplicate_exact;
            com.fincket.app.util.ReceiptImages.store(
                db.getOpenHelper().getWritableDatabase(), id, image);
            return !shop.isEmpty()
                    && !amount.isEmpty()
                    && !date.isEmpty()
                    && db.receiptDao().countSimilar(shop, amount, date) > 1
                ? R.string.receipt_possible_duplicate
                : 0;
          });
    }
  }

  private void review() {
    ReceiptParser r = ReceiptParser.parse(raw.getText().toString());
    Intent i = new Intent(this, AddTransactionActivity.class);
    i.putExtra("receipt_amount", r.amount);
    i.putExtra("receipt_shop", r.shop);
    i.putExtra("receipt_date", r.date);
    i.putExtra("receipt_currency", r.currency);
    startActivity(i);
  }

  @Override
  protected void onDestroy() {
    closed = true;
    worker.shutdownNow();
    super.onDestroy();
  }
}
