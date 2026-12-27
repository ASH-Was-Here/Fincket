package com.fincket.app.viewmodel;

import android.app.Application;
import android.net.Uri;
import androidx.lifecycle.*;
import com.fincket.app.data.entity.*;
import com.fincket.app.util.*;
import java.io.*;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;

public final class LedgerViewModel extends AndroidViewModel {
  private final ExecutorService worker = Executors.newSingleThreadExecutor();
  private volatile long generation;
  public String search = "", category = "", from = "", to = "";
  public int type;
  public BigDecimal min, max;
  private List<String[]> pending;
  private int format;
  public final MutableLiveData<Boolean> result = new MutableLiveData<>();
  public final MutableLiveData<List<Transaction>> visible = new MutableLiveData<>();

  public LedgerViewModel(Application app) {
    super(app);
  }

  private String[] row(Transaction t, Map<Integer, String> categories) {
    return new String[] {
      t.getDate(),
      t.getType(),
      categories.getOrDefault(t.getCategoryId(), "—"),
      BigDecimal.valueOf(t.getAmountMinor(), 2).toPlainString(),
      t.getDescription() == null ? "" : t.getDescription()
    };
  }

  private Map<Integer, String> names(List<Category> categories) {
    Map<Integer, String> n = new HashMap<>();
    for (Category c : categories) n.put(c.getId(), c.getName());
    return n;
  }

  public void filter(List<Transaction> data, List<Category> cats) {
    long token = ++generation;
    String term = LedgerExport.normalize(search), cat = category, first = from, last = to;
    int kind = type;
    BigDecimal floor = min, ceiling = max;
    worker.execute(
        () -> {
          Map<Integer, String> n = names(cats);
          List<Transaction> rows = new ArrayList<>();
          for (Transaction t : data) {
            if (token != generation) return;
            BigDecimal value = BigDecimal.valueOf(t.getAmountMinor(), 2);
            if (floor != null && value.compareTo(floor) < 0
                || ceiling != null && value.compareTo(ceiling) > 0) continue;
            if (LedgerExport.matches(row(t, n), term, kind, cat, first, last)) rows.add(t);
          }
          if (token == generation) visible.postValue(rows);
        });
  }

  public void prepare(int choice, List<Category> cats) {
    format = choice;
    Map<Integer, String> n = names(cats);
    pending = new ArrayList<>();
    List<Transaction> selected = visible.getValue();
    if (selected != null) for (Transaction t : selected) pending.add(row(t, n));
  }

  public void save(Uri uri) {
    List<String[]> rows = pending;
    int mode = format;
    pending = null;
    if (uri == null) return;
    if (rows == null || rows.isEmpty()) {
      result.setValue(false);
      return;
    }
    worker.execute(
        () -> {
          boolean success = false;
          try (OutputStream out =
              getApplication().getContentResolver().openOutputStream(uri, "wt")) {
            if (out == null) throw new IOException();
            if (mode == 0) LedgerExport.csv(out, rows);
            else if (mode == 1) LedgerExport.xlsx(out, rows);
            else LedgerPdf.write(out, rows);
            success = true;
          } catch (Exception | OutOfMemoryError error) {
            success = false;
          }
          result.postValue(success);
        });
  }

  @Override
  protected void onCleared() {
    generation++;
    worker.shutdown();
  }
}
