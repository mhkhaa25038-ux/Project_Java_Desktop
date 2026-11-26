package com.labsync.service;

import com.labsync.dao.Database;
import java.sql.Connection;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Read-only, role-scoped data for the summary dashboard and the weekly timetable.
 *  Reads the existing 9-operation schema; no database migration is needed.
 */
public final class OverviewService {
  public record Metric(String label, long value, String meaning) {}
  public record Lesson(long id, String batch, String instructor, String lab,
                       LocalDateTime start, LocalDateTime end, String status) {}
  public record Snapshot(List<Metric> metrics, List<Lesson> upcoming,
                         long workingComputers, long totalComputers) {}
  private OverviewService() {}

  public static Snapshot dashboard() throws Exception {
    Database.requireRole("ADMINISTRATOR", "TRAINING_STAFF", "INSTRUCTOR", "TECHNICAL_STAFF");
    String role=AuthService.role();
    List<Metric> metrics=new ArrayList<>();
    long working=0, total=0;
    try (Connection c=Database.open()) {
      if (role.equals("INSTRUCTOR")) {
        long uid=AuthService.uid();
        metrics.add(new Metric("Assigned Classes", Database.num(c,
            "SELECT COUNT(DISTINCT ia.batch_id) FROM instructor_assignments ia " +
            "JOIN instructors i ON i.instructor_id=ia.instructor_id " +
            "WHERE i.user_id=? AND ia.ended_at IS NULL",uid), "Currently Teaching"));
        metrics.add(new Metric("Upcoming Teaching Sessions", Database.num(c,
            "SELECT COUNT(*) FROM practical_sessions s JOIN instructors i ON i.instructor_id=s.instructor_id " +
            "WHERE i.user_id=? AND s.status='SCHEDULED' AND s.end_at>=NOW()",uid), "Not Completed"));
        metrics.add(new Metric("Completed Sessions", Database.num(c,
            "SELECT COUNT(*) FROM practical_sessions s JOIN instructors i ON i.instructor_id=s.instructor_id " +
            "WHERE i.user_id=? AND s.status='COMPLETED'",uid), "Across the System"));
      } else if (role.equals("TECHNICAL_STAFF")) {
        metrics.add(new Metric("Active Labs", Database.num(c,
            "SELECT COUNT(*) FROM laboratories WHERE status='ACTIVE'"), "Available for Assignment"));
        metrics.add(new Metric("Working Computers", Database.num(c,
            "SELECT COUNT(*) FROM computers WHERE status='WORKING'"), "Working Status"));
        metrics.add(new Metric("Faulty Computers", Database.num(c,
            "SELECT COUNT(*) FROM computers WHERE status='FAULTY'"), "Requires Attention"));
        metrics.add(new Metric("Unclosed Incidents", Database.num(c,
            "SELECT COUNT(*) FROM incident_tickets WHERE status <> 'CLOSED'"), "Needs Follow-up"));
        total=Database.num(c,"SELECT COUNT(*) FROM computers");
        working=Database.num(c,"SELECT COUNT(*) FROM computers WHERE status='WORKING'");
      } else {
        metrics.add(new Metric("Students", Database.num(c,"SELECT COUNT(*) FROM students"), "Profiles Created"));
        metrics.add(new Metric("Active Classes", Database.num(c,
            "SELECT COUNT(*) FROM batches WHERE status IN ('OPEN','IN_PROGRESS')"), "Open / In Progress"));
        metrics.add(new Metric("Active Enrollments", Database.num(c,
            "SELECT COUNT(DISTINCT student_id) FROM enrollments WHERE status='ACTIVE'"), "Has an active class enrollment"));
        metrics.add(new Metric("Active Labs", Database.num(c,
            "SELECT COUNT(*) FROM laboratories WHERE status='ACTIVE'"), "Active"));
        metrics.add(new Metric("Upcoming Sessions", Database.num(c,
            "SELECT COUNT(*) FROM practical_sessions WHERE status='SCHEDULED' AND end_at>=NOW()"), "Not Completed"));
        metrics.add(new Metric("Faulty Computers", Database.num(c,
            "SELECT COUNT(*) FROM computers WHERE status='FAULTY'"), "Requires Attention"));
        total=Database.num(c,"SELECT COUNT(*) FROM computers");
        working=Database.num(c,"SELECT COUNT(*) FROM computers WHERE status='WORKING'");
      }
      LocalDateTime now=LocalDateTime.now();
      // Only currently authorized sessions appear in the next-sessions panel.
      List<Lesson> next=readLessons(c, now, now.plusDays(31),role,AuthService.uid(),true);
      if(next.size()>6)next=List.copyOf(next.subList(0,6));
      return new Snapshot(List.copyOf(metrics),List.copyOf(next),working,total);
    }
  }

  public static List<Lesson> week(LocalDate monday) throws Exception {
    Database.requireRole("ADMINISTRATOR", "TRAINING_STAFF", "INSTRUCTOR", "TECHNICAL_STAFF");
    Database.check(monday!=null && monday.getDayOfWeek().getValue()==1,"The week start date must be Monday.");
    try(Connection c=Database.open()) {
      return List.copyOf(readLessons(c,monday.atStartOfDay(),monday.plusDays(7).atStartOfDay(),
                                    AuthService.role(),AuthService.uid(),false));
    }
  }

  private static List<Lesson> readLessons(Connection c,LocalDateTime from, LocalDateTime until,
                                          String role,long userId,boolean onlyUpcoming) throws Exception {
    String sql="SELECT s.session_id,b.batch_code,i.full_name AS instructor_name," +
      "COALESCE(l.lab_code,'Unassigned') AS lab_code,s.start_at,s.end_at,s.status " +
      "FROM practical_sessions s JOIN batches b ON b.batch_id=s.batch_id " +
      "JOIN instructors i ON i.instructor_id=s.instructor_id " +
      "LEFT JOIN lab_allocations a ON a.allocation_id=(" +
      " SELECT MAX(x.allocation_id) FROM lab_allocations x WHERE x.session_id=s.session_id AND x.released_at IS NULL) " +
      "LEFT JOIN laboratories l ON l.lab_id=a.lab_id " +
      "WHERE s.start_at < ? AND s.end_at > ?";
    List<Object> args=new ArrayList<>();
    args.add(Timestamp.valueOf(until)); args.add(Timestamp.valueOf(from));
    if(role.equals("INSTRUCTOR")) {
      sql+=" AND i.user_id=?";args.add(userId);
    }
    if(onlyUpcoming)sql+=" AND s.status='SCHEDULED' AND s.end_at>=NOW()";
    sql+=" ORDER BY s.start_at ASC,s.session_id ASC";
    if(onlyUpcoming)sql+=" LIMIT 6";
    List<Lesson> out=new ArrayList<>();
    for(Map<String,Object> row:Database.rows(c,sql,args.toArray())) {
      out.add(new Lesson(Database.id(row,"session_id"),Database.str(row,"batch_code"),
        Database.str(row,"instructor_name"), Database.str(row,"lab_code"),
        toDateTime(row.get("start_at")),toDateTime(row.get("end_at")),Database.str(row,"status")));
    }
    return out;
  }
  private static LocalDateTime toDateTime(Object value) {
    if(value instanceof Timestamp time)return time.toLocalDateTime();
    if(value instanceof LocalDateTime dateTime)return dateTime;
    return LocalDateTime.parse(String.valueOf(value).replace(' ','T'));
  }
}
