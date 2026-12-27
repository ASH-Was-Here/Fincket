package com.fincket.app.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;
import com.fincket.app.data.entity.Category;
import java.util.List;

@Dao
public interface CategoryDao {

  @Insert
  long insert(Category category);

  @Update
  int update(Category category);

  @Query(
      "DELETE FROM categories WHERE id=:id AND NOT EXISTS (SELECT 1 FROM transactions WHERE"
          + " categoryId=:id)")
  int removeUnused(int id);

  @Query("SELECT * FROM categories ORDER BY name ASC")
  LiveData<List<Category>> getAllCategories();

  @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
  Category getCategoryById(int id);

  @Query("SELECT COUNT(*) FROM categories")
  int getCategoryCount();

  @Query("SELECT COUNT(*) FROM categories " + "WHERE LOWER(TRIM(name)) = LOWER(TRIM(:name))")
  int getCategoryCountByName(String name);

  @Query(
      "SELECT COUNT(*) FROM categories "
          + "WHERE LOWER(TRIM(name)) = LOWER(TRIM(:name)) "
          + "AND id != :id")
  int getCategoryCountByNameExceptId(String name, int id);
}
