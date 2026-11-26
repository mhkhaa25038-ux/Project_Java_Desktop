package com.labsync;

import com.labsync.common.StatusPalette;

/** Dependency-free smoke test for semantic status colors (no database required). */
public final class StatusPaletteSmoke {
  private static int checked;
  private static void expect(String page,String column,String value,String color){
    String result=StatusPalette.cssClass(page,column,value);
    if(!color.equals(result))
      throw new AssertionError(page+" / "+column+" / "+value+" => "+result+", expected "+color);
    checked++;
  }
  public static void main(String[] args){
    String green="status-success",red="status-danger",amber="status-warning",gray="status-neutral";
    expect("Computers / OP7","status","WORKING",green);
    expect("Computers / OP7","status","Faulty",red);
    expect("Computers / OP7","status","Under Maintenance",amber);
    expect("Technologies","is_active","Active",green);
    expect("User Accounts / OP10","is_active","Inactive",gray);
    expect("Batches / OP2","status","Open",green);
    expect("Batches / OP2","status","In Progress",green);
    expect("Batches / OP2","status","Completed",green);
    expect("Batches / OP2","status","Cancelled",gray);
    expect("Report: Session Usage","session_status","Scheduled",amber);
    expect("Report: Session Usage","session_status","Completed",green);
    expect("Report: Session Usage","session_status","Cancelled",gray);
    expect("Incidents / OP9","status","Pending Assignment",amber);
    expect("Incidents / OP9","status","Assigned",amber);
    expect("Incidents / OP9","status","Under Repair",amber);
    expect("Report: Incidents","status","OPEN",amber);
    expect("Report: Incidents","status","RESOLVED",green);
    expect("Report: Incidents","status","Ticket Closed",green);
    expect("Report: Incidents","severity","Critical",red);
    expect("Report: Incidents","severity","High",red);
    expect("Report: Incidents","severity","Medium",amber);
    expect("Report: Incidents","severity","Low",gray);
    expect("Report: Attendance","attendance_status","Present",green);
    expect("Report: Attendance","attendance_status","Absent",red);
    expect("Report: Attendance","attendance_status","Late",amber);
    expect("Report: Attendance","attendance_status","Excused",gray);
    expect("Lab Allocations / OP5","allocation_status","Lab Assigned",green);
    expect("Lab Allocations / OP5","allocation_status","Lab Assignment Cancelled",gray);
    expect("Instructor Assignments","assignment_state","Teaching",green);
    expect("Instructor Assignments","assignment_state","Ended",gray);
    if(!"#B42335".equals(StatusPalette.chartColor("Faulty Computers")))throw new AssertionError("Faulty KPI must be red");
    if(!"#16824B".equals(StatusPalette.chartColor("Working Computers")))throw new AssertionError("Working KPI must be green");
    System.out.println("PASS: "+checked+" semantic statuses + dashboard metrics");
  }
}
