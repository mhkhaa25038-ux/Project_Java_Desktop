package com.labsync.view;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Presentation only: SQL keys, data, and Excel export are never altered. */
public final class FxTablePresentation {
  private FxTablePresentation() {}
  private static final Map<String,List<String>> VISIBLE = Map.ofEntries(
      Map.entry("Students / OP1",List.of("student_code","full_name","email","phone","date_of_birth")),
      Map.entry("Enrollments / OP1",List.of("student_code","full_name","batch_code","status","enrolled_at")),
      Map.entry("Technologies",List.of("technology_code","technology_name","is_active","edit_state")),
      Map.entry("Batches / OP2",List.of("batch_code","technology_name","track_type","start_date","max_students","status","edit_state")),
      Map.entry("Batch Weekly Shifts",List.of("batch_code","weekday","start_time","end_time","class_start_date","class_end_date","edit_state")),
      Map.entry("Instructors / OP3",List.of("instructor_code","full_name","email","phone","status")),
      Map.entry("Instructor Skills",List.of("full_name","technology_name")),
      Map.entry("Instructor Assignments",List.of("batch_code","full_name","assigned_at","expected_end_date","assignment_state")),
      Map.entry("Practical Sessions / OP4",List.of("batch_code","full_name","start_at","end_at","status","edit_state","completion_state")),
      Map.entry("Laboratories / OP6",List.of("lab_code","lab_name","location","capacity","status","edit_state")),
      Map.entry("Lab Allocations / OP5",List.of("batch_code","lab_code","start_at","end_at","allocation_status","edit_state")),
      Map.entry("My Practical Sessions",List.of("batch_code","start_at","end_at","status")),
      Map.entry("My Attendance",List.of("student_code","full_name","attendance_status","updated_at")),
      Map.entry("My Class Roster",List.of("student_code","full_name","status")),
      Map.entry("Computers / OP7",List.of("computer_code","lab_code","cpu_model","ram_gb","storage_gb","status","edit_state")),
      Map.entry("Computer Placement / OP8",List.of("computer_code","lab_code","status","edit_state")),
      Map.entry("Report: Enrollment",List.of("batch_code","technology_name","status","max_students","active_students","remaining_seats")),
      Map.entry("Report: Lab Equipment",List.of("lab_code","lab_name","status","total_computers","working_computers","faulty_computers","maintenance_computers")),
      Map.entry("Report: Room Usage History",List.of("batch_code","lab_code","start_at","end_at","allocation_status","session_status")),
      Map.entry("Report: Session Usage",List.of("batch_code","instructor_name","lab_code","start_at","end_at","session_status")),
      Map.entry("Report: Incidents",List.of("incident_code","computer_code","title","severity","status","computer_status","reported_at")),
      Map.entry("Report: Attendance",List.of("batch_code","student_code","student_name","attendance_status","recorded_at")),
      Map.entry("Incidents / OP9",List.of("incident_code","computer_code","title","severity","status","computer_status","reported_at","has_image","edit_state")),
      Map.entry("Report Equipment Incident",List.of("incident_code","computer_code","title","severity","status","computer_status","reported_at","has_image")),
      Map.entry("User Accounts / OP10",List.of("username","full_name","role_code","is_active"))
  );
  private static final Map<String,String> HEADERS = Map.ofEntries(
      Map.entry("has_image","Image"), Map.entry("student_id","Student ID"), Map.entry("student_code","Student Code"),
      Map.entry("full_name","Full Name"), Map.entry("national_id","National ID"),
      Map.entry("email","Email"), Map.entry("phone","Phone"),
      Map.entry("date_of_birth","Date of Birth"), Map.entry("enrollment_id","Enrollment ID"),
      Map.entry("enrolled_at","Enrollment Date"), Map.entry("cancelled_at","Cancellation Date"),
      Map.entry("cancelled_enrollments","Cancelled Enrollments"),
      Map.entry("student_name","Student Name"), Map.entry("instructor_name","Instructor Name"),
      Map.entry("technician_name","Assigned Technician"),
      Map.entry("session_status","Session Status"),
      Map.entry("recorded_at","Attendance Recorded At"),
      Map.entry("batch_id","Class ID"), Map.entry("batch_code","Class Code"),
      Map.entry("technology_name","Technology"), Map.entry("technology_code","Technology Code"),
      Map.entry("technology_id","Technology ID"), Map.entry("description","Description"),
      Map.entry("is_active","Active"), Map.entry("max_students","Maximum Enrollment"),
      Map.entry("track_type","Class Type"), Map.entry("start_date","Start Date"),
      Map.entry("end_date","End Date"), Map.entry("status","Status"),
      Map.entry("weekly_schedule_id","Weekly Shift ID"), Map.entry("weekday","Repeats Weekly On"),
      Map.entry("class_start_date","Course Starts"), Map.entry("class_end_date","Course Ends"),
      Map.entry("start_time","Start"), Map.entry("end_time","End"),
      Map.entry("instructor_code","Instructor Code"), Map.entry("instructor_id","Instructor ID"),
      Map.entry("user_id","Account ID"), Map.entry("assigned_at","Assigned At"),
      Map.entry("ended_at","Actual Assignment End"), Map.entry("expected_end_date","Expected Teaching End"),
      Map.entry("assignment_state","Assignment Status"), Map.entry("assignment_id","Assignment ID"),
      Map.entry("completion_state","Completion Readiness"), Map.entry("attendance_recorded","Attendance Recorded"), Map.entry("edit_state","Edit Permission"), Map.entry("session_id","Session Code"), Map.entry("start_at","Start Time"),
      Map.entry("end_at","End Time"), Map.entry("lab_id","Lab ID"),
      Map.entry("lab_code","Lab Code"), Map.entry("lab_name","Lab Name"),
      Map.entry("location","Location"), Map.entry("allocation_status","Room Assignment Status"), Map.entry("capacity","Capacity"),
      Map.entry("allocated_at","Assigned At"), Map.entry("released_at","Room Assignment Cancelled At"),
      Map.entry("computer_id","Computer ID"), Map.entry("computer_code","Computer Code"),
      Map.entry("computer_status","Computer Status"),
      Map.entry("cpu_model","CPU"), Map.entry("cpu_cores","CPU Cores"),
      Map.entry("ram_gb","RAM (GB)"), Map.entry("storage_gb","Disk Capacity (GB)"),
      Map.entry("os_name","Operating System"), Map.entry("incident_code","Ticket Code"),
      Map.entry("title","Incident"), Map.entry("severity","Severity"),
      Map.entry("reported_at","Reported At"), Map.entry("username","Account"),
      Map.entry("role_code","Role"), Map.entry("attendance_status","Attendance"),
      Map.entry("updated_at","Updated At"), Map.entry("notes","Notes"),
      Map.entry("resolution_summary","Repair Result"), Map.entry("assigned_technician_id","Technical Staff"),
      Map.entry("active_students","Active Students"), Map.entry("remaining_seats","Available Seats"),
      Map.entry("working_computers","Working Computers"), Map.entry("faulty_computers","Faulty Computers"),
      Map.entry("change_id","Change ID"), Map.entry("change_reason","Reason for Change"),
      Map.entry("changed_by","Changed By"), Map.entry("changed_at","Changed At"),
      Map.entry("reason","Reason"), Map.entry("old_status","Previous Status"), Map.entry("new_status","New Status"),
      Map.entry("old_start_at","Previous Start Time"), Map.entry("new_start_at","New Start Time"),
      Map.entry("old_end_at","Previous End Time"), Map.entry("new_end_at","New End Time"),
      Map.entry("old_instructor_id","Previous Instructor"), Map.entry("new_instructor_id","New Instructor"),
      Map.entry("old_lab_id","Previous Lab"), Map.entry("new_lab_id","New Lab"),
      Map.entry("moved_at","Moved At"), Map.entry("moved_by","Moved By"),
      Map.entry("history_id","History ID"), Map.entry("movement_id","Movement ID"),
      Map.entry("incident_id","Incident ID"), Map.entry("incident_status_history_id","Incident History ID"),
      Map.entry("maintenance_id","Maintenance ID"), Map.entry("technician_id","Technician"),
      Map.entry("action_taken","Repair Work"), Map.entry("result_notes","Maintenance Result"),
      Map.entry("computer_status_after","Post-Repair Computer Status"),
      Map.entry("performed_at","Maintenance Time"),
      Map.entry("old_configuration","Previous Specifications"), Map.entry("new_configuration","New Specifications"),
      Map.entry("attendance_change_id","Attendance Change ID"), Map.entry("action_type","Action"),
      Map.entry("created_by","Created By")
  );
  private static final Map<String,String> ENUMS = Map.ofEntries(
      Map.entry("ACTIVE","Active"), Map.entry("INACTIVE","Inactive"),
      Map.entry("WORKING","Working"), Map.entry("FAULTY","Faulty"),
      Map.entry("UNDER_MAINTENANCE","Under Maintenance"), Map.entry("MAINTENANCE","Maintenance"),
      Map.entry("PLANNED","Planned"), Map.entry("OPEN","Open"),
      Map.entry("IN_PROGRESS","In Progress"), Map.entry("COMPLETED","Completed"),
      Map.entry("CANCELLED","Cancelled"), Map.entry("RELEASED","Room Assignment Cancelled"), Map.entry("ASSIGNED","Assigned"),
      Map.entry("RESOLVED","Resolved"), Map.entry("CLOSED","Closed"),
      Map.entry("PRESENT","Present"), Map.entry("ABSENT","Absent"),
      Map.entry("LATE","Late"), Map.entry("EXCUSED","Excused"),
      Map.entry("FAST_TRACK","Fast"), Map.entry("NORMAL_TRACK","Normal"),
      Map.entry("SLOW_TRACK","Slow"), Map.entry("LOW","Low"),
      Map.entry("MEDIUM","Medium"), Map.entry("UNASSIGNED","Unassigned"), Map.entry("HIGH","High"),
      Map.entry("CRITICAL","Critical"), Map.entry("ADMINISTRATOR","Administrator"),
      Map.entry("TRAINING_STAFF","Training Staff"), Map.entry("INSTRUCTOR","Instructor"),
      Map.entry("TECHNICAL_STAFF","Technician")
  );
  public static List<String> visibleColumns(String screen,List<String> available) {
    List<String> preferred = VISIBLE.getOrDefault(screen,List.of());
    List<String> chosen = new ArrayList<>();
    for(String key: preferred) if(available.contains(key)) chosen.add(key);
    if(chosen.isEmpty()) for(String key:available) {
      // The first column usually contains a useful record identifier, but suppress noisy technical keys beyond it.
      if(chosen.size() == 6) break;
      chosen.add(key);
    }
    return List.copyOf(chosen);
  }
  public static String title(String key){
    return HEADERS.getOrDefault(key, key.replace('_',' '));
  }
  public static String displayForScreen(String screen,String key,Object value){
    if(key.equals("status") && Set.of("Incidents / OP9","Report Equipment Incident","Report: Incidents").contains(screen)){
      if(value==null)return "—";
      return switch(value.toString()){
        case "OPEN" -> "Pending Assignment";
        case "ASSIGNED" -> "Assigned";
        case "IN_PROGRESS" -> "Under Repair";
        case "RESOLVED" -> "Resolved";
        case "CLOSED" -> "Ticket Closed";
        default -> display(key,value);
      };
    }
    return display(key,value);
  }
  public static String display(String key,Object value){
    if(value == null)return "—";
    if((key.equals("is_active") || key.equals("is_enabled")) && (value instanceof Boolean || value instanceof Number || value.toString().matches("[01]"))) {
      boolean active=value instanceof Boolean b?b:!value.toString().equals("0");
      return active?"Active":"Inactive";
    }
    String raw = String.valueOf(value);
    if(raw.isBlank())return "—";
    if(key.equals("change_reason") || key.equals("reason")){
      String translated = Map.of(
        "Computer registered","Register Computer",
        "Instructor reassignment","Replace Assigned Instructor",
        "Practical session finished; attendance checked","Complete Session; Attendance Verified",
        "Progress updated","Update Progress"
      ).get(raw);
      if(translated!=null)return translated;
    }
    if(key.equals("allocation_status"))return raw.equals("ACTIVE")?"Lab Assigned":"Lab Assignment Cancelled";
    if(key.equals("computer_status"))return switch(raw){
      case "WORKING" -> "Working";
      case "FAULTY" -> "Faulty";
      case "UNDER_MAINTENANCE" -> "Under Maintenance";
      default -> raw;
    };
    String e = ENUMS.get(raw.toUpperCase(Locale.ROOT));
    if(e!=null && (key.equals("session_status") || key.equals("status") || key.equals("old_status") || key.equals("new_status") || key.equals("computer_status_after") || key.equals("role_code") || key.equals("track_type") || key.equals("severity") || key.equals("attendance_status") || key.equals("allocation_status") || key.equals("computer_status")))return e;
    if(key.equals("weekday"))try{int day=Integer.parseInt(raw);if(day>=1&&day<=7)return DayOfWeek.of(day).getDisplayName(java.time.format.TextStyle.FULL,Locale.ENGLISH)+" (weekly)";}catch(NumberFormatException ignored){}
    if((key.contains("date")||key.endsWith("_at")) && raw.length()>=10 && raw.charAt(4)=='-' && raw.charAt(7)=='-') {
      try {String date=LocalDate.parse(raw.substring(0,10)).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        if(raw.length()>=16)return date+" "+raw.substring(11,16);return date;
      } catch(Exception ignored){}
    }
    if((key.endsWith("_time")||key.equals("start_time")||key.equals("end_time")) && raw.length()>=5)return raw.substring(0,5);
    return raw;
  }
}
