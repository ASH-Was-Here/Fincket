package com.fincket.app.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.fincket.app.R;
import com.fincket.app.data.entity.Category;
import com.fincket.app.data.entity.Transaction;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TransactionAdapter
    extends RecyclerView.Adapter<TransactionAdapter.TransactionViewHolder> {

  private List<Transaction> transactionList = new ArrayList<>();

  private final OnTransactionClickListener clickListener;

  private final OnTransactionLongClickListener longClickListener;

  private final Map<Integer, String> categoryMap = new HashMap<>();

  public interface OnTransactionClickListener {

    void onTransactionClick(Transaction transaction);
  }

  public interface OnTransactionLongClickListener {

    void onTransactionLongClick(Transaction transaction);
  }

  public TransactionAdapter(
      OnTransactionClickListener clickListener, OnTransactionLongClickListener longClickListener) {

    this.clickListener = clickListener;

    this.longClickListener = longClickListener;
  }

  public void setTransactions(List<Transaction> transactions) {
    final List<Transaction> old = transactionList;
    final List<Transaction> next =
        transactions == null ? new ArrayList<>() : new ArrayList<>(transactions);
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
                Transaction a = old.get(o), b = next.get(n);
                return java.util.Objects.equals(a.getAmount(), b.getAmount())
                    && java.util.Objects.equals(a.getType(), b.getType())
                    && java.util.Objects.equals(a.getDate(), b.getDate())
                    && java.util.Objects.equals(a.getCategoryId(), b.getCategoryId())
                    && java.util.Objects.equals(a.getDescription(), b.getDescription());
              }
            });
    transactionList = next;
    diff.dispatchUpdatesTo(this);
  }

  public void setCategories(List<Category> categories) {

    Map<Integer, String> oldNames = new HashMap<>(categoryMap);
    categoryMap.clear();

    if (categories != null) {

      for (Category category : categories) {

        categoryMap.put(category.getId(), category.getName());
      }
    }

    for (int i = 0; i < transactionList.size(); i++) {
      int id = transactionList.get(i).getCategoryId();
      if (!java.util.Objects.equals(oldNames.get(id), categoryMap.get(id))) notifyItemChanged(i);
    }
  }

  @NonNull
  @Override
  public TransactionViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {

    View view =
        LayoutInflater.from(parent.getContext()).inflate(R.layout.item_transaction, parent, false);

    return new TransactionViewHolder(view);
  }

  @Override
  public void onBindViewHolder(@NonNull TransactionViewHolder holder, int position) {

    Transaction transaction = transactionList.get(position);

    String categoryName = categoryMap.get(transaction.getCategoryId());

    if (categoryName == null || categoryName.isEmpty()) {

      categoryName = holder.itemView.getContext().getString(R.string.phase3_77);
    }

    holder.tvCategory.setText(categoryName);

    holder.tvDescription.setText(transaction.getDescription());

    holder.tvDate.setText(
        com.fincket.app.util.DisplayDate.format(
            holder.itemView.getContext(), transaction.getDate()));

    String amountText =
        com.fincket.app.util.ExchangeRate.money(
            holder.itemView.getContext(), transaction.getAmount());

    if ("Income".equalsIgnoreCase(transaction.getType())) {

      holder.tvAmount.setText(holder.itemView.getContext().getString(R.string.signed_income, amountText));

      holder.tvAmount.setTextColor(holder.itemView.getContext().getColor(R.color.income_color));

      holder.tvIcon.setText("💰");

    } else {

      holder.tvAmount.setText(holder.itemView.getContext().getString(R.string.signed_expense, amountText));

      holder.tvAmount.setTextColor(holder.itemView.getContext().getColor(R.color.expense_color));

      holder.tvIcon.setText("💸");
    }

    holder.itemView.setOnClickListener(view -> clickListener.onTransactionClick(transaction));

    holder.itemView.setOnLongClickListener(
        view -> {
          longClickListener.onTransactionLongClick(transaction);

          return true;
        });
  }

  @Override
  public int getItemCount() {

    return transactionList.size();
  }

  static class TransactionViewHolder extends RecyclerView.ViewHolder {

    TextView tvIcon;
    TextView tvCategory;
    TextView tvDescription;
    TextView tvDate;
    TextView tvAmount;

    public TransactionViewHolder(@NonNull View itemView) {

      super(itemView);

      tvIcon = itemView.findViewById(R.id.tvTransactionIcon);

      tvCategory = itemView.findViewById(R.id.tvTransactionCategory);

      tvDescription = itemView.findViewById(R.id.tvTransactionDescription);

      tvDate = itemView.findViewById(R.id.tvTransactionDate);

      tvAmount = itemView.findViewById(R.id.tvTransactionAmount);
    }
  }
}
