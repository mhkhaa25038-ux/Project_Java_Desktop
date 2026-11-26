package com.labsync.service;

import com.labsync.dao.Database;
import com.labsync.service.AuthService;
import java.sql.*;
import java.time.*;
import java.util.*;

/** Domain service. Transactions and validations are kept out of JavaFX views. */
public final class SchedulingService extends BusinessRules {
  public static void checkSchedule(Connection c,long batch,long instructor,Timestamp st,Timestamp en,long exclude)throws Exception{
    validPeriod(st,en);
    Database.check(st.after(new Timestamp(System.currentTimeMillis())),"Cannot schedule a session in the past.");
    Map<String,Object> b=Database.one(c,"SELECT * FROM batches WHERE batch_id=? FOR UPDATE",batch);
    Database.check(b!=null&&Set.of("OPEN","IN_PROGRESS").contains(Database.str(b,"status")),"Batch must be Open or In Progress.");
    LocalDate day=st.toLocalDateTime().toLocalDate();
    Database.check(!day.isBefore(((java.sql.Date)b.get("start_date")).toLocalDate())&&!day.isAfter(((java.sql.Date)b.get("end_date")).toLocalDate()),"Session outside batch dates.");
    DomainChecks.requireSessionWindow(st.toLocalDateTime(),en.toLocalDateTime(),
        ((java.sql.Date)b.get("start_date")).toLocalDate(),((java.sql.Date)b.get("end_date")).toLocalDate());
    int weekday=st.toLocalDateTime().getDayOfWeek().getValue();
    Database.check(Database.num(c,"SELECT COUNT(*) FROM batch_weekly_schedules WHERE batch_id=? AND weekday=? AND start_time<=? AND end_time>=?",batch,weekday,java.sql.Time.valueOf(st.toLocalDateTime().toLocalTime()),java.sql.Time.valueOf(en.toLocalDateTime().toLocalTime()))>0,"Session outside weekly class shift.");
    Database.check(Database.num(c,"SELECT COUNT(*) FROM instructor_assignments WHERE batch_id=? AND instructor_id=? AND ended_at IS NULL",batch,instructor)>0,"Instructor not currently assigned to batch.");
    Database.check(Database.num(c,"SELECT COUNT(*) FROM instructors WHERE instructor_id=? AND status='ACTIVE'",instructor)>0,"Assigned instructor is inactive.");
    // Serialize scheduling with enrollment/weekly-shift operations on shared students.
    for(var student:Database.rows(c,"SELECT student_id FROM enrollments WHERE batch_id=? AND status='ACTIVE' ORDER BY student_id",batch))
      Database.one(c,"SELECT student_id FROM students WHERE student_id=? FOR UPDATE",student.get("student_id"));
    long studentConflict=Database.num(c,"SELECT COUNT(*) FROM enrollments e JOIN enrollments other ON other.student_id=e.student_id AND other.status='ACTIVE' AND other.batch_id<>e.batch_id JOIN practical_sessions p ON p.batch_id=other.batch_id WHERE e.batch_id=? AND e.status='ACTIVE' AND p.session_id<>? AND p.status<>'CANCELLED' AND p.start_at<? AND p.end_at>?",batch,exclude,en,st);
    Database.check(studentConflict==0,"A student has an overlapping practical session in another class.");
    long conflict=Database.num(c,"SELECT COUNT(*) FROM practical_sessions WHERE session_id<>? AND status<>'CANCELLED' AND (batch_id=? OR instructor_id=?) AND start_at<? AND end_at>?",exclude,batch,instructor,en,st);
    Database.check(conflict==0,"Batch or instructor has an overlapping session.");
  }
  public record SessionSlot(LocalDateTime start,LocalDateTime end){}
  public static void session(long batch,String start,String end)throws Exception{
    createSessions(batch,List.of(new SessionSlot(ts(start).toLocalDateTime(),ts(end).toLocalDateTime())));
  }
  /** Save the selected weekly occurrences atomically, or roll back all on any conflict. */
  public static void createSessions(long batch,List<SessionSlot> slots)throws Exception{
    training();Database.check(slots!=null&&!slots.isEmpty()&&slots.size()<=100,"Select 1–100 session slots.");
    Database.tx(c->{Database.one(c,"SELECT batch_id FROM batches WHERE batch_id=? FOR UPDATE",batch);
      Map<String,Object> a=Database.one(c,"SELECT instructor_id FROM instructor_assignments WHERE batch_id=? AND ended_at IS NULL",batch);Database.check(a!=null,"Batch needs an instructor.");
      long instructor=Database.id(a,"instructor_id");Database.one(c,"SELECT instructor_id FROM instructors WHERE instructor_id=? FOR UPDATE",instructor);
      for(SessionSlot slot:slots){Database.check(slot!=null&&slot.start()!=null&&slot.end()!=null,"Invalid session slot.");Timestamp st=Timestamp.valueOf(slot.start()),en=Timestamp.valueOf(slot.end());
        checkSchedule(c,batch,instructor,st,en,0);
        Database.insert(c,"INSERT INTO practical_sessions(batch_id,instructor_id,start_at,end_at,scheduled_by) VALUES(?,?,?,?,?)",batch,instructor,st,en,AuthService.uid());}
      return null;});
  }
  /** The caller holds the session row lock before checking dependent operational data. */
  static void requireNoSessionData(Connection c,long sid)throws Exception{
    Database.check(Database.num(c,"SELECT COUNT(*) FROM attendance WHERE session_id=?",sid)==0,"Session locked: attendance data exists.");
    Database.check(Database.num(c,"SELECT COUNT(*) FROM lab_allocations WHERE session_id=?",sid)==0,"Session locked: room allocation history exists.");
  }
  private static void requireEditable(Connection c,Map<String,Object> s)throws Exception{
    Database.check(s!=null,"Session not found.");
    long sid=Database.id(s,"session_id");
    String blocked=DomainChecks.sessionEditBlock(Database.str(s,"status"),((Timestamp)s.get("start_at")).toLocalDateTime(),LocalDateTime.now(),Database.num(c,"SELECT COUNT(*) FROM attendance WHERE session_id=?",sid),Database.num(c,"SELECT COUNT(*) FROM lab_allocations WHERE session_id=?",sid));
    Database.check(blocked.isEmpty(),blocked);
  }
  public static void checkSessionEditable(long sid)throws Exception{
    training();Database.tx(c->{requireEditable(c,Database.one(c,"SELECT * FROM practical_sessions WHERE session_id=? FOR UPDATE",sid));return null;});
  }
  public static void editSession(long sid,String start,String end,boolean cancel,String reason)throws Exception{
    training();Database.check(reason!=null&&!reason.isBlank()&&reason.strip().length()<=500,"Change reason required (1–500 characters).");
    Database.tx(c->{Map<String,Object> ref=Database.one(c,"SELECT batch_id FROM practical_sessions WHERE session_id=?",sid);
      Database.check(ref!=null,"Session not found.");
      Database.one(c,"SELECT batch_id FROM batches WHERE batch_id=? FOR UPDATE",ref.get("batch_id"));
      Map<String,Object> s=Database.one(c,"SELECT * FROM practical_sessions WHERE session_id=? FOR UPDATE",sid);
      requireEditable(c,s);
      Timestamp st=cancel?(Timestamp)s.get("start_at"):ts(start),en=cancel?(Timestamp)s.get("end_at"):ts(end);
      if(!cancel){long ins=Database.id(s,"instructor_id");Database.one(c,"SELECT instructor_id FROM instructors WHERE instructor_id=? FOR UPDATE",ins);
        checkSchedule(c,Database.id(s,"batch_id"),ins,st,en,sid);
        Database.run(c,"UPDATE practical_sessions SET start_at=?,end_at=? WHERE session_id=?",st,en,sid);
      }else{
        Database.run(c,"UPDATE practical_sessions SET status='CANCELLED' WHERE session_id=?",sid);
      }
      Database.run(c,"INSERT INTO schedule_change_history(session_id,old_start_at,old_end_at,new_start_at,new_end_at,old_instructor_id,new_instructor_id,old_status,new_status,reason,changed_by) VALUES(?,?,?,?,?,?,?,?,?,?,?)",sid,s.get("start_at"),s.get("end_at"),st,en,s.get("instructor_id"),s.get("instructor_id"),s.get("status"),cancel?"CANCELLED":s.get("status"),reason,AuthService.uid());return null;});
  }
  /** Close a finished practical session only after attendance is recorded for the active roster. */
  public static void completeSession(long sid)throws Exception {
    training();Database.tx(c->{
      Map<String,Object> ref=Database.one(c,"SELECT batch_id FROM practical_sessions WHERE session_id=?",sid);
      Database.check(ref!=null,"Session not found.");
      Database.one(c,"SELECT batch_id FROM batches WHERE batch_id=? FOR UPDATE",ref.get("batch_id"));
      Map<String,Object> session=Database.one(c,"SELECT * FROM practical_sessions WHERE session_id=? FOR UPDATE",sid);
      Database.check(session!=null&&"SCHEDULED".equals(Database.str(session,"status")),"Only scheduled sessions can be completed.");
      Database.check(!((Timestamp)session.get("end_at")).after(new Timestamp(System.currentTimeMillis())),"Session has not finished yet.");
      long missing=Database.num(c,"SELECT COUNT(*) FROM enrollments e WHERE e.batch_id=? AND e.status='ACTIVE' AND NOT EXISTS (SELECT 1 FROM attendance a WHERE a.session_id=? AND a.student_id=e.student_id)",session.get("batch_id"),sid);
      Database.check(Database.num(c,"SELECT COUNT(*) FROM enrollments WHERE batch_id=? AND status='ACTIVE'",session.get("batch_id"))>0,"Cannot complete a session without enrolled students.");
      Database.check(Database.num(c,"SELECT COUNT(*) FROM lab_allocations WHERE session_id=? AND released_at IS NULL",sid)==1,"A current room allocation is required before completion.");
      Database.check(missing==0,"Attendance for "+missing+" active students is missing.");
      Database.run(c,"UPDATE practical_sessions SET status='COMPLETED' WHERE session_id=?",sid);
      Database.run(c,"INSERT INTO schedule_change_history(session_id,old_start_at,old_end_at,new_start_at,new_end_at,old_instructor_id,new_instructor_id,old_status,new_status,reason,changed_by) VALUES(?,?,?,?,?,?,?,?,?,?,?)",sid,session.get("start_at"),session.get("end_at"),session.get("start_at"),session.get("end_at"),session.get("instructor_id"),session.get("instructor_id"),"SCHEDULED","COMPLETED","Practical session finished; attendance checked",AuthService.uid());
      return null;
    });
  }

  // OP5 - Room allocation
}
