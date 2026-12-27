package com.fincket.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.fincket.app.adapter.TransactionAdapter;
import com.fincket.app.data.entity.Transaction;
import com.fincket.app.viewmodel.CategoryViewModel;
import com.fincket.app.viewmodel.TransactionViewModel;
import java.math.BigDecimal;
import java.util.*;

public class AllTransactionsActivity extends ProtectedActivity
    implements TransactionAdapter.OnTransactionClickListener,
        TransactionAdapter.OnTransactionLongClickListener {

  private TransactionViewModel transactionViewModel;

  private CategoryViewModel categoryViewModel;

  private TransactionAdapter transactionAdapter;

  private RecyclerView recyclerTransactions;

  private TextView tvEmptyTransactions;

  @Override
  protected void onCreate(Bundle savedInstanceState) {

    super.onCreate(savedInstanceState);
    ledger = new ViewModelProvider(this).get(com.fincket.app.viewmodel.LedgerViewModel.class);
    if (!contentReady) return;

    setContentView(R.layout.activity_all_transactions);

    SmartUi.insets(findViewById(R.id.ledgerRoot));
    EditText search = findViewById(R.id.searchLedger);
    search.setText(ledger.search);
    search.addTextChangedListener(
        new android.text.TextWatcher() {
          public void beforeTextChanged(CharSequence s, int a, int b, int c) {}

          public void afterTextChanged(android.text.Editable e) {}

          public void onTextChanged(CharSequence s, int a, int b, int c) {
            ledger.search = s.toString();
            filter();
          }
        });
    findViewById(R.id.filters).setOnClickListener(v -> filters());
    findViewById(R.id.exports).setOnClickListener(v -> export());
    findViewById(R.id.exports).setEnabled(false);
    initializeViews();

    setupRecyclerView();

    setupViewModels();
  }

  private void initializeViews() {

    recyclerTransactions = findViewById(R.id.recyclerTransactions);

    tvEmptyTransactions = findViewById(R.id.tvEmptyTransactions);
  }

  private void setupRecyclerView() {

    transactionAdapter = new TransactionAdapter(this, this);

    recyclerTransactions.setLayoutManager(new LinearLayoutManager(this));

    recyclerTransactions.setAdapter(transactionAdapter);
  }

  private void setupViewModels() {

    transactionViewModel = new ViewModelProvider(this).get(TransactionViewModel.class);

    transactionViewModel
        .writeState()
        .observe(
            this,
            state -> {
              if (state == TransactionViewModel.Write.DELETED
                  || state == TransactionViewModel.Write.FAILED) {
                transactionViewModel.consumed();
                android.widget.Toast.makeText(
                        this,
                        state == TransactionViewModel.Write.DELETED
                            ? R.string.phase3_78
                            : R.string.write_failed,
                        android.widget.Toast.LENGTH_LONG)
                    .show();
              }
            });
    categoryViewModel = new ViewModelProvider(this).get(CategoryViewModel.class);

    categoryViewModel
        .getAllCategories()
        .observe(
            this,
            items -> {
              if (items != null) {
                cats = items;
                transactionAdapter.setCategories(items);
                filter();
              }
            });
    transactionViewModel
        .getAllTransactions()
        .observe(
            this,
            items -> {
              if (items != null) {
                rows = items;
                filter();
              }
            });
    ledger.visible.observe(
        this,
        items -> {
          transactionAdapter.setTransactions(items);
          tvEmptyTransactions.setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
          recyclerTransactions.setVisibility(items.isEmpty() ? View.GONE : View.VISIBLE);
          findViewById(R.id.exports).setEnabled(!items.isEmpty());
        });
    ledger.result.observe(
        this,
        ok -> {
          if (ok != null) {
            Toast.makeText(this, ok ? R.string.export_done : R.string.file_io, Toast.LENGTH_LONG)
                .show();
            ledger.result.setValue(null);
          }
        });
  }

  private com.fincket.app.viewmodel.LedgerViewModel ledger;
  private List<com.fincket.app.data.entity.Category> cats = Collections.emptyList();
  private List<Transaction> rows = Collections.emptyList();
  private final androidx.activity.result.ActivityResultLauncher<Intent> create =
      registerForActivityResult(
          new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
          r ->
              ledger.save(
                  r.getResultCode() == RESULT_OK && r.getData() != null
                      ? r.getData().getData()
                      : null));

  private void filter() {
    findViewById(R.id.exports).setEnabled(false);
    ledger.filter(rows, cats);
  }

  private void export() {
    SmartUi.dialog(this)
        .setTitle(R.string.export_warning)
        .setItems(
            new String[] {"CSV", "Excel (.xlsx)", "PDF"},
            (d, w) -> {
              ledger.prepare(w, cats);
              String mime =
                  new String[] {
                        "text/csv",
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        "application/pdf"
                      }
                      [w];
              try {
                create.launch(
                    new Intent(Intent.ACTION_CREATE_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE)
                        .setType(mime)
                        .putExtra(
                            Intent.EXTRA_TITLE,
                            "Fincket." + new String[] {"csv", "xlsx", "pdf"}[w]));
              } catch (RuntimeException failure) {
                ledger.save(null);
                Toast.makeText(this, R.string.file_permission, Toast.LENGTH_LONG).show();
              }
            })
        .show();
  }

  private Spinner pick(LinearLayout l, List<String> items, int current) {
    Spinner s = new Spinner(this);
    s.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, items));
    s.setSelection(Math.max(0, current));
    s.setMinimumHeight(SmartUi.dp(this, 48));
    SmartUi.add(l, s);
    return s;
  }

  private EditText field(LinearLayout l, int hint, String value) {
    EditText e = SmartUi.field(this);
    e.setSingleLine(true);
    e.setHint(hint);
    e.setText(value);
    SmartUi.add(l, e);
    return e;
  }

  private String date(EditText e) {
    String s = e.getText().toString().trim();
    return s.isEmpty() ? "" : com.fincket.app.util.DateKey.normalize(s);
  }

  private BigDecimal amount(EditText e) {
    String s = e.getText().toString().trim();
    return s.isEmpty() ? null : BigDecimal.valueOf(com.fincket.app.util.AmountParser.parse(s));
  }

  private void filters() {
    ScrollView scroll = new ScrollView(this);
    LinearLayout l = new LinearLayout(this);
    l.setOrientation(android.widget.LinearLayout.VERTICAL);
    int pad = SmartUi.dp(this, 20);
    l.setPadding(pad, pad, pad, pad);
    scroll.addView(l);
    Spinner kind =
        pick(
            l,
            Arrays.asList(
                getString(R.string.all_types),
                getString(R.string.filter_income),
                getString(R.string.filter_expense)),
            ledger.type);
    List<String> names = new ArrayList<>();
    names.add(getString(R.string.all_categories));
    for (com.fincket.app.data.entity.Category c : cats) names.add(c.getName());
    Spinner cat = pick(l, names, names.indexOf(ledger.category));
    EditText from = field(l, R.string.start_date, ledger.from),
        to = field(l, R.string.end_date, ledger.to);
    EditText
        floor = field(l, R.string.min_toman, ledger.min == null ? "" : ledger.min.toPlainString()),
        ceil = field(l, R.string.max_toman, ledger.max == null ? "" : ledger.max.toPlainString());
    AlertDialog dialog =
        SmartUi.dialog(this)
            .setTitle(R.string.ledger_filters)
            .setView(scroll)
            .setNegativeButton(android.R.string.cancel, null)
            .setNeutralButton(
                R.string.clear_filter,
                (d, w) -> {
                  ledger.category = ledger.from = ledger.to = "";
                  ledger.type = 0;
                  ledger.min = ledger.max = null;
                  ((EditText) findViewById(R.id.searchLedger)).setText("");
                  filter();
                })
            .setPositiveButton(android.R.string.ok, null)
            .create();
    dialog.show();
    dialog
        .getButton(-1)
        .setOnClickListener(
            v -> {
              try {
                String a = date(from), b = date(to);
                BigDecimal min = amount(floor), max = amount(ceil);
                if (!b.isEmpty() && b.compareTo(a) < 0
                    || min != null && max != null && min.compareTo(max) > 0)
                  throw new IllegalArgumentException();
                ledger.from = a;
                ledger.to = b;
                ledger.min = min;
                ledger.max = max;
                ledger.type = kind.getSelectedItemPosition();
                ledger.category =
                    cat.getSelectedItemPosition() == 0 ? "" : (String) cat.getSelectedItem();
                filter();
                dialog.dismiss();
              } catch (IllegalArgumentException ex) {
                Toast.makeText(this, R.string.filter_error, Toast.LENGTH_LONG).show();
              }
            });
  }

  @Override
  public void onTransactionClick(Transaction transaction) {

    Intent intent = new Intent(AllTransactionsActivity.this, AddTransactionActivity.class);

    intent.putExtra("transaction_id", transaction.getId());

    startActivity(intent);
  }

  @Override
  public void onTransactionLongClick(Transaction transaction) {

    SmartUi.dialog(this)
        .setTitle(getString(R.string.phase3_73))
        .setMessage(getString(R.string.phase3_72))
        .setNegativeButton(getString(R.string.phase3_56), null)
        .setPositiveButton(
            getString(R.string.phase3_38),
            (dialog, which) -> {
              transactionViewModel.delete(transaction);
            })
        .show();
  }
}
