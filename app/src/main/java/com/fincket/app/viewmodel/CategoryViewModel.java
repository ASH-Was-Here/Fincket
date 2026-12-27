package com.fincket.app.viewmodel;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import com.fincket.app.data.database.AppDatabase;
import com.fincket.app.data.entity.Category;
import com.fincket.app.data.repository.CategoryRepository;
import java.util.List;

public class CategoryViewModel extends AndroidViewModel {

  private final CategoryRepository repository;

  private final LiveData<List<Category>> allCategories;

  public CategoryViewModel(@NonNull Application application) {

    super(application);

    AppDatabase database = AppDatabase.getInstance(application);

    repository = new CategoryRepository(database.categoryDao());

    allCategories = repository.getAllCategories();

    repository.seedIfEmpty();
  }

  public LiveData<List<Category>> getAllCategories() {

    return allCategories;
  }

  public void insert(Category category, CategoryRepository.CategoryCallback callback) {

    repository.insert(category, callback);
  }

  public void update(Category category, CategoryRepository.CategoryCallback callback) {

    repository.update(category, callback);
  }

  public void delete(Category category, CategoryRepository.CategoryCallback cb) {

    repository.delete(category, cb);
  }
}
