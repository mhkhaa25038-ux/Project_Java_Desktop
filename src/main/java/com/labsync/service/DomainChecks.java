package com.labsync.service;

import java.time.*;
import java.util.Set;

/** Pure domain guards (also exercised offline in BusinessRulesSmoke). */
public final class DomainChecks {
  private DomainChecks() {}
  public static boolean overlaps(LocalDateTime aStart,LocalDateTime aEnd,LocalDateTime bStart,LocalDateTime bEnd) {
    return aStart.isBefore(bEnd) && aEnd.isAfter(bStart);
  }
  public static boolean overlaps(LocalTime aStart,LocalTime aEnd,LocalTime bStart,LocalTime bEnd) {
    return aStart.isBefore(bEnd) && aEnd.isAfter(bStart);
  }
  public static void requireSessionWindow(LocalDateTime start,LocalDateTime end,LocalDate first,LocalDate last) {
    if (!start.isBefore(end) || !start.toLocalDate().equals(end.toLocalDate()))
      throw new IllegalArgumentException("Session must begin and end on the same day, with a positive duration.");
    if (start.toLocalDate().isBefore(first) || end.toLocalDate().isAfter(last))
      throw new IllegalArgumentException("Session must be within batch date range.");
  }
  public static String sessionEditBlock(String status,LocalDateTime start,LocalDateTime now,long attendance,long allocations){
    if(!"SCHEDULED".equals(status))return "Session locked: only scheduled sessions may change.";
    if(start==null||!start.isAfter(now))return "Session locked: it has already started.";
    if(attendance>0)return "Session locked: attendance data exists.";
    if(allocations>0)return "Session locked: room allocation history exists.";
    return "";
  }
  public static void requireAttendanceWindow(LocalDateTime startsAt,LocalDateTime now, String state) {
    if (startsAt.isAfter(now)) throw new IllegalArgumentException("Attendance cannot be recorded before the practical session begins.");
    if (!Set.of("PRESENT", "ABSENT", "LATE", "EXCUSED").contains(state))
      throw new IllegalArgumentException("Invalid attendance state.");
  }
  public static void requireNonblank(String value, String field) {
    if (value == null || value.isBlank()) throw new IllegalArgumentException(field+" is required.");
  }
  public static void requireChoice(String field, String value, String... accepted) {
    if (value == null || !Set.of(accepted).contains(value))
      throw new IllegalArgumentException(field+" must be one of: "+String.join(", ",accepted));
  }
  public static void requireCapacity(int max, long enrolled) {
    if (max <= 0 || max < enrolled) throw new IllegalArgumentException("Capacity cannot be below active enrollment or zero.");
  }
}
