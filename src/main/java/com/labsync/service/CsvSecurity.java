package com.labsync.service;

/** Escapes spreadsheet formulas and double-quotes when exporting untrusted CSV data. */
public final class CsvSecurity {
  private CsvSecurity() {}
  public static String escapeCell(String value) {
    String safe=value==null?"":value;
    String leading=safe.stripLeading();
    if (!leading.isEmpty() && "=+-@\t\r".indexOf(leading.charAt(0))>=0)
      safe="'"+safe;
    return "\""+safe.replace("\"","\"\"")+"\"";
  }
}
