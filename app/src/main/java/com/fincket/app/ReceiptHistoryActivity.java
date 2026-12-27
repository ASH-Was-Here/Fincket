package com.fincket.app;

import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.*;
import com.fincket.app.data.database.AppDatabase;
import com.fincket.app.data.entity.Receipt;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ReceiptHistoryActivity extends ProtectedActivity {
  private String receiptDisplay(String amount, String currency) {
    try {
      java.math.BigDecimal n = new java.math.BigDecimal(amount);
      if ("rial".equals(currency)) n = n.movePointLeft(1);
      else if (!"toman".equals(currency)) return amount + " " + currency;
      return com.fincket.app.util.ExchangeRate.money(this, n)
          + " ("
          + amount
          + " "
          + currency
          + ")";
    } catch (Exception e) {
      return amount + " " + currency;
    }
  }

  private final ExecutorService io = Executors.newSingleThreadExecutor();
  private LinearLayout list;
  private EditText search;
  private AppDatabase db;

  @Override
  public void onCreate(Bundle state) {
    super.onCreate(state);
    if (!contentReady) return;
    db = AppDatabase.getInstance(this);
    LinearLayout root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    int pad = SmartUi.dp(this, 16);
    root.setPadding(pad, pad, pad, pad);
    SmartUi.title(root, R.string.receipt_history);
    search = new EditText(this);
    search.setSingleLine(true);
    search.setHint(R.string.receipt_search_hint);
    SmartUi.panel(search, 0);
    SmartUi.text(search, false);
    SmartUi.add(root, search);
    ScrollView scroll = new ScrollView(this);
    list = new LinearLayout(this);
    list.setOrientation(LinearLayout.VERTICAL);
    scroll.addView(list);
    root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
    FrameLayout shell = new FrameLayout(this);
    shell.addView(root);
    SmartUi.screen(shell);
    SmartUi.insets(shell);
    setContentView(shell);
    setTitle(R.string.receipt_history);
    search.addTextChangedListener(
        new TextWatcher() {
          @Override
          public void beforeTextChanged(CharSequence s, int st, int count, int after) {}

          @Override
          public void onTextChanged(CharSequence s, int start, int before, int count) {
            load(s.toString());
          }

          @Override
          public void afterTextChanged(Editable e) {}
        });
    load("");
  }

  private void load(String query) {
    if (isDestroyed() || isFinishing() || io.isShutdown()) return;
    io.execute(
        () -> {
          List<Receipt> rows = db.receiptDao().search(query == null ? "" : query.trim());
          runOnUiThread(
              () -> {
                if (isFinishing() || isDestroyed()) return;
                list.removeAllViews();
                if (rows.isEmpty()) {
                  TextView empty = new TextView(this);
                  empty.setText(R.string.receipt_history_empty);
                  SmartUi.panel(empty, 0);
                  SmartUi.text(empty, false);
                  SmartUi.add(list, empty);
                  return;
                }
                for (Receipt receipt : rows) addReceiptCard(receipt);
              });
        });
  }

  private void addReceiptCard(Receipt r) {
    LinearLayout card = new LinearLayout(this);
    card.setOrientation(LinearLayout.VERTICAL);
    SmartUi.panel(card, 0);
    TextView title = new TextView(this);
    String shop =
        r.getShop() == null || r.getShop().isEmpty()
            ? getString(R.string.receipt_unknown_shop)
            : r.getShop();
    title.setText(getString(R.string.receipt_summary_line, shop,
        receiptDisplay(r.getAmount(), r.getCurrency()), r.getDate()));
    SmartUi.text(title, true);
    card.addView(title);
    TextView category = new TextView(this);
    category.setText(getString(R.string.receipt_labeled_value, getString(R.string.receipt_category), r.getSuggestedCategory()));
    SmartUi.text(category, false);
    card.addView(category);
    TextView linked = new TextView(this);
    linked.setText(
        r.getTransactionId() > 0
            ? getString(R.string.receipt_linked_transaction, r.getTransactionId())
            : getString(R.string.receipt_not_linked));
    SmartUi.text(linked, false);
    card.addView(linked);
    Button details = SmartUi.button(this, R.layout.glass_action);
    details.setText(R.string.receipt_details);
    details.setOnClickListener(v -> showDetails(r));
    card.addView(details);
    Button edit = SmartUi.button(this, R.layout.glass_secondary);
    edit.setText(R.string.receipt_edit);
    edit.setOnClickListener(v -> editReceipt(r));
    card.addView(edit);
    Button delete = SmartUi.button(this, R.layout.glass_danger);
    delete.setText(R.string.receipt_delete);
    delete.setOnClickListener(
        v ->
            SmartUi.dialog(this)
                .setMessage(R.string.receipt_delete_confirm)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(
                    android.R.string.ok,
                    (d, w) ->
                        FincketApp.WRITES.execute(
                            () -> {
                              db.receiptDao().delete(r);

                              runOnUiThread(() -> load(search.getText().toString()));
                            }))
                .show());
    card.addView(delete);
    SmartUi.add(list, card);
  }

  private void editReceipt(Receipt receipt) {
    LinearLayout form = new LinearLayout(this);
    form.setOrientation(LinearLayout.VERTICAL);
    form.setPadding(
        SmartUi.dp(this, 20), SmartUi.dp(this, 12), SmartUi.dp(this, 20), SmartUi.dp(this, 12));
    EditText shop = field(form, receipt.getShop());
    EditText amount = field(form, receipt.getAmount());
    EditText currency = field(form, receipt.getCurrency());
    EditText date = field(form, receipt.getDate());
    EditText category = field(form, receipt.getSuggestedCategory());
    EditText transactionId =
        field(
            form, receipt.getTransactionId() > 0 ? String.valueOf(receipt.getTransactionId()) : "");
    SmartUi.dialog(this)
        .setTitle(R.string.receipt_edit)
        .setView(dialogScroll(form))
        .setNegativeButton(android.R.string.cancel, null)
        .setPositiveButton(
            R.string.receipt_save,
            (dialog, which) -> {
              try {
                int txId =
                    transactionId.getText().toString().trim().isEmpty()
                        ? -1
                        : Integer.parseInt(transactionId.getText().toString().trim());
                if (txId == 0 || txId < -1) throw new NumberFormatException();
                String a = amount.getText().toString().trim();
                if (!a.isEmpty() && !a.matches("[0-9۰-۹٠-٩.,]+"))
                  throw new IllegalArgumentException();
                receipt.setShop(shop.getText().toString().trim());
                receipt.setAmount(a);
                receipt.setCurrency(currency.getText().toString().trim());
                receipt.setDate(date.getText().toString().trim());
                receipt.setSuggestedCategory(category.getText().toString().trim());
                receipt.setTransactionId(txId);
                FincketApp.WRITES.execute(
                    () -> {
                      boolean saved =
                          db.runInTransaction(
                              () -> {
                                if (txId > 0
                                    && db.transactionDao().getTransactionById(txId) == null)
                                  return false;
                                db.receiptDao().update(receipt);
                                return true;
                              });
                      if (!saved) {
                        runOnUiThread(
                            () ->
                                Toast.makeText(
                                        this,
                                        R.string.receipt_transaction_invalid,
                                        Toast.LENGTH_LONG)
                                    .show());
                        return;
                      }
                      runOnUiThread(() -> load(search.getText().toString()));
                    });
              } catch (Exception ex) {
                Toast.makeText(this, R.string.debt_invalid, Toast.LENGTH_LONG).show();
              }
            })
        .show();
  }

  private ScrollView dialogScroll(LinearLayout content) {
    ScrollView scroll = new ScrollView(this);
    scroll.setFillViewport(true);
    scroll.addView(content);
    return scroll;
  }

  private EditText field(LinearLayout parent, String value) {
    EditText e = SmartUi.field(this);
    e.setSingleLine(true);
    e.setText(value == null ? "" : value);
    parent.addView(e);
    return e;
  }

  private void showDetails(Receipt r) {
    LinearLayout content = new LinearLayout(this);
    content.setOrientation(LinearLayout.VERTICAL);
    content.setPadding(
        SmartUi.dp(this, 20), SmartUi.dp(this, 12), SmartUi.dp(this, 20), SmartUi.dp(this, 12));
    ImageView image = new ImageView(this);
    image.setAdjustViewBounds(true);
    image.setMaxHeight(SmartUi.dp(this, 240));
    io.execute(
        () -> {
          try {
            byte[] jpeg =
                com.fincket.app.util.ReceiptImages.read(
                    db.getOpenHelper().getReadableDatabase(), r.getId());
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = 2;
            android.graphics.Bitmap decoded =
                BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, options);
            runOnUiThread(
                () -> {
                  if (!isFinishing() && !isDestroyed()) image.setImageBitmap(decoded);
                });
          } catch (RuntimeException ignored) {
            /* Metadata remains accessible. */
          }
        });
    content.addView(image);
    TextView text = new TextView(this);
    text.setText(getString(R.string.receipt_detail_lines,
        getString(R.string.receipt_amount), receiptDisplay(r.getAmount(), r.getCurrency()),
        getString(R.string.receipt_date), r.getDate(),
        getString(R.string.receipt_category), r.getSuggestedCategory(),
        r.getTransactionId() > 0 ? getString(R.string.receipt_linked_transaction, r.getTransactionId())
            : getString(R.string.receipt_not_linked), r.getRawText()));
    SmartUi.text(text, false);
    SmartUi.add(content, text);
    SmartUi.dialog(this)
        .setTitle(r.getShop())
        .setView(dialogScroll(content))
        .setPositiveButton(android.R.string.ok, null)
        .show();
  }

  @Override
  protected void onDestroy() {
    io.shutdown();
    super.onDestroy();
  }
}
