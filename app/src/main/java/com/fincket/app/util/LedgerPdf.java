package com.fincket.app.util;

import android.graphics.*;
import android.graphics.pdf.PdfDocument;
import android.text.*;
import java.io.*;
import java.util.List;

public final class LedgerPdf {
  private LedgerPdf() {}

  /** Paginate wrapped text by content height. StaticLayout handles mixed Arabic and Latin. */
  public static void write(OutputStream out, List<String[]> rows) throws IOException {
    TextPaint ink = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    ink.setTextSize(11);
    TextPaint heading = new TextPaint(ink);
    heading.setTextSize(17);
    heading.setFakeBoldText(true);
    heading.setColor(0xff00695c);
    PdfDocument doc = new PdfDocument();
    try {
      PdfDocument.Page page = null;
      int y = 0, num = 0;
      try {
        for (String[] r : rows) {
          String text =
              r[0]
                  + "    "
                  + r[1]
                  + "    "
                  + r[3]
                  + " IRT\n"
                  + r[2]
                  + (r[4].isEmpty() ? "" : "  ·  " + r[4]);
          StaticLayout block =
              StaticLayout.Builder.obtain(text, 0, text.length(), ink, 515)
                  .setIncludePad(false)
                  .build();
          int start = 0;
          while (start < block.getLineCount()) {
            if (page == null || y > 770) {
              if (page != null) doc.finishPage(page);
              page = doc.startPage(new PdfDocument.PageInfo.Builder(595, 842, ++num).create());
              Canvas canvas = page.getCanvas();
              canvas.drawText("Fincket    /    Transactions", 40, 46, heading);
              canvas.drawText("IRT    ·    " + num, 500, 46, ink);
              canvas.drawLine(40, 58, 555, 58, heading);
              y = 76;
            }
            int top = block.getLineTop(start), end = start + 1;
            while (end < block.getLineCount() && y + block.getLineBottom(end) - top < 796) end++;
            int height = block.getLineBottom(end - 1) - top;
            Canvas canvas = page.getCanvas();
            canvas.save();
            canvas.clipRect(40, y, 555, y + height);
            canvas.translate(40, y - top);
            block.draw(canvas);
            canvas.restore();
            y += height + 14;
            start = end;
          }
        }
      } finally {
        if (page != null) doc.finishPage(page);
      }
      doc.writeTo(out);
    } finally {
      doc.close();
    }
  }
}
