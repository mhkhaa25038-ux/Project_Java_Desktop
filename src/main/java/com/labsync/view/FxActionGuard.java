package com.labsync.view;

import java.util.Map;
import java.util.Set;

/** Converts existing row-level action restrictions into consistent error messages. */
final class FxActionGuard {
  private FxActionGuard() {}

  private static boolean usesEditState(String page, String action) {
    return switch (page) {
      case "Technologies", "Batches / OP2", "Batch Weekly Shifts" ->
        Set.of("Edit selected", "Delete selected", "Remove selected").contains(action);
      case "Practical Sessions / OP4" -> Set.of("Reschedule", "Cancel session").contains(action);
      case "Laboratories / OP6", "Computers / OP7" -> Set.of("Edit selected", "Delete selected").contains(action);
      case "Lab Allocations / OP5" -> Set.of("Edit room allocation", "Release lab").contains(action);
      case "Computer Placement / OP8" -> Set.of("Edit computer placement", "Detach computer").contains(action);
      case "Incidents / OP9" -> Set.of("Edit incident", "Delete mistaken incident").contains(action);
      default -> false;
    };
  }

  static void requireAllowed(String page, String action, Map<String,Object> row) {
    if (row == null) throw new IllegalArgumentException("Select a row in the table first.");
    if (usesEditState(page, action)) {
      String state = String.valueOf(row.get("edit_state"));
      if (!"Editable".equals(state)) {
        String reason = state.startsWith("Locked:") ? state.substring("Locked:".length()).strip() : state;
        if (reason.isBlank() || "null".equals(reason)) reason = "edit permission could not be verified";
        throw new IllegalArgumentException("This record is locked. This action is not allowed. Reason: " + reason + ".");
      }
    }
    if ("Change Class Status".equals(action) && Set.of("COMPLETED", "CANCELLED").contains(String.valueOf(row.get("status"))))
      throw new IllegalArgumentException("This class is closed. Its status cannot be changed.");
    if ("Complete selected session".equals(action) && !"Ready to complete".equals(String.valueOf(row.get("completion_state")))) {
      String reason = String.valueOf(row.get("completion_state"));
      if (reason.isBlank() || "null".equals(reason)) reason = "completion requirements could not be verified";
      throw new IllegalArgumentException("This session cannot be completed. Reason: " + reason + ".");
    }
    if ("Next state / repair".equals(action) && "CLOSED".equals(String.valueOf(row.get("status"))))
      throw new IllegalArgumentException("This incident ticket is closed and cannot be processed further.");
  }
}
