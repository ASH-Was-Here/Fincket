package com.fincket.app.data.dao;

import androidx.room.*;
import com.fincket.app.data.entity.Receipt;
import java.util.List;

@Dao
public interface ReceiptDao {
  @Insert(onConflict = OnConflictStrategy.IGNORE)
  long insert(Receipt receipt);

  @Query("SELECT * FROM receipts ORDER BY createdAt DESC")
  List<Receipt> getAll();

  @Query("SELECT * FROM receipts WHERE id=:id LIMIT 1")
  Receipt getById(int id);

  @Query("SELECT * FROM receipts WHERE imageHash=:hash LIMIT 1")
  Receipt findByHash(String hash);

  @Update
  void update(Receipt receipt);

  @Query("UPDATE receipts SET transactionId=-1 WHERE transactionId=:id")
  void unlinkTransaction(int id);

  @Delete
  void delete(Receipt receipt);

  @Query(
      "SELECT COUNT(*) FROM receipts WHERE lower(trim(shop))=lower(trim(:shop)) AND amount=:amount"
          + " AND date=:date")
  int countSimilar(String shop, String amount, String date);

  @Query(
      "SELECT * FROM receipts WHERE (:query = '' OR lower(shop) LIKE '%' || lower(:query) || '%' OR"
          + " amount LIKE '%' || :query || '%' OR date LIKE '%' || :query || '%' OR"
          + " lower(suggestedCategory) LIKE '%' || lower(:query) || '%') ORDER BY createdAt DESC")
  List<Receipt> search(String query);
}
