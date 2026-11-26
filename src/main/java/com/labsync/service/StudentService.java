package com.labsync.service;

import com.labsync.dao.Database;
import com.labsync.service.AuthService;
import java.sql.*;
import java.time.*;
import java.util.*;

/** Domain service. Transactions and validations are kept out of JavaFX views. */
public final class StudentService extends BusinessRules {
  public static void saveStudent(Long id,String code,String name,String national,String email,String phone,String dob)throws Exception{
    training();
    code=StudentValidation.code(code); name=StudentValidation.clean(name); national=StudentValidation.clean(national);
    email=StudentValidation.clean(email); phone=StudentValidation.clean(phone); dob=StudentValidation.clean(dob);
    StudentValidation.validate(code,name,national,email,phone,dob,LocalDate.now());
    final String sc=code,fn=name,ni=national,em=email,ph=phone.startsWith("+84")?"0"+phone.substring(3):phone,birth=dob;
    Database.tx(c->{
      if(id!=null) { lockStudent(c,id); requireUnusedStudent(c,id); }
      String[] columns={"student_code","national_id","email","phone"};
      String[] values={sc,ni,em,ph}; String[] labels={"Student code","National ID","Email","Phone number"};
      for(int i=0;i<columns.length;i++) if(!values[i].isBlank())
        Database.check(Database.num(c,"SELECT COUNT(*) FROM students WHERE "+columns[i]+"=? AND (? IS NULL OR student_id<>?)",values[i],id,id)==0,labels[i]+" is already in use.");
      if(!ph.isBlank()) Database.check(Database.num(c,"SELECT COUNT(*) FROM students WHERE phone=? AND (? IS NULL OR student_id<>?)","+84"+ph.substring(1),id,id)==0,"Phone number is already in use.");
      if(id==null)Database.insert(c,"INSERT INTO students(student_code,full_name,national_id,email,phone,date_of_birth) VALUES(?,?,?,?,?,?)",sc,fn,ni,em,ph,birth.isBlank()?null:date(birth));
      else Database.run(c,"UPDATE students SET student_code=?,full_name=?,national_id=?,email=?,phone=?,date_of_birth=? WHERE student_id=?",sc,fn,ni,em,ph,birth.isBlank()?null:date(birth),id);return null;
    });
  }
  private static void lockStudent(Connection c,long student)throws Exception{
    Database.check(Database.one(c,"SELECT student_id FROM students WHERE student_id=? FOR UPDATE",student)!=null,"Student not found.");
  }
  private static void requireUnusedStudent(Connection c,long student)throws Exception{
    Database.check(Database.num(c,"SELECT COUNT(*) FROM enrollments WHERE student_id=?",student)==0 &&
      Database.num(c,"SELECT COUNT(*) FROM attendance WHERE student_id=?",student)==0,
      "Student profile is locked: enrollment or attendance history exists (including cancelled enrollment).");
  }
  public static void checkStudentEditable(long student)throws Exception{
    training(); Database.tx(c->{lockStudent(c,student);requireUnusedStudent(c,student);return null;});
  }
  private static void requireNoAttendance(Connection c,long student,long batch)throws Exception{
    Database.check(Database.num(c,"SELECT COUNT(*) FROM attendance a JOIN practical_sessions s ON s.session_id=a.session_id WHERE s.batch_id=? AND a.student_id=?",batch,student)==0,
      "Enrollment is locked: this student already has attendance history in the class.");
  }
  private static void requireEditableEnrollment(Connection c,Map<String,Object> row)throws Exception{
    Database.check(row!=null && "ACTIVE".equals(Database.str(row,"status")),"Only active enrollments can be changed.");
    requireNoAttendance(c,Database.id(row,"student_id"),Database.id(row,"batch_id"));
    Database.check(Database.num(c,"SELECT COUNT(*) FROM batches WHERE batch_id=? AND status IN ('OPEN','IN_PROGRESS')",row.get("batch_id"))>0,"Enrollment is locked: the class is not open or in progress.");
  }
  public static void checkEnrollmentEditable(long enrollment)throws Exception{
    training(); Database.tx(c->{requireEditableEnrollment(c,Database.one(c,"SELECT * FROM enrollments WHERE enrollment_id=? FOR UPDATE",enrollment));return null;});
  }
  private static void requireNoScheduleConflict(Connection c,long student,long target,Long excluded)throws Exception{
    // Compare recurring shifts only when the overlapping date interval actually contains that weekday.
    Database.check(Database.num(c,"SELECT COUNT(*) FROM enrollments e JOIN batches b ON b.batch_id=e.batch_id JOIN batches t ON t.batch_id=? " +
      "JOIN batch_weekly_schedules x ON x.batch_id=b.batch_id JOIN batch_weekly_schedules y ON y.batch_id=t.batch_id AND y.weekday=x.weekday " +
      "WHERE e.student_id=? AND e.status='ACTIVE' AND b.status IN ('OPEN','IN_PROGRESS') AND b.batch_id<>t.batch_id AND (? IS NULL OR e.enrollment_id<>?) " +
      "AND x.start_time<y.end_time AND x.end_time>y.start_time " +
      "AND DATE_ADD(GREATEST(b.start_date,t.start_date), INTERVAL MOD(x.weekday-1-WEEKDAY(GREATEST(b.start_date,t.start_date))+7,7) DAY)<=LEAST(b.end_date,t.end_date)",target,student,excluded,excluded)==0,
      "Schedule conflict: this student has another active class at the same time.");
    Database.check(Database.num(c,"SELECT COUNT(*) FROM enrollments e JOIN practical_sessions x ON x.batch_id=e.batch_id JOIN practical_sessions y ON y.batch_id=? " +
      "WHERE e.student_id=? AND e.status='ACTIVE' AND e.batch_id<>? AND (? IS NULL OR e.enrollment_id<>?) AND x.status='SCHEDULED' AND y.status='SCHEDULED' " +
      "AND x.start_at<y.end_at AND x.end_at>y.start_at",target,student,target,excluded,excluded)==0,"Schedule conflict: practical sessions overlap another active class.");
  }
  public static void enroll(long student,long batch)throws Exception{
    training();Database.tx(c->{lockStudent(c,student);Map<String,Object> b=Database.one(c,"SELECT batch_id,status,max_students FROM batches WHERE batch_id=? FOR UPDATE",batch);
      Database.check(b!=null&&Database.str(b,"status").equals("OPEN"),"Batch is not OPEN.");
      
      long cnt=Database.num(c,"SELECT COUNT(*) FROM enrollments WHERE batch_id=? AND status='ACTIVE'",batch);
      Database.check(cnt<((Number)b.get("max_students")).longValue(),"Batch full.");
      Map<String,Object> existing=Database.one(c,"SELECT enrollment_id,status FROM enrollments WHERE student_id=? AND batch_id=? FOR UPDATE",student,batch);
      Database.check(existing==null||!Database.str(existing,"status").equals("ACTIVE"),"Student already enrolled in this batch.");
      requireNoAttendance(c,student,batch);
      requireNoScheduleConflict(c,student,batch,null);
      Map<String,Object> allocated=Database.one(c,"SELECT MIN(l.capacity) AS smallest_room FROM practical_sessions ps JOIN lab_allocations a ON a.session_id=ps.session_id AND a.released_at IS NULL JOIN laboratories l ON l.lab_id=a.lab_id WHERE ps.batch_id=? AND ps.status='SCHEDULED' AND ps.start_at>NOW()",batch);
      if(allocated!=null&&allocated.get("smallest_room")!=null)
        Database.check(cnt+1<=((Number)allocated.get("smallest_room")).longValue(),"Enrollment would exceed capacity of an allocated lab. Reallocate the room first.");
      if(existing==null)Database.insert(c,"INSERT INTO enrollments(student_id,batch_id) VALUES(?,?)",student,batch);
      else Database.run(c,"UPDATE enrollments SET status='ACTIVE',cancelled_at=NULL,enrolled_at=CURRENT_TIMESTAMP WHERE enrollment_id=?",Database.id(existing,"enrollment_id"));return null;});
  }
  public static void cancelEnrollment(long enrollment)throws Exception{
    training();Database.tx(c->{
      Map<String,Object> initial=Database.one(c,"SELECT student_id FROM enrollments WHERE enrollment_id=?",enrollment);
      Database.check(initial!=null,"Enrollment not found."); lockStudent(c,Database.id(initial,"student_id"));
      Map<String,Object> row=Database.one(c,"SELECT * FROM enrollments WHERE enrollment_id=? FOR UPDATE",enrollment);
      requireEditableEnrollment(c,row);
      Database.run(c,"UPDATE enrollments SET status='CANCELLED',cancelled_at=NOW() WHERE enrollment_id=?",enrollment);return null;
    });
  }

  /** Transfer instead of rewriting enrollment foreign keys, preserving the original enrollment history. */
  public static void transferEnrollment(long enrollment,long targetBatch)throws Exception{
    training();Database.tx(c->{
      Map<String,Object> initial=Database.one(c,"SELECT student_id FROM enrollments WHERE enrollment_id=?",enrollment);
      Database.check(initial!=null,"Enrollment not found."); lockStudent(c,Database.id(initial,"student_id"));
      Map<String,Object> existing=Database.one(c,"SELECT * FROM enrollments WHERE enrollment_id=? FOR UPDATE",enrollment);
      requireEditableEnrollment(c,existing);
      long oldBatch=Database.id(existing,"batch_id"),student=Database.id(existing,"student_id");
      Database.check(oldBatch!=targetBatch,"Select a new class different from the current class.");
      Map<String,Object> target=Database.one(c,"SELECT * FROM batches WHERE batch_id=? FOR UPDATE",targetBatch);
      Database.check(target!=null && "OPEN".equals(Database.str(target,"status")),"The new class must be open for enrollment.");
      requireNoAttendance(c,student,targetBatch);
      requireNoScheduleConflict(c,student,targetBatch,enrollment);
      long enrolled=Database.num(c,"SELECT COUNT(*) FROM enrollments WHERE batch_id=? AND status='ACTIVE'",targetBatch);
      Database.check(enrolled<((Number)target.get("max_students")).longValue(),"The new class is full.");
      Map<String,Object> allocated=Database.one(c,"SELECT MIN(l.capacity) AS capacity FROM practical_sessions ps JOIN lab_allocations a ON a.session_id=ps.session_id AND a.released_at IS NULL JOIN laboratories l ON l.lab_id=a.lab_id WHERE ps.batch_id=? AND ps.status='SCHEDULED' AND ps.start_at>NOW()",targetBatch);
      if(allocated!=null && allocated.get("capacity")!=null)
        Database.check(enrolled+1<=((Number)allocated.get("capacity")).longValue(),"The assigned lab for the new class does not have sufficient capacity.");
      Map<String,Object> prior=Database.one(c,"SELECT enrollment_id,status FROM enrollments WHERE batch_id=? AND student_id=? FOR UPDATE",targetBatch,student);
      Database.check(prior==null || !"ACTIVE".equals(Database.str(prior,"status")),"The student is already enrolled in the new class.");
      Database.run(c,"UPDATE enrollments SET status='CANCELLED',cancelled_at=NOW() WHERE enrollment_id=?",enrollment);
      if(prior==null)Database.insert(c,"INSERT INTO enrollments(student_id,batch_id) VALUES(?,?)",student,targetBatch);
      else Database.run(c,"UPDATE enrollments SET status='ACTIVE',cancelled_at=NULL,enrolled_at=NOW() WHERE enrollment_id=?",Database.id(prior,"enrollment_id"));
      return null;
    });
  }

  // OP2 / training technologies
  public static void saveStudent(com.labsync.model.StudentData form) throws Exception { saveStudent(form.id(),form.code(),form.name(),form.nationalId(),form.email(),form.phone(),form.dateOfBirth()); }
}
