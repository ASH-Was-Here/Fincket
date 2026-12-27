import com.fincket.app.util.ReportClient;
import com.fincket.app.util.ReportClient.Result;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.cert.Certificate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import javax.net.ssl.HttpsURLConnection;

/** JVM test. HTTPS is replaced locally for this process. No requests leave the test. */
public final class ReportClientTest {
  private static final String ID = "deadbeef-dead-4000-8000-000000000001";
  private static final String TEXT = "آزمون فینکت\nSubject: Example\nCoffee ☕ ۱۲۳";
  private static final String SCRIPT =
      "https://script.google.com/macros/s/FincketExampleTesting_001-23456/exec";
  private static final String REDIRECT =
      "https://script.googleusercontent.com/macros/echo?user_content_key=example";
  private static final String RELAY = "https://reports.example.org/v1/reports";
  private static final ArrayDeque<Fake> replies = new ArrayDeque<>();
  private static final List<Fake> calls = new ArrayList<>();
  private static int n;

  private static void ok(boolean condition) {
    if (!condition) throw new AssertionError("client check " + (n + 1));
    n++;
  }

  private static final class Fake extends HttpsURLConnection {
    final String data, location;
    final ByteArrayOutputStream received = new ByteArrayOutputStream();
    String type = "text/plain; charset=UTF-8";
    boolean closed;

    Fake(int status, String data, String location) {
      super(null);
      this.responseCode = status;
      this.data = data;
      this.location = location;
    }

    void bind(URL dest) {
      this.url = dest;
    }

    @Override
    public int getResponseCode() throws IOException {
      if (responseCode < 0) throw new SocketTimeoutException();
      return responseCode;
    }

    @Override
    public OutputStream getOutputStream() {
      return received;
    }

    @Override
    public InputStream getInputStream() {
      return new ByteArrayInputStream(data.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public String getContentType() {
      return type;
    }

    @Override
    public String getHeaderField(String name) {
      if ("Location".equals(name)) return location;
      if ("X-Fincket-Report".equals(name)) return data;
      return null;
    }

    @Override
    public void disconnect() {
      closed = true;
    }

    @Override
    public void connect() {}

    @Override
    public boolean usingProxy() {
      return false;
    }

    @Override
    public String getCipherSuite() {
      return "";
    }

    @Override
    public Certificate[] getLocalCertificates() {
      return null;
    }

    @Override
    public Certificate[] getServerCertificates() {
      return null;
    }
  }

  private static Result post(String endpoint, Fake... responses) {
    calls.clear();
    for (Fake response : responses) replies.add(response);
    Result result = ReportClient.post(endpoint, TEXT, ID);
    if (!replies.isEmpty()
        || calls.size() != responses.length
        || calls.stream().anyMatch(c -> !c.closed))
      throw new AssertionError("Unexpected connection count or unclosed response");
    return result;
  }

  private static Result direct(int code, String reply) {
    return post(SCRIPT, new Fake(code, reply, null));
  }

  public static void main(String[] args) throws Exception {
    URL.setURLStreamHandlerFactory(
        protocol ->
            !"https".equals(protocol)
                ? null
                : new URLStreamHandler() {
                  @Override
                  protected URLConnection openConnection(URL url) {
                    if (replies.isEmpty()) throw new AssertionError("Unexpected connection");
                    Fake fake = replies.remove();
                    fake.bind(url);
                    calls.add(fake);
                    return fake;
                  }
                });
    ok(ReportClient.configured(SCRIPT));
    ok(ReportClient.configured(RELAY));
    for (String endpoint :
        new String[] {
          null,
          "",
          SCRIPT.replace("https", "http"),
          SCRIPT + "?secret=bad",
          SCRIPT.replace("/exec", "/dev"),
          SCRIPT + "#extra",
          SCRIPT.replace(".com/", ".com.invalid/"),
          SCRIPT.replace("script.google", "user@script.google"),
          "https://script.google.com/v1/reports",
          REDIRECT,
          RELAY + "?secret=bad",
          "https://user@example.org/v1/reports",
          "https://example.org/"
        }) ok(!ReportClient.configured(endpoint));
    ok(ReportClient.post("", TEXT, ID) == Result.MISCONFIGURED);
    ok(ReportClient.post(SCRIPT, " ", ID) == Result.ERROR);
    ok(ReportClient.post(SCRIPT, "a".repeat(2001), ID) == Result.ERROR);
    ok(ReportClient.post(SCRIPT, TEXT, "wrong-id") == Result.ERROR);
    ok(ReportClient.post(SCRIPT, "a\0b", ID) == Result.ERROR);
    String success = "FINCKET/1 ACCEPTED " + ID;
    Fake first = new Fake(302, "", REDIRECT);
    Fake second = new Fake(200, success, null);
    ok(post(SCRIPT, first, second) == Result.ACCEPTED);
    ok(first.getRequestMethod().equals("POST") && first.getURL().toString().equals(SCRIPT));
    ok(!first.getInstanceFollowRedirects() && !second.getInstanceFollowRedirects());
    ok(first.received.toString("UTF-8").equals("FINCKET/1 " + ID + "\n" + TEXT));
    ok(first.getRequestProperty("Content-Type").equals("text/plain; charset=UTF-8"));
    ok(second.getRequestMethod().equals("GET") && second.getURL().toString().equals(REDIRECT));
    ok(second.received.size() == 0 && second.getRequestProperty("X-Report-ID") == null);
    if (args.length > 0) Files.write(Path.of(args[0]), first.received.toByteArray());
    ok(post(SCRIPT, new Fake(303, "", REDIRECT), new Fake(200, success, null)) == Result.ACCEPTED);
    for (String target :
        new String[] {
          "http://script.googleusercontent.com/macros/echo?t=1",
          "https://script.googleusercontent.com.invalid/macros/echo?t=1",
          "https://accounts.google.com/signin",
          "https://other@script.googleusercontent.com/macros/echo?t=1",
          REDIRECT.replace(".com/", ".com:9000/"),
          REDIRECT.replace("/echo", "/else"),
          null
        }) {
      ok(post(SCRIPT, new Fake(302, "", target)) != Result.ACCEPTED);
    }
    ok(post(SCRIPT, new Fake(307, "", REDIRECT)) == Result.ERROR);
    ok(post(SCRIPT, new Fake(302, "", REDIRECT), new Fake(302, "", REDIRECT)) == Result.ERROR);
    ok(direct(200, success + "x") == Result.ERROR);
    ok(direct(200, "a".repeat(2048)) == Result.ERROR);
    ok(direct(200, "FINCKET/1 ACCEPTED " + ID.replace("0001", "0002")) == Result.ERROR);
    ok(direct(200, "FINCKET/1 LIMITED " + ID) == Result.LIMITED);
    ok(direct(200, "FINCKET/1 OFF " + ID) == Result.MISCONFIGURED);
    ok(direct(200, "FINCKET/1 UNCERTAIN " + ID) == Result.UNCERTAIN);
    ok(direct(200, "FINCKET/1 ERROR " + ID) == Result.ERROR);
    ok(direct(200, success) == Result.ACCEPTED);
    Fake signIn = new Fake(200, success, null);
    signIn.type = "text/html";
    ok(post(SCRIPT, signIn) == Result.MISCONFIGURED);
    ok(direct(-1, "") == Result.ERROR);
    ok(direct(429, "") == Result.LIMITED);
    ok(direct(403, "") == Result.MISCONFIGURED);
    ok(direct(500, success) == Result.ERROR);
    Fake legacy = new Fake(204, "accepted", null);
    ok(post(RELAY, legacy) == Result.ACCEPTED);
    ok(
        legacy.received.toString("UTF-8").equals(TEXT)
            && ID.equals(legacy.getRequestProperty("X-Report-ID")));
    ok(post(RELAY, new Fake(204, "", null)) == Result.ERROR);
    System.out.println(n + " client checks passed offline");
  }
}
