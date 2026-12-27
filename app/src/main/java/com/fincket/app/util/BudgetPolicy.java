package com.fincket.app.util;

import com.fincket.app.data.entity.Budget;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Read policy is independent of row order, creation time and the editor calendar. */
public final class BudgetPolicy {
  private BudgetPolicy() {}

  public static final class Active {
    public final Budget budget;
    public final BudgetPeriod period;
    public final boolean conflict;

    private Active(Budget budget, BudgetPeriod period, boolean conflict) {
      this.budget = budget;
      this.period = period;
      this.conflict = conflict;
    }
  }

  public static Active today(List<Budget> budgets) {
    return at(budgets, System.currentTimeMillis());
  }

  public static Active at(List<Budget> budgets, long instant) {
    BudgetPeriod fa = BudgetPeriod.at(true, instant);
    BudgetPeriod en = BudgetPeriod.at(false, instant);
    Active result = new Active(null, null, false);
    if (budgets != null)
      for (Budget row : budgets) {
        BudgetPeriod period = BudgetPeriod.isPersianYear(row.getYear()) ? fa : en;
        if (row.getYear() != period.year || row.getMonth() != period.month) continue;
        if (result.budget != null) return new Active(null, null, true);
        result = new Active(row, period, false);
      }
    return result;
  }

  public static BudgetPeriod period(Budget row) {
    return BudgetPeriod.of(row.getYear(), row.getMonth());
  }

  /** Updates exclude only the persisted row being edited. */
  public static Budget collision(Budget candidate, List<Budget> stored) {
    return collision(period(candidate), candidate.getId(), stored);
  }

  public static Budget collision(BudgetPeriod proposed, int editedId, List<Budget> stored) {
    for (Budget row : stored) {
      if (editedId != 0 && row.getId() == editedId) continue;
      if (proposed.overlaps(period(row))) return row;
    }
    return null;
  }

  private static final class Slot {
    final int id;
    final BudgetPeriod period;

    Slot(Budget row) {
      id = row.getId();
      period = period(row);
    }
  }

  /** Flag legacy / restored pairs, including historical and future conflicts. Never delete them. */
  public static Set<Integer> conflicts(List<Budget> rows) {
    List<Slot> ordered = new ArrayList<>();
    for (Budget row : rows) ordered.add(new Slot(row));
    ordered.sort(Comparator.comparing(s -> s.period.start));
    Set<Integer> ids = new HashSet<>();
    Slot latestEnd = null;
    for (Slot cur : ordered) {
      if (latestEnd != null && cur.period.overlaps(latestEnd.period)) {
        ids.add(latestEnd.id);
        ids.add(cur.id);
      }
      if (latestEnd == null || cur.period.end.compareTo(latestEnd.period.end) > 0) latestEnd = cur;
    }
    return ids;
  }
}
