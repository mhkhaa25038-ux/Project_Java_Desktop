package com.labsync;

import com.labsync.report.ReportInsights;
import com.labsync.dao.TableQueries;
import java.util.*;

/** Offline six-report regression: no database, JavaFX or Apache POI required. */
public final class ReportInsightsSmoke {
  private static void check(boolean condition,String name){if(!condition)throw new AssertionError(name);}
  private static Map<String,Object> row(Object... entries){
    Map<String,Object> out=new LinkedHashMap<>();
    for(int i=0;i<entries.length;i+=2)out.put((String)entries[i],entries[i+1]);
    return out;
  }
  private static String metric(String report,List<Map<String,Object>> rows,String label){
    return ReportInsights.metrics(report,rows).stream().filter(m->m.label().equals(label))
      .findFirst().orElseThrow().value();
  }
  public static void main(String[] args){
    String[][] queries=TableQueries.reports();
    check(queries.length==6,"6 administrator reports");
    Set<String> titles=new HashSet<>();
    for(String[] definition:queries){
      check(titles.add(definition[0]),"unique report: "+definition[0]);
      check(definition[1].startsWith("SELECT "),"read-only report: "+definition[0]);
      check(!ReportInsights.description(definition[0]).isBlank(),"scope explanation");
      check(!ReportInsights.statusField(definition[0]).isBlank(),"status field");
    }
    check(ReportInsights.dateField("Report: Enrollment").equals("start_date"),"enrollment not time-filtered");
    check(ReportInsights.dateField("Report: Lab Equipment").isBlank(),"equipment not time-filtered");
    check(ReportInsights.dateField("Report: Room Usage History").equals("start_at"),"room by session day");
    check(ReportInsights.dateField("Report: Attendance").equals("recorded_at"),"attendance by recording day");
    check(metric("Report: Enrollment",List.of(
      row("active_students",8L,"remaining_seats",12,"cancelled_enrollments",2),
      row("active_students",5,"remaining_seats",10,"cancelled_enrollments",1)),
      "Current Enrollments").equals("13"),"enrollment sums");
    check(metric("Report: Lab Equipment",List.of(
      row("lab_id",1,"total_computers",20,"working_computers",17,"faulty_computers",2,"maintenance_computers",1),
      row("lab_id",null,"total_computers",3,"working_computers",3,"faulty_computers",0,"maintenance_computers",0)),
      "Total Computers").equals("23"),"unallocated equipment included");
    check(metric("Report: Room Usage History",List.of(
      row("lab_code","P01","allocation_status","ACTIVE"),
      row("lab_code","P01","allocation_status","RELEASED"),
      row("lab_code","P02","allocation_status","ACTIVE")),"Labs Previously Assigned").equals("2"),"distinct rooms");
    check(metric("Report: Session Usage",List.of(
      row("session_status","SCHEDULED"),row("session_status","COMPLETED"),
      row("session_status","CANCELLED")),"Completed").equals("1"),"completed sessions");
    check(metric("Report: Incidents",List.of(
      row("status","OPEN","severity","HIGH"),row("status","RESOLVED","severity","LOW"),
      row("status","CLOSED","severity","CRITICAL")),"Unresolved").equals("1"),"incident outstanding");
    check(metric("Report: Attendance",List.of(
      row("attendance_status","PRESENT"),row("attendance_status","LATE"),
      row("attendance_status","EXCUSED")),"Recorded Attendance").equals("3"),"attendance rows not expected roster");
    System.out.println("PASS - 6 report definitions, date scopes, status fields, and six report-specific KPI sets.");
  }
}
