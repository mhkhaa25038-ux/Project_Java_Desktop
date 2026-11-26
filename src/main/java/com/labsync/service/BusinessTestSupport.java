package com.labsync.service;
import java.sql.Timestamp;
/** Date and time conversion exposed for smoke tests. */
public final class BusinessTestSupport extends BusinessRules {
  public static Timestamp ts(String value){return BusinessRules.ts(value);}
}
