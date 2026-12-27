import com.fincket.app.util.*;
import java.io.*;
import java.math.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

public class ReleaseTest {
  private static int n;

  private static void test(boolean ok) {
    if (!ok) throw new AssertionError(n + 1);
    n++;
  }

  public static void main(String[] args) throws Exception {
    test(FinanceMath.minor(new BigDecimal("0.005")) == 1);
    test(FinanceMath.minor(new BigDecimal("1.005")) == 101);
    test(FinanceMath.total(Arrays.asList(10L, 20L)).compareTo(new BigDecimal(".30")) == 0);
    test(FinanceMath.threshold(new BigDecimal(".24"), new BigDecimal(".30")) == 80);
    test(FinanceMath.threshold(new BigDecimal(".23"), new BigDecimal(".30")) == 0);
    test(FinanceMath.threshold(new BigDecimal(".30"), new BigDecimal(".30")) == 100);
    test(FinanceMath.threshold(new BigDecimal(".31"), new BigDecimal(".30")) == 100);
    for (String invalid : new String[] {"0.004", "0", "-1", "10000000000000.01"}) {
      try {
        FinanceMath.minor(new BigDecimal(invalid));
        throw new AssertionError();
      } catch (NumberFormatException expected) {
        test(true);
      }
    }
    String[] row = {"2026-03-20", "Expense", "خرید", "120.50", "=1+2, شام \"من\" & <ب>\nسطر دوم"};
    List<String[]> rows = Collections.singletonList(row);
    test(LedgerExport.matches(row, LedgerExport.normalize("۱۲۰٫۵"), 2, "خرید", row[0], row[0]));
    test(LedgerExport.matches(row, "شام", 0, "", "", ""));
    test(!LedgerExport.matches(row, "", 1, "", "", ""));
    test(!LedgerExport.matches(row, "", 0, "food", "", ""));
    test(!LedgerExport.matches(row, "", 0, "", "2026-03-21", ""));
    test(!LedgerExport.matches(row, "", 0, "", "", "2026-03-19"));
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    LedgerExport.csv(out, rows);
    String csv = new String(out.toByteArray(), StandardCharsets.UTF_8);
    test(csv.startsWith("\ufeff"));
    test(csv.contains("\"'=1+2,"));
    test(csv.contains("\"\"من\"\""));
    ByteArrayOutputStream sheet = new ByteArrayOutputStream();
    LedgerExport.xlsx(sheet, rows);
    int parts = 0;
    try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(sheet.toByteArray()))) {
      ZipEntry e;
      while ((e = zip.getNextEntry()) != null) {
        parts++;
        if (e.getName().endsWith("sheet1.xml")) {
          String xml = new String(zip.readAllBytes(), StandardCharsets.UTF_8);
          test(xml.contains("&amp; &lt;ب&gt;"));
          test(!xml.contains("<f>"));
          test(xml.contains("<v>120.50</v>"));
        }
      }
    }
    test(parts == 5);
    if (args.length == 1) {
      java.nio.file.Files.write(java.nio.file.Path.of(args[0] + ".xlsx"), sheet.toByteArray());
      java.nio.file.Files.write(java.nio.file.Path.of(args[0] + ".csv"), out.toByteArray());
    }
    System.out.println(n + " release checks passed");
  }
}
