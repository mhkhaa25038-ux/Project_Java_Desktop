package com.labsync;

import com.labsync.dao.Database;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** Regression test for the Connector/J LocalDateTime / Timestamp ClassCastException. */
public final class TemporalMappingSmoke {
  public static void main(String[] args) {
    if(!(Database.sqlValue(LocalDateTime.of(2026, 10, 28, 13, 13)) instanceof Timestamp))
      throw new AssertionError("LocalDateTime must be converted to Timestamp");
    if(!(Database.sqlValue(LocalDate.of(2026, 10, 28)) instanceof java.sql.Date))
      throw new AssertionError("LocalDate must be converted to sql.Date");
    if(!(Database.sqlValue(LocalTime.of(13, 13)) instanceof java.sql.Time))
      throw new AssertionError("LocalTime must be converted to sql.Time");
    System.out.println("PASS - JDBC temporal mapping");
  }
}
