package com.fincket.app.util;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

/** Transaction exports use original toman amounts and ISO dates, independent of exchange rate. */
public final class LedgerExport {
  private LedgerExport() {}

  public static String normalize(String value) {
    StringBuilder b = new StringBuilder();
    for (char c : value.trim().toLowerCase(Locale.ROOT).toCharArray()) {
      int digit = Character.digit(c, 10);
      b.append(
          digit >= 0 ? (char) ('0' + digit) : c == 'ي' ? 'ی' : c == 'ك' ? 'ک' : c == '٫' ? '.' : c);
    }
    return b.toString();
  }

  public static boolean matches(
      String[] row, String term, int type, String category, String start, String end) {
    if (type == 1 && !"Income".equals(row[1]) || type == 2 && !"Expense".equals(row[1]))
      return false;
    if (!category.isEmpty() && !category.equals(row[2])) return false;
    if (row[0].compareTo(start) < 0 || !end.isEmpty() && row[0].compareTo(end) > 0) return false;
    return term.isEmpty()
        || normalize(row[0] + " " + row[1] + " " + row[2] + " " + row[3] + " " + row[4])
            .contains(term);
  }

  private static final String[] HEADER = {
    "Date", "Type", "Category", "Amount (IRT)", "Description"
  };

  private static String safeCsv(String text) {
    String stripped = text.replaceFirst("^[\\p{Z}\\p{Cc}\\p{Cf}]+", "");
    if (!stripped.isEmpty() && "=+-@＝＋－＠".indexOf(stripped.charAt(0)) >= 0
        || text.startsWith("\t")
        || text.startsWith("\r")
        || text.startsWith("\n")) text = "'" + text;
    return "\"" + text.replace("\"", "\"\"") + "\"";
  }

  public static void csv(OutputStream out, List<String[]> rows) throws IOException {
    Writer w = new BufferedWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8));
    w.write('\ufeff');
    for (int i = -1; i < rows.size(); i++) {
      String[] row = i < 0 ? HEADER : rows.get(i);
      for (int col = 0; col < 5; col++) {
        if (col > 0) w.write(',');
        w.write(safeCsv(row[col]));
      }
      w.write("\r\n");
    }
    w.flush();
  }

  private static String xml(String s) {
    return s.replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F\\uFFFE\\uFFFF]", "")
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;");
  }

  private static void part(ZipOutputStream zip, String path, String body) throws IOException {
    zip.putNextEntry(new ZipEntry(path));
    zip.write(body.getBytes(StandardCharsets.UTF_8));
    zip.closeEntry();
  }

  /** Inline string cells are always literal, including descriptions starting with '='. */
  public static void xlsx(OutputStream out, List<String[]> rows) throws IOException {
    if (rows.size() >= 1048576) throw new IOException();
    String main = "http://schemas.openxmlformats.org/spreadsheetml/2006/main";
    String rel = "http://schemas.openxmlformats.org/officeDocument/2006/relationships";
    String root =
        "<Relationships"
            + " xmlns='http://schemas.openxmlformats.org/package/2006/relationships'><Relationship"
            + " Id='rId1' Type='"
            + rel;
    String type = "application/vnd.openxmlformats-officedocument.spreadsheetml.";
    try (ZipOutputStream zip = new ZipOutputStream(out)) {
      part(
          zip,
          "[Content_Types].xml",
          "<Types xmlns='http://schemas.openxmlformats.org/package/2006/content-types'><Default"
              + " Extension='rels'"
              + " ContentType='application/vnd.openxmlformats-package.relationships+xml'/><Default"
              + " Extension='xml' ContentType='application/xml'/><Override"
              + " PartName='/xl/workbook.xml' ContentType='"
              + type
              + "sheet.main+xml'/><Override PartName='/xl/worksheets/sheet1.xml' ContentType='"
              + type
              + "worksheet+xml'/></Types>");
      part(
          zip, "_rels/.rels", root + "/officeDocument' Target='xl/workbook.xml'/></Relationships>");
      part(
          zip,
          "xl/workbook.xml",
          "<workbook xmlns='"
              + main
              + "' xmlns:r='"
              + rel
              + "'><sheets><sheet name='Fincket' sheetId='1' r:id='rId1'/></sheets></workbook>");
      part(
          zip,
          "xl/_rels/workbook.xml.rels",
          root + "/worksheet' Target='worksheets/sheet1.xml'/></Relationships>");
      zip.putNextEntry(new ZipEntry("xl/worksheets/sheet1.xml"));
      Writer w = new BufferedWriter(new OutputStreamWriter(zip, StandardCharsets.UTF_8));
      w.write(
          "<worksheet xmlns='"
              + main
              + "'><cols><col min='1' max='4' width='22' customWidth='1'/><col min='5' max='5'"
              + " width='56' customWidth='1'/></cols><sheetData>");
      for (int i = -1; i < rows.size(); i++) {
        String[] row = i < 0 ? HEADER : rows.get(i);
        w.write("<row r='" + (i + 2) + "'>");
        for (int col = 0; col < 5; col++) {
          if (row[col].length() > 32767) throw new IOException();
          String address = "" + (char) ('A' + col) + (i + 2);
          if (i >= 0 && col == 3)
            w.write(
                "<c r='"
                    + address
                    + "'><v>"
                    + new java.math.BigDecimal(row[col]).toPlainString()
                    + "</v></c>");
          else
            w.write(
                "<c r='"
                    + address
                    + "' t='inlineStr'><is><t xml:space='preserve'>"
                    + xml(row[col])
                    + "</t></is></c>");
        }
        w.write("</row>");
      }
      w.write("</sheetData><autoFilter ref='A1:E" + (rows.size() + 1) + "'/></worksheet>");
      w.flush();
      zip.closeEntry();
      zip.finish();
    }
  }
}
