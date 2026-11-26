package com.labsync.report;

import java.math.BigDecimal;
import java.util.*;

/** Descriptions and KPIs are computed ONLY from the rows currently visible in a report.
 *  They deliberately avoid representing scheduled room allocations as actual attendance. */
public final class ReportInsights {
  private ReportInsights() {}
  public record Metric(String label, String value) {}

  public static String description(String report){
    return switch(report){
      case "Report: Enrollment" -> "Current enrollment, available seats and cancelled enrollments by class. Figures reflect the current enrollment status.";
      case "Report: Lab Equipment" -> "Computer inventory and status by lab, including unassigned computers (if any).";
      case "Report: Room Usage History" -> "Tracks planned lab assignments and cancellations. These are reservations, not actual lab usage hours.";
      case "Report: Session Usage" -> "Scheduled practical sessions, instructors, assigned labs, and completed/cancelled status.";
      case "Report: Incidents" -> "Computer incidents, priority, assigned technicians, and resolution progress.";
      case "Report: Attendance" -> "Attendance results recorded by instructors by student and session. Administrators can only view and export; not yet recorded does not mean absent.";
      default -> "LabSync Management Report.";
    };
  }
  public static boolean showDateControls(String report){
    return switch(report){
      case "Report: Enrollment", "Report: Lab Equipment", "Report: Room Usage History",
           "Report: Session Usage", "Report: Incidents", "Report: Attendance" -> true;
      default -> false;
    };
  }
  public static String dateField(String report){
    return switch(report){
      case "Report: Enrollment" -> "start_date";
      case "Report: Room Usage History","Report: Session Usage" -> "start_at";
      case "Report: Incidents" -> "reported_at";
      case "Report: Attendance" -> "recorded_at";
      default -> "";
    };
  }
  public static String dateMeaning(String report){
    return switch(report){
      case "Report: Enrollment" -> "class start date";
      case "Report: Room Usage History","Report: Session Usage" -> "session start date";
      case "Report: Incidents" -> "incident report date";
      case "Report: Attendance" -> "attendance recording date";
      default -> "not applicable";
    };
  }
  public static String statusField(String report){
    return switch(report){
      case "Report: Room Usage History" -> "allocation_status";
      case "Report: Session Usage" -> "session_status";
      case "Report: Attendance" -> "attendance_status";
      case "Report: Enrollment", "Report: Lab Equipment", "Report: Incidents" -> "status";
      default -> "";
    };
  }
  public static String searchHint(String report){
    return switch(report){
      case "Report: Enrollment" -> "Class code, technology, status...";
      case "Report: Lab Equipment" -> "Lab code, lab name, computer status...";
      case "Report: Room Usage History" -> "Class code, lab code, session...";
      case "Report: Session Usage" -> "Class code, instructor, lab...";
      case "Report: Incidents" -> "Ticket code, computer code, incident details...";
      case "Report: Attendance" -> "Student code, student name, class...";
      default -> "Search report...";
    };
  }
  public static List<Metric> metrics(String report,List<Map<String,Object>> rows){
    long size=rows.size();
    return switch(report){
      case "Report: Enrollment" -> List.of(m("Classes",size),m("Current Enrollments",sum(rows,"active_students")),
          m("Available Seats",sum(rows,"remaining_seats")),m("Cancelled Enrollments",sum(rows,"cancelled_enrollments")));
      case "Report: Lab Equipment" -> List.of(m("Labs",rows.stream().filter(r->r.get("lab_id")!=null).count()),
          m("Total Computers",sum(rows,"total_computers")),m("Working Computers",sum(rows,"working_computers")),
          m("Faulty / Maintenance",sum(rows,"faulty_computers")+sum(rows,"maintenance_computers")));
      case "Report: Room Usage History" -> List.of(m("Room Assignments",size),
          m("Active Assignments",count(rows,"allocation_status","ACTIVE")),
          m("Cancelled Assignments",count(rows,"allocation_status","RELEASED")),
          m("Labs Previously Assigned",rows.stream().map(r->value(r,"lab_code")).filter(v->!v.isBlank()).distinct().count()));
      case "Report: Session Usage" -> List.of(m("Total Sessions",size),m("Scheduled",count(rows,"session_status","SCHEDULED")),
          m("Completed",count(rows,"session_status","COMPLETED")),m("Cancelled",count(rows,"session_status","CANCELLED")));
      case "Report: Incidents" -> List.of(m("Total Incidents",size),
          m("Unresolved",size-count(rows,"status","RESOLVED")-count(rows,"status","CLOSED")),
          m("High / Critical",count(rows,"severity","HIGH")+count(rows,"severity","CRITICAL")),
          m("Resolved / Closed",count(rows,"status","RESOLVED")+count(rows,"status","CLOSED")));
      case "Report: Attendance" -> List.of(m("Recorded Attendance",size),m("Present",count(rows,"attendance_status","PRESENT")),
          m("Late",count(rows,"attendance_status","LATE")),m("Absent",count(rows,"attendance_status","ABSENT")),
          m("Excused",count(rows,"attendance_status","EXCUSED")));
      default -> List.of(m("Records",size));
    };
  }
  private static Metric m(String label,long number){return new Metric(label,String.format(Locale.US,"%,d",number));}
  private static long count(List<Map<String,Object>> rows,String key,String value){
    return rows.stream().filter(row->value.equalsIgnoreCase(value(row,key))).count();
  }
  private static String value(Map<String,Object> row,String key){
    Object value=row.get(key);return value==null?"":value.toString();
  }
  private static long sum(List<Map<String,Object>> rows,String key){
    long result=0;
    for(Map<String,Object> row:rows){
      Object value=row.get(key);
      if(value instanceof Number number)result+=number.longValue();
      else if(value!=null&&!value.toString().isBlank())result+=new BigDecimal(value.toString()).longValue();
    }
    return result;
  }
}
