package com.labsync.service;

import com.labsync.dao.Database;
import java.sql.Connection;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Read-only attendance reporting. This class exposes NO insert/update/delete operation. */
public final class AttendanceReviewService {
  private AttendanceReviewService() {}

  public record Session(long id, String batch, String instructor,
                        LocalDateTime start, String state) {
    @Override public String toString() {
      return batch + " · " + start.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
          + " · " + instructor;
    }
  }
  public record Mark(long studentId, String studentCode, String name, String state) {}

  public static boolean canReview(String role) {
    return "ADMINISTRATOR".equals(role) || "TRAINING_STAFF".equals(role)
        || "INSTRUCTOR".equals(role);
  }
  public static boolean canEdit(String role) {
    return "INSTRUCTOR".equals(role);
  }

  private static void authorizeView() {
    Database.requireRole("ADMINISTRATOR", "TRAINING_STAFF", "INSTRUCTOR");
  }
  /** Admin and training staff see all sessions; instructors see their OWN sessions only. */
  public static List<Session> sessions() throws Exception {
    authorizeView();
    boolean ownOnly = "INSTRUCTOR".equals(AuthService.role());
    String sql = "SELECT p.session_id,b.batch_code,i.full_name AS instructor_name," +
        "p.start_at,p.status FROM practical_sessions p " +
        "JOIN batches b ON b.batch_id=p.batch_id " +
        "JOIN instructors i ON i.instructor_id=p.instructor_id " +
        (ownOnly ? "WHERE i.user_id=? " : "") +
        "ORDER BY p.start_at DESC,p.session_id DESC LIMIT 300";
    try (Connection c=Database.open()) {
      List<Session> result=new ArrayList<>();
      List<Map<String,Object>> rows = ownOnly ? Database.rows(c,sql,AuthService.uid()) : Database.rows(c,sql);
      for(Map<String,Object> row:rows)
        result.add(new Session(Database.id(row,"session_id"),Database.str(row,"batch_code"),
            Database.str(row,"instructor_name"),
            ((Timestamp)row.get("start_at")).toLocalDateTime(), Database.str(row,"status")));
      return result;
    }
  }

  /** Returns the session's roster and all saved marks; reading NEVER writes to the DB. */
  public static List<Mark> roster(long sessionId) throws Exception {
    authorizeView();
    try(Connection c=Database.open()) {
      Map<String,Object> session=Database.one(c,
        "SELECT p.batch_id,i.user_id AS teacher_user_id FROM practical_sessions p " +
        "JOIN instructors i ON i.instructor_id=p.instructor_id WHERE p.session_id=?",sessionId);
      Database.check(session!=null,"Session not found.");
      if("INSTRUCTOR".equals(AuthService.role()))
        Database.check(session.get("teacher_user_id") instanceof Number n &&
            n.longValue()==AuthService.uid(),"You may only view attendance for your assigned sessions.");
      List<Mark> result=new ArrayList<>();
      // An inactive enrollee is retained for historical display if already marked.
      for(Map<String,Object> row:Database.rows(c,
          "SELECT s.student_id,s.student_code,s.full_name,a.attendance_status " +
          "FROM enrollments e JOIN students s ON s.student_id=e.student_id " +
          "LEFT JOIN attendance a ON a.student_id=e.student_id AND a.session_id=? " +
          "WHERE e.batch_id=? AND (e.status='ACTIVE' OR a.student_id IS NOT NULL) " +
          "ORDER BY s.full_name,s.student_code",sessionId,session.get("batch_id"))) {
        result.add(new Mark(Database.id(row,"student_id"),Database.str(row,"student_code"),
            Database.str(row,"full_name"), Database.str(row,"attendance_status")));
      }
      return result;
    }
  }
}
