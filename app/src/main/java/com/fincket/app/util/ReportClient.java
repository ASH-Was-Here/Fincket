package com.fincket.app.util;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;
import javax.net.ssl.HttpsURLConnection;

/** The only inputs are a build-time HTTPS URL, confirmed text and a random submission ID. */
public final class ReportClient {
  public enum Result {
    IDLE,
    SENDING,
    ACCEPTED,
    LIMITED,
    MISCONFIGURED,
    UNCERTAIN,
    ERROR
  }

  private static final String VERSION = "FINCKET/1 ";
  private static final Pattern SCRIPT =
      Pattern.compile("https://script[.]google[.]com/macros/s/[A-Za-z0-9_-]{16,256}/exec");
  private static final Pattern ID =
      Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}");

  private ReportClient() {}

  private static boolean cleanHttps(URI url) {
    return "https".equalsIgnoreCase(url.getScheme())
        && url.getHost() != null
        && url.getRawUserInfo() == null
        && url.getRawFragment() == null;
  }

  public static boolean configured(String endpoint) {
    if (endpoint == null) return false;
    if (SCRIPT.matcher(endpoint).matches()) return true;
    // Preserve support for the optional self-hosted relay.
    try {
      URI url = URI.create(endpoint);
      return cleanHttps(url)
          && url.getRawQuery() == null
          && !"script.google.com".equalsIgnoreCase(url.getHost())
          && !"script.googleusercontent.com".equalsIgnoreCase(url.getHost())
          && "/v1/reports".equals(url.getRawPath());
    } catch (IllegalArgumentException invalid) {
      return false;
    }
  }

  private static HttpsURLConnection open(URI uri) throws IOException {
    HttpsURLConnection connection = (HttpsURLConnection) uri.toURL().openConnection();
    connection.setInstanceFollowRedirects(false);
    connection.setUseCaches(false);
    connection.setConnectTimeout(10000);
    connection.setReadTimeout(25000);
    connection.setRequestProperty("Accept", "text/plain");
    return connection;
  }

  public static Result post(String endpoint, String message, String requestId) {
    if (!configured(endpoint)) return Result.MISCONFIGURED;
    if (message == null
        || message.trim().isEmpty()
        || message.length() > 2000
        || message.indexOf(0) >= 0
        || requestId == null
        || !ID.matcher(requestId).matches()) return Result.ERROR;

    boolean google = SCRIPT.matcher(endpoint).matches();
    byte[] body =
        (google ? VERSION + requestId + "\n" + message : message).getBytes(StandardCharsets.UTF_8);
    HttpsURLConnection post = null;
    try {
      post = open(URI.create(endpoint));
      post.setRequestMethod("POST");
      post.setRequestProperty("Content-Type", "text/plain; charset=UTF-8");
      if (!google) post.setRequestProperty("X-Report-ID", requestId);
      post.setFixedLengthStreamingMode(body.length);
      post.setDoOutput(true);
      try (OutputStream out = post.getOutputStream()) {
        out.write(body);
      }
      int code = post.getResponseCode();
      if (code == 429) return Result.LIMITED;
      if (code == 401 || code == 403 || code == 404) return Result.MISCONFIGURED;
      if (!google) {
        return code == 204 && "accepted".equals(post.getHeaderField("X-Fincket-Report"))
            ? Result.ACCEPTED
            : Result.ERROR;
      }
      if (code == 200) return readReceipt(post, requestId);
      if (code != 302 && code != 303) return Result.ERROR;
      String location = post.getHeaderField("Location");
      if (location == null || location.length() > 8192) return Result.ERROR;
      URI target = URI.create(location);
      if (!cleanHttps(target)
          || !"script.googleusercontent.com".equalsIgnoreCase(target.getHost())
          || (target.getPort() != -1 && target.getPort() != 443)
          || !"/macros/echo".equals(target.getRawPath())
          || target.getRawQuery() == null
          || target.getRawQuery().isEmpty()) {
        return Result.MISCONFIGURED;
      }
      // ContentService uses a one-time URL. Never replay the report body during a redirect.
      HttpsURLConnection get = open(target);
      try {
        get.setRequestMethod("GET");
        int status = get.getResponseCode();
        if (status == 429) return Result.LIMITED;
        return status == 200 ? readReceipt(get, requestId) : Result.ERROR;
      } finally {
        get.disconnect();
      }
    } catch (IOException | RuntimeException ignored) {
      // The caller keeps the message and the same ID for a manual retry. No payload logging.
      return Result.ERROR;
    } finally {
      if (post != null) post.disconnect();
    }
  }

  private static Result readReceipt(HttpsURLConnection c, String id) throws IOException {
    String contentType = c.getContentType();
    if (contentType == null || !"text/plain".equalsIgnoreCase(contentType.split(";", 2)[0].trim()))
      return Result.MISCONFIGURED;
    try (InputStream source = c.getInputStream()) {
      ByteArrayOutputStream buffer = new ByteArrayOutputStream();
      byte[] bytes = new byte[128];
      int n;
      while ((n = source.read(bytes)) != -1) {
        if (buffer.size() + n > 160) return Result.ERROR;
        buffer.write(bytes, 0, n);
      }
      String receipt = new String(buffer.toByteArray(), StandardCharsets.UTF_8).trim();
      if (receipt.equals(VERSION + "ACCEPTED " + id)) return Result.ACCEPTED;
      if (receipt.equals(VERSION + "LIMITED " + id)) return Result.LIMITED;
      if (receipt.equals(VERSION + "OFF " + id)) return Result.MISCONFIGURED;
      if (receipt.equals(VERSION + "UNCERTAIN " + id)) return Result.UNCERTAIN;
      return Result.ERROR;
    }
  }
}
