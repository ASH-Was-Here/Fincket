package com.fincket.app;

import java.util.Locale;

public final class ReceiptCategoryClassifier {
  private ReceiptCategoryClassifier() {}

  public static String suggest(String text) {
    String s = text == null ? "" : text.toLowerCase(Locale.ROOT);
    if (has(
        s,
        "restaurant",
        "cafe",
        "food",
        "رستوران",
        "کافه",
        "غذا",
        "سوپرمارکت",
        "فروشگاه مواد غذایی")) return "Food";
    if (has(s, "taxi", "uber", "fuel", "gas station", "بنزین", "تاکسی", "اسنپ", "مترو"))
      return "Transport";
    if (has(s, "pharmacy", "clinic", "hospital", "داروخانه", "درمانگاه", "بیمارستان"))
      return "Health";
    if (has(s, "electricity", "water bill", "internet", "قبض برق", "آب و فاضلاب", "اینترنت"))
      return "Bills";
    if (has(s, "clothing", "shoe", "پوشاک", "کفش")) return "Shopping";
    return "Other";
  }

  private static boolean has(String s, String... keys) {
    for (String k : keys) if (s.contains(k)) return true;
    return false;
  }
}
