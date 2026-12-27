package com.fincket.app.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.fincket.app.R;
import com.fincket.app.data.entity.Budget;
import com.fincket.app.util.BudgetPeriod;
import com.fincket.app.util.BudgetPolicy;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class BudgetAdapter extends RecyclerView.Adapter<BudgetAdapter.BudgetViewHolder> {

  private List<Budget> budgetList = new ArrayList<>();

  private Set<Integer> conflicts = java.util.Collections.emptySet();
  private final OnBudgetClickListener clickListener;

  private final OnBudgetLongClickListener longClickListener;

  public interface OnBudgetClickListener {

    void onBudgetClick(Budget budget);
  }

  public interface OnBudgetLongClickListener {

    void onBudgetLongClick(Budget budget);
  }

  public BudgetAdapter(
      OnBudgetClickListener clickListener, OnBudgetLongClickListener longClickListener) {

    this.clickListener = clickListener;

    this.longClickListener = longClickListener;
  }

  public void setBudgets(List<Budget> budgets) {
    final List<Budget> old = budgetList;
    final List<Budget> next = budgets == null ? new ArrayList<>() : new ArrayList<>(budgets);
    Set<Integer> before = conflicts;
    Set<Integer> after = BudgetPolicy.conflicts(next);
    androidx.recyclerview.widget.DiffUtil.DiffResult diff =
        androidx.recyclerview.widget.DiffUtil.calculateDiff(
            new androidx.recyclerview.widget.DiffUtil.Callback() {
              public int getOldListSize() {
                return old.size();
              }

              public int getNewListSize() {
                return next.size();
              }

              public boolean areItemsTheSame(int o, int n) {
                return old.get(o).getId() == next.get(n).getId();
              }

              public boolean areContentsTheSame(int o, int n) {
                Budget a = old.get(o), b = next.get(n);
                return before.contains(a.getId()) == after.contains(b.getId())
                    && java.util.Objects.equals(a.getAmount(), b.getAmount())
                    && java.util.Objects.equals(a.getMonth(), b.getMonth())
                    && java.util.Objects.equals(a.getYear(), b.getYear());
              }
            });
    conflicts = after;
    budgetList = next;
    diff.dispatchUpdatesTo(this);
  }

  @NonNull
  @Override
  public BudgetViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {

    View view =
        LayoutInflater.from(parent.getContext()).inflate(R.layout.item_budget, parent, false);

    return new BudgetViewHolder(view);
  }

  @Override
  public void onBindViewHolder(@NonNull BudgetViewHolder holder, int position) {

    Budget budget = budgetList.get(position);

    String amountText =
        com.fincket.app.util.ExchangeRate.money(holder.itemView.getContext(), budget.getAmount());

    holder.tvBudgetAmount.setText(amountText);

    android.content.Context c = holder.itemView.getContext();
    boolean conflict = conflicts.contains(budget.getId());
    String label =
        c.getString(
                BudgetPeriod.isPersianYear(budget.getYear())
                    ? R.string.budget_calendar_fa
                    : R.string.budget_calendar_en)
            + " · "
            + String.format(Locale.US, "%04d-%02d", budget.getYear(), budget.getMonth());
    holder.tvBudgetPeriod.setText(
        conflict ? label + "\n" + c.getString(R.string.budget_marked) : label);
    holder.tvBudgetPeriod.setTextColor(
        c.getColor(conflict ? R.color.expense_color : R.color.text_secondary));

    // Click on the whole budget item
    holder.itemView.setOnClickListener(view -> clickListener.onBudgetClick(budget));

    // Long press on the whole budget item
    holder.itemView.setOnLongClickListener(
        view -> {
          longClickListener.onBudgetLongClick(budget);

          return true;
        });

    // Edit button
    holder.btnEditBudget.setOnClickListener(view -> clickListener.onBudgetClick(budget));

    // Delete button
    holder.btnDeleteBudget.setOnClickListener(view -> longClickListener.onBudgetLongClick(budget));
  }

  @Override
  public int getItemCount() {

    return budgetList.size();
  }

  static class BudgetViewHolder extends RecyclerView.ViewHolder {

    TextView tvBudgetAmount;

    TextView tvBudgetPeriod;

    Button btnEditBudget;

    Button btnDeleteBudget;

    public BudgetViewHolder(@NonNull View itemView) {

      super(itemView);

      tvBudgetAmount = itemView.findViewById(R.id.tvBudgetAmount);

      tvBudgetPeriod = itemView.findViewById(R.id.tvBudgetPeriod);

      btnEditBudget = itemView.findViewById(R.id.btnEditBudget);

      btnDeleteBudget = itemView.findViewById(R.id.btnDeleteBudget);
    }
  }
}
