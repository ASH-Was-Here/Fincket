package com.fincket.app.util;

import android.content.Context;
import android.icu.text.SimpleDateFormat;
import android.icu.util.TimeZone;
import java.util.Locale;

public final class DisplayDate {
  private DisplayDate() {}

  public static String format(Context context, String iso) {
    if (iso == null) return "";
    if (!"fa".equals(context.getResources().getConfiguration().getLocales().get(0).getLanguage()))
      return iso;
    try {
      java.text.SimpleDateFormat parser = new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US);
      parser.setLenient(false);
      parser.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
      SimpleDateFormat output =
          new SimpleDateFormat("yyyy/MM/dd", Locale.forLanguageTag("fa-IR-u-ca-persian"));
      output.setTimeZone(TimeZone.getTimeZone("UTC"));
      return output.format(parser.parse(DateKey.normalize(iso)));
    } catch (Exception e) {
      return iso;
    }
  }
}
