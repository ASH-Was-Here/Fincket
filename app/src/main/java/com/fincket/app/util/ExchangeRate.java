package com.fincket.app.util;

import android.content.Context;
import android.content.SharedPreferences;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;

/** Rates drive display and entry. The ledger always stores hundredths of one toman. */
public final class ExchangeRate {
  private static final ExecutorService IO = Executors.newSingleThreadExecutor();
  private static boolean running;
  private static final long TTL = 900000L;

  private static SharedPreferences prefs(Context c) {
    return c.getSharedPreferences("exchange_rate", Context.MODE_PRIVATE);
  }

  public static boolean english(Context c) {
    return "en".equals(c.getResources().getConfiguration().getLocales().get(0).getLanguage());
  }

  public static boolean wantsUsd(Context c) {
    int choice = com.fincket.app.FincketApp.prefs(c).getInt("currency", 0);
    return choice == 0 ? english(c) : choice == 2;
  }

  public static boolean connected(Context c) {
    android.net.ConnectivityManager cm = c.getSystemService(android.net.ConnectivityManager.class);
    android.net.NetworkCapabilities cap =
        cm == null ? null : cm.getNetworkCapabilities(cm.getActiveNetwork());
    return cap != null
        && cap.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED);
  }

  public static BigDecimal parse(String html) {
    Element label = Jsoup.parse(html).selectFirst("td.text-right:matchesOwn(^\\s*نرخ فعلی\\s*$)");
    Element value = label == null ? null : label.nextElementSibling();
    if (value == null || !value.tagName().equals("td") || !value.hasClass("text-left"))
      throw new IllegalArgumentException("Missing rate");
    StringBuilder digits = new StringBuilder();
    for (char ch : value.text().toCharArray()) {
      int d = Character.digit(ch, 10);
      if (d >= 0) digits.append(d);
      else if (ch != ',' && ch != '٬' && !Character.isWhitespace(ch))
        throw new IllegalArgumentException("Invalid rate");
    }
    BigDecimal rate = new BigDecimal(digits.toString());
    if (rate.signum() <= 0
        || digits.length() > 15
        || !value.text().trim().matches("(?:[\\p{Nd}]+|[\\p{Nd}]{1,3}(?:[,٬][\\p{Nd}]{3})+)"))
      throw new IllegalArgumentException("Invalid rate");
    return rate;
  }

  public static BigDecimal cached(Context c) {
    try {
      BigDecimal r = new BigDecimal(prefs(c).getString("rial", ""));
      return r.signum() > 0 ? r : null;
    } catch (Exception e) {
      return null;
    }
  }

  public static String money(Context c, double n) {
    return money(c, BigDecimal.valueOf(n));
  }

  public static String money(Context c, BigDecimal n) {
    BigDecimal r = cached(c);
    if (wantsUsd(c) && r != null)
      return NumberFormat.getCurrencyInstance(Locale.US)
          .format(n.multiply(BigDecimal.TEN).divide(r, 2, RoundingMode.HALF_UP));
    NumberFormat f =
        NumberFormat.getNumberInstance(english(c) ? Locale.US : Locale.forLanguageTag("fa"));
    f.setMaximumFractionDigits(2);
    return f.format(n) + (english(c) ? " IRT" : " تومان");
  }

  public static String unit(Context c) {
    return wantsUsd(c) && cached(c) != null ? "USD" : "IRT";
  }

  public static String status(Context c) {
    BigDecimal r = cached(c);
    String net =
        c.getString(
                connected(c) ? com.fincket.app.R.string.online : com.fincket.app.R.string.offline)
            + "\n";
    if (r == null) return net + c.getString(com.fincket.app.R.string.no_rate);
    long t = prefs(c).getLong("time", 0);
    return net
        + "TGJU · 1 USD = "
        + r.movePointLeft(1).toPlainString()
        + " IRT · "
        + new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            .format(new java.util.Date(t))
        + ((System.currentTimeMillis() < t || System.currentTimeMillis() - t >= TTL)
            ? " · " + c.getString(com.fincket.app.R.string.cached)
            : "");
  }

  public static synchronized void refresh(Context context, Runnable changed) {
    request(
        context,
        false,
        ok -> {
          if (ok) changed.run();
        });
  }

  public interface Completion {
    void done(boolean success);
  }

  public static synchronized void request(Context context, boolean force, Completion changed) {
    Context c = context.getApplicationContext();
    long age = System.currentTimeMillis() - prefs(c).getLong("time", 0);
    if (running || (!force && cached(c) != null && age >= 0 && age < TTL)) {
      if (force) changed.done(false);
      return;
    }
    long revision = com.fincket.app.FincketApp.revision;
    running = true;
    IO.execute(
        () -> {
          boolean ok = false;
          try {
            BigDecimal r =
                parse(
                    Jsoup.connect("https://www.tgju.org/profile/price_dollar_rl")
                        .followRedirects(false)
                        .timeout(15000)
                        .userAgent("Mozilla/5.0")
                        .maxBodySize(4000000)
                        .get()
                        .outerHtml());
            synchronized (LocalBackup.class) {
              if (revision != com.fincket.app.FincketApp.revision)
                throw new IllegalStateException();
              prefs(c)
                  .edit()
                  .putString("rial", r.toPlainString())
                  .putLong("time", System.currentTimeMillis())
                  .apply();
              ok = true;
            }
          } catch (Exception ignored) {
          } finally {
            synchronized (ExchangeRate.class) {
              running = false;
            }
          }
          boolean result = ok;
          new android.os.Handler(android.os.Looper.getMainLooper())
              .post(() -> changed.done(result));
        });
  }
}
