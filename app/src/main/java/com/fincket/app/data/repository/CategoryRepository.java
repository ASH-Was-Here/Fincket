package com.fincket.app.data.repository;

import androidx.lifecycle.LiveData;
import com.fincket.app.R;
import com.fincket.app.data.dao.CategoryDao;
import com.fincket.app.data.entity.Category;
import java.util.List;
import java.util.concurrent.ExecutorService;

public class CategoryRepository {

  private final CategoryDao categoryDao;

  private static final ExecutorService executorService = com.fincket.app.FincketApp.WRITES;

  public CategoryRepository(CategoryDao categoryDao) {
    this.categoryDao = categoryDao;
  }

  public LiveData<List<Category>> getAllCategories() {
    return categoryDao.getAllCategories();
  }

  public void seedIfEmpty() {
    executorService.execute(
        () -> {
          try {
            if (categoryDao.getCategoryCount() != 0) return;
            for (String label :
                new String[] {
                  "Food",
                  "Transportation",
                  "Housing",
                  "Entertainment",
                  "Shopping",
                  "Health",
                  "Education",
                  "Other"
                }) {
              if (categoryDao.getCategoryCountByName(label) == 0)
                categoryDao.insert(new Category(label));
            }
          } catch (RuntimeException failure) {
            android.util.Log.w("Fincket", "Default categories unavailable");
          }
        });
  }

  public interface CategoryCallback {
    void onResult(boolean success, int resource);
  }

  public void insert(Category category, CategoryCallback callback) {
    write(category, false, callback);
  }

  public void update(Category category, CategoryCallback callback) {
    write(category, true, callback);
  }

  private void write(Category category, boolean update, CategoryCallback callback) {
    executorService.execute(
        () -> {
          int message;
          try {
            int duplicates =
                update
                    ? categoryDao.getCategoryCountByNameExceptId(
                        category.getName(), category.getId())
                    : categoryDao.getCategoryCountByName(category.getName());
            if (duplicates > 0) {
              callback.onResult(false, R.string.phase3_57);
              return;
            }
            if (update ? categoryDao.update(category) != 1 : categoryDao.insert(category) <= 0)
              throw new IllegalStateException();
            message = update ? R.string.category_updated : R.string.category_created;
          } catch (RuntimeException error) {
            callback.onResult(false, R.string.write_failed);
            return;
          }
          callback.onResult(true, message);
        });
  }

  public void delete(Category category, CategoryCallback cb) {
    executorService.execute(
        () -> {
          try {
            boolean ok = categoryDao.removeUnused(category.getId()) == 1;
            cb.onResult(ok, ok ? R.string.phase3_58 : R.string.category_used);
          } catch (RuntimeException e) {
            cb.onResult(false, R.string.write_failed);
          }
        });
  }
}
