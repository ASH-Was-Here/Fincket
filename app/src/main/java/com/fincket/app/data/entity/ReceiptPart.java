package com.fincket.app.data.entity;

import androidx.annotation.NonNull;
import androidx.room.*;

/** Small chunks keep high-resolution receipts below the CursorWindow row limit. */
@Entity(
    tableName = "receipt_parts",
    primaryKeys = {"receiptId", "part"},
    foreignKeys =
        @ForeignKey(
            entity = Receipt.class,
            parentColumns = "id",
            childColumns = "receiptId",
            onDelete = ForeignKey.CASCADE))
public class ReceiptPart {
  public int receiptId;
  public int part;
  @NonNull public byte[] content = new byte[0];
}
