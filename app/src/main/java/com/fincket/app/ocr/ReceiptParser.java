package com.fincket.app.ocr;

import java.util.regex.*;

public final class ReceiptParser {
  public String amount = "", date = "", shop = "", currency = "";

  public static String normalize(String s) {
    StringBuilder b = new StringBuilder();
    for (char c : s.toCharArray()) {
      int d = Character.digit(c, 10);
      b.append(d >= 0 ? (char) ('0' + d) : c);
    }
    return b.toString().replace('ي', 'ی').replace('ك', 'ک').replace('٬', ',').replace('٫', '.');
  }

  public static ReceiptParser parse(String raw) {
    ReceiptParser r = new ReceiptParser();
    String s = normalize(raw);
    int best = 0;
    for (String line : s.split("\\r?\\n")) {
      line = line.trim();
      if (line.isEmpty()) continue;
      String l = line.toLowerCase(java.util.Locale.ROOT);
      if (r.shop.isEmpty() && line.matches(".*\\p{L}.*")) r.shop = line;
      Matcher dt =
          Pattern.compile("(?<!\\d)(\\d{4})[-/](\\d{1,2})[-/](\\d{1,2})(?!\\d)").matcher(line);
      if (r.date.isEmpty() && dt.find())
        r.date =
            String.format(
                java.util.Locale.US,
                "%04d-%02d-%02d",
                Integer.parseInt(dt.group(1)),
                Integer.parseInt(dt.group(2)),
                Integer.parseInt(dt.group(3)));
      int score =
          l.matches(".*(subtotal|sub total|tax|discount|مالیات|تخفیف|جمع جزء).*")
              ? 0
              : l.matches(".*(grand total|amount due|مبلغ نهایی|قابل پرداخت|جمع کل|الإجمالي).*")
                  ? 3
                  : l.matches(".*(total|مجموع|جمع).*") ? 2 : 0;
      if (score > 0 && score >= best) {
        Matcher m = Pattern.compile("[0-9]+(?:[,][0-9]{3})*(?:\\.[0-9]+)?").matcher(line);
        String a = "";
        while (m.find()) a = m.group().replace(",", "");
        if (!a.isEmpty()) {
          r.amount = a;
          best = score;
          r.currency = l.contains("تومان") ? "toman" : l.contains("ریال") ? "rial" : "";
        }
      }
    }
    return r;
  }
}
