package com.labsync.service;

import com.labsync.dao.Database;
import com.labsync.service.AuthService;
import java.sql.*;
import java.time.*;
import java.util.*;

/** Domain service. Transactions and validations are kept out of JavaFX views. */
public final class AttendanceService extends BusinessRules {
  public static void attendance(long sid,long student,String status,String reason)throws Exception{
    instructor();DomainChecks.requireNonblank(status,"Attendance status");
    Database.tx(c->{Map<String,Object> s=Database.one(c,"SELECT * FROM practical_sessions WHERE session_id=? FOR UPDATE",sid);
      Database.check(s!=null&&!Database.str(s,"status").equals("CANCELLED"),"Session unavailable.");
      DomainChecks.requireAttendanceWindow(((Timestamp)s.get("start_at")).toLocalDateTime(),LocalDateTime.now(),status);
      Database.check(Database.num(c,"SELECT COUNT(*) FROM instructors WHERE instructor_id=? AND user_id=?",s.get("instructor_id"),AuthService.uid())>0,"You are not the session instructor.");
      Database.check(Database.one(c,"SELECT enrollment_id FROM enrollments WHERE batch_id=? AND student_id=? AND status='ACTIVE' FOR UPDATE",s.get("batch_id"),student)!=null,"Student is not actively enrolled.");
      Map<String,Object> old=Database.one(c,"SELECT attendance_status FROM attendance WHERE session_id=? AND student_id=? FOR UPDATE",sid,student);
      if(old==null)Database.run(c,"INSERT INTO attendance(session_id,student_id,attendance_status,recorded_by) VALUES(?,?,?,?)",sid,student,status,AuthService.uid());
      else{DomainChecks.requireNonblank(reason,"Correction reason");
        Database.check(!status.equals(Database.str(old,"attendance_status")),"Attendance already has this status; choose a different status to correct it.");
        Database.run(c,"UPDATE attendance SET attendance_status=?,recorded_by=? WHERE session_id=? AND student_id=?",status,AuthService.uid(),sid,student);}
      Database.run(c,"INSERT INTO attendance_change_history(session_id,student_id,old_status,new_status,action_type,change_reason,changed_by) VALUES(?,?,?,?,?,?,?)",sid,student,old==null?null:old.get("attendance_status"),status,old==null?"CREATED":"UPDATED",reason,AuthService.uid());return null;});
  }
}
