package com.fincket.app;

import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.fincket.app.adapter.CategoryAdapter;
import com.fincket.app.data.entity.Category;
import com.fincket.app.viewmodel.CategoryViewModel;

public class CategoriesActivity extends ProtectedActivity
    implements CategoryAdapter.OnCategoryClickListener,
        CategoryAdapter.OnCategoryLongClickListener {

  private RecyclerView recyclerCategories;

  private Button btnAddCategory;

  private CategoryAdapter categoryAdapter;

  private CategoryViewModel categoryViewModel;

  @Override
  protected void onCreate(Bundle savedInstanceState) {

    super.onCreate(savedInstanceState);
    if (!contentReady) return;

    setContentView(R.layout.activity_categories);

    initializeViews();

    setupRecyclerView();

    setupViewModel();

    setupAddCategoryButton();
  }

  private void initializeViews() {

    recyclerCategories = findViewById(R.id.recyclerCategories);

    btnAddCategory = findViewById(R.id.btnAddCategory);
  }

  private void setupRecyclerView() {

    categoryAdapter = new CategoryAdapter(this, this);

    recyclerCategories.setLayoutManager(new LinearLayoutManager(this));

    recyclerCategories.setAdapter(categoryAdapter);
  }

  private void setupViewModel() {

    categoryViewModel = new ViewModelProvider(this).get(CategoryViewModel.class);

    categoryViewModel
        .getAllCategories()
        .observe(
            this,
            categories -> {
              categoryAdapter.setCategories(categories);
            });
  }

  private void setupAddCategoryButton() {

    btnAddCategory.setOnClickListener(view -> showCategoryDialog(null));
  }

  private void showCategoryDialog(Category category) {

    EditText input = SmartUi.field(this);

    input.setHint(getString(R.string.phase3_59));

    input.setSingleLine(true);

    if (category != null) {

      input.setText(category.getName());

      input.setSelection(input.length());
    }

    AlertDialog dialog =
        SmartUi.dialog(this)
            .setTitle(
                category == null ? getString(R.string.phase3_41) : getString(R.string.phase3_61))
            .setView(input)
            .setNegativeButton(getString(R.string.phase3_56), null)
            .setPositiveButton(
                category == null ? getString(R.string.phase3_55) : getString(R.string.phase3_63),
                null)
            .create();

    dialog.setOnShowListener(
        dialogInterface -> {
          dialog
              .getButton(AlertDialog.BUTTON_POSITIVE)
              .setOnClickListener(
                  view -> {
                    String name = input.getText().toString().trim();

                    if (name.isEmpty()) {

                      input.setError(getString(R.string.phase3_62));

                      return;
                    }

                    Category item = new Category(name);
                    if (category != null) item.setId(category.getId());
                    view.setEnabled(false);
                    com.fincket.app.data.repository.CategoryRepository.CategoryCallback callback =
                        (success, message) ->
                            runOnUiThread(
                                () -> {
                                  if (isFinishing() || isDestroyed()) return;
                                  view.setEnabled(true);
                                  if (success) {
                                    dialog.dismiss();
                                    Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
                                  } else input.setError(getString(message));
                                });
                    if (category == null) categoryViewModel.insert(item, callback);
                    else categoryViewModel.update(item, callback);
                  });
        });

    dialog.show();
  }

  @Override
  public void onCategoryClick(Category category) {

    showCategoryDialog(category);
  }

  @Override
  public void onCategoryLongClick(Category category) {

    SmartUi.dialog(this)
        .setTitle(getString(R.string.phase3_60))
        .setMessage(getString(R.string.delete_category_question, category.getName()))
        .setNegativeButton(getString(R.string.phase3_56), null)
        .setPositiveButton(
            getString(R.string.phase3_38),
            (dialog, which) -> {
              categoryViewModel.delete(
                  category,
                  (ok, msg) ->
                      runOnUiThread(
                          () -> {
                            if (!isFinishing() && !isDestroyed())
                              Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
                          }));
            })
        .show();
  }
}
