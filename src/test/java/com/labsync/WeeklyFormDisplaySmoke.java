package com.labsync;

import com.labsync.view.FxTablePresentation;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.time.temporal.WeekFields;

/** Basic, UI-independent regression check for the weekly-shift presentation. */
public final class WeeklyFormDisplaySmoke {
  public static void main(String[] args) {
    String shown = FxTablePresentation.display("weekday", 2);
    if (!shown.contains("Tuesday") || !shown.contains("weekly"))
      throw new AssertionError("Weekday mapping must show the English weekday and recurrence: " + shown);
    LocalDate start = LocalDate.of(2026, 11, 2);
    LocalDate firstTuesday = start.with(TemporalAdjusters.nextOrSame(DayOfWeek.TUESDAY));
    if (!firstTuesday.equals(LocalDate.of(2026, 11, 3)))
      throw new AssertionError("Incorrect first Tuesday: " + firstTuesday);
    if (firstTuesday.get(WeekFields.ISO.weekOfWeekBasedYear()) != 45)
      throw new AssertionError("Incorrect ISO week");
    if (!FxTablePresentation.title("class_start_date").equals("Course Starts"))
      throw new AssertionError("Class date heading must be clear");
    System.out.println("PASS: weekday labels, recurrence and course-range headings");
  }
}
