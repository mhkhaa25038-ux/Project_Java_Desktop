package com.labsync.common;

import java.util.Locale;
import java.util.Set;

/**
 * One semantic status palette across all LabSync screens.
 * UI styling only: does not change a stored status or a workflow transition.
 *
 * A class can be OPEN (enrolling) while an incident can be OPEN (awaiting a technician).
 * Context is therefore needed to avoid treating every 'Open' as healthy.
 */
public final class StatusPalette {
  private StatusPalette() {}
  private static final Set<String> INCIDENT_SCREENS = Set.of(
      "Incidents / OP9", "Report Equipment Incident", "Report: Incidents");

  public static String cssClass(String screen, String field, String displayedValue) {
    String text = displayedValue == null ? "" : displayedValue.trim()
        .toUpperCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
    if (text.isEmpty() || text.equals("—") || text.equals("NOT_RECORDED"))
      return "status-neutral";

    if ("severity".equals(field)) return switch (text) {
      case "HIGH", "CRITICAL" -> "status-danger";
      case "MEDIUM" -> "status-warning";
      default -> "status-neutral";
    };
    if ("is_active".equals(field) || "is_enabled".equals(field))
      return text.equals("ACTIVE") || text.equals("1") || text.equals("TRUE")
          ? "status-success" : "status-neutral";

    boolean incident = INCIDENT_SCREENS.contains(screen);
    if ("status".equals(field) && incident) return switch(text) {
      case "OPEN", "PENDING", "PENDING_ASSIGNMENT", "ASSIGNED", "ACCEPTED",
           "IN_PROGRESS", "UNDER_REPAIR" -> "status-warning";
      case "RESOLVED", "CLOSED", "TICKET_CLOSED" -> "status-success";
      default -> general(text);
    };
    return general(text);
  }

  private static String general(String text) {
    return switch(text) {
      case "ACTIVE", "OPEN", "WORKING", "COMPLETED", "RESOLVED", "CLOSED",
           "PRESENT", "ASSIGNED", "LAB_ASSIGNED", "TEACHING", "IN_PROGRESS",
           "AVAILABLE", "OPERATIONAL", "FIXED", "REPAIRED" -> "status-success";
      case "FAULTY", "FAILED", "ERROR", "BROKEN", "ABSENT", "CRITICAL", "HIGH" -> "status-danger";
      case "MAINTENANCE", "UNDER_MAINTENANCE", "UNDER_REPAIR", "REPAIRING", "LATE",
           "MEDIUM", "PENDING", "PENDING_ASSIGNMENT", "ACCEPTED", "PLANNED",
           "SCHEDULED", "UPCOMING", "AWAITING" -> "status-warning";
      case "INACTIVE", "CANCELLED", "RELEASED", "LAB_ASSIGNMENT_CANCELLED",
           "ROOM_ASSIGNMENT_CANCELLED", "UNASSIGNED", "ENDED", "EXCUSED", "LOW",
           "NOT_RECORDED", "UNKNOWN" -> "status-neutral";
      default -> "status-neutral";
    };
  }

  /** A consistent semantic color for status-related dashboard metrics/charts. */
  public static String chartColor(String metricLabel) {
    String label = metricLabel == null ? "" : metricLabel.toLowerCase(Locale.ROOT);
    if(label.contains("faulty") || label.contains("incident") || label.contains("absent")) return "#B42335";
    if(label.contains("working") || label.contains("completed") || label.contains("active")
        || label.contains("present")) return "#16824B";
    if(label.contains("upcoming") || label.contains("pending") || label.contains("maintenance")) return "#B77918";
    return "#776D73";
  }
}
