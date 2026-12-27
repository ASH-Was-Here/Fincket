package com.fincket.app.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.fincket.app.R;
import com.fincket.app.data.entity.Category;
import java.util.ArrayList;
import java.util.List;

public class CategoryAdapter extends RecyclerView.Adapter<CategoryAdapter.CategoryViewHolder> {

  private List<Category> categoryList = new ArrayList<>();

  private final OnCategoryClickListener clickListener;

  private final OnCategoryLongClickListener longClickListener;

  public interface OnCategoryClickListener {

    void onCategoryClick(Category category);
  }

  public interface OnCategoryLongClickListener {

    void onCategoryLongClick(Category category);
  }

  public CategoryAdapter(
      OnCategoryClickListener clickListener, OnCategoryLongClickListener longClickListener) {

    this.clickListener = clickListener;

    this.longClickListener = longClickListener;
  }

  public void setCategories(List<Category> categories) {
    final List<Category> old = categoryList;
    final List<Category> next =
        categories == null ? new ArrayList<>() : new ArrayList<>(categories);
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
                Category a = old.get(o), b = next.get(n);
                return java.util.Objects.equals(a.getName(), b.getName());
              }
            });
    categoryList = next;
    diff.dispatchUpdatesTo(this);
  }

  @NonNull
  @Override
  public CategoryViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {

    View view =
        LayoutInflater.from(parent.getContext()).inflate(R.layout.item_category, parent, false);

    return new CategoryViewHolder(view);
  }

  @Override
  public void onBindViewHolder(@NonNull CategoryViewHolder holder, int position) {

    Category category = categoryList.get(position);

    holder.tvCategoryName.setText(category.getName());

    holder.itemView.setOnClickListener(view -> clickListener.onCategoryClick(category));

    holder.itemView.setOnLongClickListener(
        view -> {
          longClickListener.onCategoryLongClick(category);

          return true;
        });
  }

  @Override
  public int getItemCount() {

    return categoryList.size();
  }

  static class CategoryViewHolder extends RecyclerView.ViewHolder {

    TextView tvCategoryName;

    public CategoryViewHolder(@NonNull View itemView) {

      super(itemView);

      tvCategoryName = itemView.findViewById(R.id.tvCategoryName);
    }
  }
}
