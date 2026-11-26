package com.labsync.service;

import com.labsync.dao.Database;
import java.sql.Connection;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.*;

/** One roster per session; all attendance changes are persisted atomically. */
public final class AttendanceSheetService extends BusinessRules {
  private AttendanceSheetService() {}
  public record Session(long id, String label, boolean started) {
    @Override public String toString() { return label; }
  }
  public record StudentMark(long studentId, String code, String name, String status) {}
  public record Change(long studentId, String status) {}

  public static List<Session> mySessions() throws Exception {
    instructor();
    try (Connection c=Database.open()) {
      List<Session> result=new ArrayList<>();
      for(var r:Database.rows(c,"SELECT p.session_id,b.batch_code,p.start_at,p.end_at,p.status FROM practical_sessions p " +
          "JOIN batches b ON b.batch_id=p.batch_id JOIN instructors i ON i.instructor_id=p.instructor_id " +
          "WHERE i.user_id=? AND p.status<>'CANCELLED' ORDER BY p.start_at DESC LIMIT 150",AuthService.uid())) {
        LocalDateTime begin=((Timestamp)r.get("start_at")).toLocalDateTime();
        result.add(new Session(Database.id(r,"session_id"),Database.str(r,"batch_code")+" · "+
          begin.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))+" · "+
          ("COMPLETED".equals(Database.str(r,"status"))?"Completed":"Scheduled"),
          !begin.isAfter(LocalDateTime.now())));
      }
      return result;
    }
  }
  public static List<StudentMark> roster(long sessionId) throws Exception {
    instructor();
    try (Connection c=Database.open()) {
      owned(c,sessionId,false);
      List<StudentMark> results=new ArrayList<>();
      for(var r:Database.rows(c,"SELECT s.student_id,s.student_code,s.full_name,a.attendance_status " +
            "FROM practical_sessions p JOIN enrollments e ON e.batch_id=p.batch_id AND e.status='ACTIVE' " +
            "JOIN students s ON s.student_id=e.student_id " +
            "LEFT JOIN attendance a ON a.session_id=p.session_id AND a.student_id=s.student_id " +
            "WHERE p.session_id=? ORDER BY s.full_name,s.student_code",sessionId))
        results.add(new StudentMark(Database.id(r,"student_id"),Database.str(r,"student_code"),
          Database.str(r,"full_name"),Database.str(r,"attendance_status")));
      return results;
    }
  }
  private static Map<String,Object> owned(Connection c,long sid,boolean lock) throws Exception {
    Map<String,Object> session=Database.one(c,"SELECT p.* FROM practical_sessions p " +
      "JOIN instructors i ON i.instructor_id=p.instructor_id WHERE p.session_id=? AND i.user_id=? " +
      (lock?"FOR UPDATE":""),sid,AuthService.uid());
    Database.check(session!=null,"You are not assigned to this session.");
    Database.check(!"CANCELLED".equals(Database.str(session,"status")),"The session has been cancelled.");
    return session;
  }
  public static int save(long sessionId,List<Change> changes,String reason) throws Exception {
    instructor();
    Database.check(changes!=null,"The attendance list has not been loaded.");
    return Database.tx(c->{
      Map<String,Object> session=owned(c,sessionId,true);
      DomainChecks.requireAttendanceWindow(((Timestamp)session.get("start_at")).toLocalDateTime(),
          LocalDateTime.now(),"PRESENT");
      List<Map<String,Object>> all=Database.rows(c,"SELECT student_id FROM enrollments " +
        "WHERE batch_id=? AND status='ACTIVE' FOR UPDATE",session.get("batch_id"));
      Set<Long> active=new HashSet<>();
      for(var r:all)active.add(Database.id(r,"student_id"));
      Map<Long,String> newMarks=new LinkedHashMap<>();
      for(Change mark:changes){
        Database.check(active.contains(mark.studentId()),"The class roster has changed; refresh it before taking attendance.");
        Database.check(newMarks.putIfAbsent(mark.studentId(),mark.status())==null,"Duplicate student in the attendance list.");
        DomainChecks.requireAttendanceWindow(((Timestamp)session.get("start_at")).toLocalDateTime(),LocalDateTime.now(),mark.status());
      }
      Database.check(!active.isEmpty(),"This class has no students to take attendance for.");
      Database.check(newMarks.keySet().equals(active),"Mark all students before saving attendance.");
      List<Map<String,Object>> current=Database.rows(c,"SELECT student_id,attendance_status FROM attendance WHERE session_id=? FOR UPDATE",sessionId);
      Map<Long,String> previous=new HashMap<>();
      for(var r:current)previous.put(Database.id(r,"student_id"),Database.str(r,"attendance_status"));
      int affected=0;
      for(var mark:newMarks.entrySet()){
        String old=previous.get(mark.getKey()), next=mark.getValue();
        if(Objects.equals(old,next))continue;
        if(old!=null)DomainChecks.requireNonblank(reason,"Reason for correcting attendance");
        if(old==null)Database.run(c,"INSERT INTO attendance(session_id,student_id,attendance_status,recorded_by) VALUES(?,?,?,?)",
          sessionId,mark.getKey(),next,AuthService.uid());
        else Database.run(c,"UPDATE attendance SET attendance_status=?,recorded_by=? WHERE session_id=? AND student_id=?",
          next,AuthService.uid(),sessionId,mark.getKey());
        Database.run(c,"INSERT INTO attendance_change_history(session_id,student_id,old_status,new_status,action_type,change_reason,changed_by) VALUES(?,?,?,?,?,?,?)",
          sessionId,mark.getKey(),old,next,old==null?"CREATED":"UPDATED",reason,AuthService.uid());
        affected++;
      }
      return affected;
    });
  }
}
