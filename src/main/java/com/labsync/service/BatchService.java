package com.labsync.service;

import com.labsync.dao.Database;
import com.labsync.dao.TrainingLocks;
import com.labsync.service.AuthService;
import java.sql.*;
import java.time.*;
import java.util.*;

/** Domain service. Transactions and validations are kept out of JavaFX views. */
public final class BatchService extends BusinessRules {
  public static void saveTechnology(Long id,String code,String name,String description,boolean active)throws Exception{
    training();String normalized=TrainingValidation.technologyCode(code), title=TrainingValidation.technologyName(name), details=TrainingValidation.description(description);
    Database.tx(c->{
      Database.check(Database.num(c,"SELECT COUNT(*) FROM training_technologies WHERE technology_code=? AND (? IS NULL OR technology_id<>?)",normalized,id,id)==0,"Technology code already exists.");
      if(id==null)Database.insert(c,"INSERT INTO training_technologies(technology_code,technology_name,description,is_active) VALUES(?,?,?,?)",normalized,title,details,active);
      else {
        Map<String,Object> old=Database.one(c,"SELECT * FROM training_technologies WHERE technology_id=? FOR UPDATE",id);Database.check(old!=null,"Technology not found.");
        boolean changed=!normalized.equals(Database.str(old,"technology_code"))||!title.equals(Database.str(old,"technology_name"))||!details.equals(Database.str(old,"description"))||active!=AuthService.active(old.get("is_active"));
        if(changed)requireTechnologyEditable(c,id);
        Database.run(c,"UPDATE training_technologies SET technology_code=?,technology_name=?,description=?,is_active=? WHERE technology_id=?",normalized,title,details,active,id);
      }return null;});
  }
  public static void saveBatch(Long id,String code,long technology,String track,String start,String end,int capacity,String status)throws Exception{
    training();pos(capacity,"Batch capacity");String normalized=TrainingValidation.code(code);
    DomainChecks.requireChoice("Track",track,"FAST_TRACK","NORMAL_TRACK","SLOW_TRACK");
    DomainChecks.requireChoice("Batch status",status,"PLANNED","OPEN","IN_PROGRESS","COMPLETED","CANCELLED");
    TrainingValidation.dates(LocalDate.parse(start),LocalDate.parse(end));
    Database.tx(c->{
      Map<String,Object> technologyRow=Database.one(c,"SELECT * FROM training_technologies WHERE technology_id=? FOR UPDATE",technology);
      Database.check(technologyRow!=null,"Training technology not found.");
      Database.check(Database.num(c,"SELECT COUNT(*) FROM batches WHERE batch_code=? AND (? IS NULL OR batch_id<>?)",normalized,id,id)==0,"Class code already exists.");
      if(id==null){
        TrainingValidation.classCode(normalized,Database.str(technologyRow,"technology_code"),LocalDate.parse(start));
        Database.check("PLANNED".equals(status),"A new batch must begin in PLANNED state.");
        Database.check(Database.num(c,"SELECT COUNT(*) FROM training_technologies WHERE technology_id=? AND is_active=1",technology)>0,"Training technology is not active.");
        Database.insert(c,"INSERT INTO batches(batch_code,technology_id,track_type,start_date,end_date,max_students,status,created_by) VALUES(?,?,?,?,?,?,?,?)",normalized,technology,track,date(start),date(end),capacity,status,AuthService.uid());
      } else {
        Map<String,Object> old=Database.one(c,"SELECT * FROM batches WHERE batch_id=? FOR UPDATE",id);Database.check(old!=null,"Batch not found.");
        if(!Objects.equals(((Number)old.get("technology_id")).longValue(),technology))
          Database.check(Database.num(c,"SELECT COUNT(*) FROM training_technologies WHERE technology_id=? AND is_active=1",technology)>0,"New technology must be active.");
        long count=Database.num(c,"SELECT COUNT(*) FROM enrollments WHERE batch_id=? AND status='ACTIVE'",id);
        DomainChecks.requireCapacity(capacity,count);
        boolean structuralChange = !normalized.equals(Database.str(old,"batch_code")) || ((Number)old.get("technology_id")).longValue()!=technology
            || !Objects.equals(old.get("track_type").toString(),track)
            || !Objects.equals(old.get("start_date"),date(start))
            || !Objects.equals(old.get("end_date"),date(end));
        String previous=Database.str(old,"status");
        boolean capacityChanged=((Number)old.get("max_students")).intValue()!=capacity;
        if(structuralChange||capacityChanged)requireBatchEditable(c,id);
        if(structuralChange)TrainingValidation.classCode(normalized,Database.str(technologyRow,"technology_code"),LocalDate.parse(start));
        applyStatusTransition(c,id,previous,status);
        Database.run(c,"UPDATE batches SET batch_code=?,technology_id=?,track_type=?,start_date=?,end_date=?,max_students=?,status=? WHERE batch_id=?",normalized,technology,track,date(start),date(end),capacity,status,id);
      }return null;});
  }
  private static void requireState(Map<String,Object> row,String missing){
    Database.check(row!=null,missing);
    String state=Database.str(row,"edit_state");
    Database.check("Editable".equals(state),state+". Related training data must be preserved.");
  }
  private static void requireTechnologyEditable(Connection c,long id)throws Exception{
    requireState(Database.one(c,"SELECT "+TrainingLocks.TECHNOLOGY_STATE+" AS edit_state FROM training_technologies t WHERE t.technology_id=?",id),"Technology not found.");
  }
  private static void requireBatchEditable(Connection c,long id)throws Exception{
    requireState(Database.one(c,"SELECT "+TrainingLocks.BATCH_STATE+" AS edit_state FROM batches b WHERE b.batch_id=?",id),"Class not found.");
  }
  public static void checkTechnologyEditable(long id)throws Exception{
    training();try(Connection c=Database.open()){requireTechnologyEditable(c,id);}
  }
  public static void checkBatchEditable(long id)throws Exception{
    training();try(Connection c=Database.open()){requireBatchEditable(c,id);}
  }
  public static void checkWeeklyEditable(long id)throws Exception{
    training();try(Connection c=Database.open()){
      requireState(Database.one(c,"SELECT "+TrainingLocks.WEEKLY_STATE+" AS edit_state FROM batch_weekly_schedules w JOIN batches b ON b.batch_id=w.batch_id WHERE w.weekly_schedule_id=?",id),"Weekly shift not found.");
    }
  }
  /** Status-only operation: no catalog fields are accepted or overwritten. */
  public static void changeBatchStatus(long id,String status)throws Exception{
    training();DomainChecks.requireChoice("Batch status",status,"PLANNED","OPEN","IN_PROGRESS","COMPLETED","CANCELLED");
    Database.tx(c->{Map<String,Object> old=Database.one(c,"SELECT status FROM batches WHERE batch_id=? FOR UPDATE",id);Database.check(old!=null,"Batch not found.");
      applyStatusTransition(c,id,Database.str(old,"status"),status);
      Database.run(c,"UPDATE batches SET status=? WHERE batch_id=?",status,id);return null;});
  }
  private static void applyStatusTransition(Connection c,long id,String previous,String status)throws Exception{
        if(!status.equals(previous))Database.check(allowedTransition(previous,status),"Invalid batch status transition: "+previous+" -> "+status);
        if(!status.equals(previous)&&"COMPLETED".equals(status))Database.check(Database.num(c,"SELECT COUNT(*) FROM practical_sessions WHERE batch_id=? AND status='SCHEDULED'",id)==0,
            "Complete or cancel every scheduled practical session before closing the batch.");
        if("CANCELLED".equals(status)&&!status.equals(previous)) {
          List<Map<String,Object>> sessions=Database.rows(c,"SELECT * FROM practical_sessions WHERE batch_id=? AND status='SCHEDULED' AND start_at>NOW() FOR UPDATE",id);
          Database.check(Database.num(c,"SELECT COUNT(*) FROM practical_sessions WHERE batch_id=? AND status='SCHEDULED' AND start_at<=NOW()",id)==0,"Cannot cancel class with a started scheduled session.");
          for(Map<String,Object> s:sessions)SchedulingService.requireNoSessionData(c,Database.id(s,"session_id"));
          // Cancel future obligations and active enrollment, preserving the rows for audit/reporting.
          Database.run(c,"UPDATE enrollments SET status='CANCELLED',cancelled_at=NOW() WHERE batch_id=? AND status='ACTIVE'",id);
          for(Map<String,Object> s:sessions){
            Database.run(c,"UPDATE practical_sessions SET status='CANCELLED' WHERE session_id=?",s.get("session_id"));
            Database.run(c,"UPDATE lab_allocations SET released_at=NOW() WHERE session_id=? AND released_at IS NULL",s.get("session_id"));
            Database.run(c,"INSERT INTO schedule_change_history(session_id,old_start_at,old_end_at,new_start_at,new_end_at,old_instructor_id,new_instructor_id,old_status,new_status,reason,changed_by) VALUES(?,?,?,?,?,?,?,?,?,?,?)",
                s.get("session_id"),s.get("start_at"),s.get("end_at"),s.get("start_at"),s.get("end_at"),s.get("instructor_id"),s.get("instructor_id"),"SCHEDULED","CANCELLED","Batch cancelled",AuthService.uid());
          }
        }
        if(!status.equals(previous)&&("CANCELLED".equals(status)||"COMPLETED".equals(status)))
          Database.run(c,"UPDATE instructor_assignments SET ended_at=GREATEST(NOW(), DATE_ADD(assigned_at, INTERVAL 1 SECOND)) WHERE batch_id=? AND ended_at IS NULL",id);
  }
  public static boolean allowedTransition(String prev,String next){return switch(prev){case "PLANNED"->next.equals("OPEN")||next.equals("CANCELLED");case "OPEN"->next.equals("IN_PROGRESS")||next.equals("CANCELLED");case "IN_PROGRESS"->next.equals("COMPLETED")||next.equals("CANCELLED");default->false;};}
  private static Map<String,Object> editableBatch(Connection c,long batch,boolean changeExisting)throws Exception{
    Map<String,Object> b=Database.one(c,"SELECT * FROM batches WHERE batch_id=? FOR UPDATE",batch);
    Database.check(b!=null,"Class not found.");
    requireState(Database.one(c,"SELECT "+(changeExisting?TrainingLocks.WEEKLY_STATE:TrainingLocks.WEEKLY_ADD_STATE)+" AS edit_state FROM batches b WHERE b.batch_id=?",batch),"Class not found.");
    // Serialize schedule changes for different classes sharing the same students.
    for(var student:Database.rows(c,"SELECT student_id FROM enrollments WHERE batch_id=? AND status='ACTIVE' ORDER BY student_id",batch))
      Database.one(c,"SELECT student_id FROM students WHERE student_id=? FOR UPDATE",student.get("student_id"));
    return b;
  }
  private static void validateShift(Connection c,Map<String,Object> b,TrainingValidation.Shift s,Long excluded)throws Exception{
    long batch=Database.id(b,"batch_id");int day=s.weekday();Time start=Time.valueOf(s.start()),end=Time.valueOf(s.end());
    String prefix=s.start()+"–"+s.end()+" "+DayOfWeek.of(day)+": ";
    Database.check(Database.num(c,"SELECT COUNT(*) FROM batch_weekly_schedules WHERE batch_id=? AND (? IS NULL OR weekly_schedule_id<>?) AND weekday=? AND start_time<? AND end_time>?",batch,excluded,excluded,day,end,start)==0,prefix+"Overlaps an existing shift for this class.");
    Map<String,Object> current=Database.one(c,"SELECT instructor_id FROM instructor_assignments WHERE batch_id=? AND ended_at IS NULL",batch);
    String overlap=" AND DATE_ADD(GREATEST(other.start_date,?), INTERVAL MOD(w.weekday-1-WEEKDAY(GREATEST(other.start_date,?))+7,7) DAY)<=LEAST(other.end_date,?)";
    if(current!=null){long instructor=Database.id(current,"instructor_id");Database.one(c,"SELECT instructor_id FROM instructors WHERE instructor_id=? FOR UPDATE",instructor);
      Database.check(Database.num(c,"SELECT COUNT(*) FROM instructor_assignments a JOIN batches other ON other.batch_id=a.batch_id JOIN batch_weekly_schedules w ON w.batch_id=other.batch_id WHERE a.instructor_id=? AND a.batch_id<>? AND a.ended_at IS NULL AND other.status IN('PLANNED','OPEN','IN_PROGRESS') AND w.weekday=? AND w.start_time<? AND w.end_time>?"+overlap,instructor,batch,day,end,start,b.get("start_date"),b.get("start_date"),b.get("end_date"))==0,prefix+"Conflicts with the assigned instructor's other class.");}
    Database.check(Database.num(c,"SELECT COUNT(*) FROM enrollments own JOIN enrollments e ON e.student_id=own.student_id JOIN batches other ON other.batch_id=e.batch_id JOIN batch_weekly_schedules w ON w.batch_id=other.batch_id WHERE own.batch_id=? AND own.status='ACTIVE' AND e.batch_id<>? AND e.status='ACTIVE' AND other.status IN('OPEN','IN_PROGRESS') AND w.weekday=? AND w.start_time<? AND w.end_time>?"+overlap,batch,batch,day,end,start,b.get("start_date"),b.get("start_date"),b.get("end_date"))==0,prefix+"Conflicts with another active class of an enrolled student.");
  }
  public static void removeWeekly(long shift)throws Exception{training();Database.tx(c->{Map<String,Object> old=Database.one(c,"SELECT batch_id FROM batch_weekly_schedules WHERE weekly_schedule_id=?",shift);Database.check(old!=null,"Weekly shift not found.");editableBatch(c,Database.id(old,"batch_id"),true);Database.check(Database.run(c,"DELETE FROM batch_weekly_schedules WHERE weekly_schedule_id=?",shift)==1,"Weekly shift no longer exists.");return null;});}
  public static void addWeekly(long batch,int weekday,String start,String end)throws Exception{addWeeklyMany(batch,List.of(new TrainingValidation.Shift(weekday,LocalTime.parse(start),LocalTime.parse(end))));}
  /** All selected days are validated and inserted in one transaction. Any failure rolls back all. */
  public static void addWeeklyMany(long batch,List<TrainingValidation.Shift> shifts)throws Exception{
    training();List<TrainingValidation.Shift> selected=List.copyOf(shifts);Database.tx(c->{Map<String,Object> b=editableBatch(c,batch,false);
      TrainingValidation.shifts(selected,LocalDate.parse(Database.str(b,"start_date")),LocalDate.parse(Database.str(b,"end_date")));
      for(var s:selected){validateShift(c,b,s,null);Database.run(c,"INSERT INTO batch_weekly_schedules(batch_id,weekday,start_time,end_time) VALUES(?,?,?,?)",batch,s.weekday(),Time.valueOf(s.start()),Time.valueOf(s.end()));}return null;});
  }
  public static void updateWeekly(long shift,int weekday,String start,String end)throws Exception{
    training();var s=new TrainingValidation.Shift(weekday,LocalTime.parse(start),LocalTime.parse(end));Database.tx(c->{Map<String,Object> old=Database.one(c,"SELECT batch_id FROM batch_weekly_schedules WHERE weekly_schedule_id=?",shift);Database.check(old!=null,"Weekly shift not found.");Map<String,Object> b=editableBatch(c,Database.id(old,"batch_id"),true);
      Database.check(Database.one(c,"SELECT weekly_schedule_id FROM batch_weekly_schedules WHERE weekly_schedule_id=? FOR UPDATE",shift)!=null,"Weekly shift no longer exists.");
      TrainingValidation.shifts(List.of(s),LocalDate.parse(Database.str(b,"start_date")),LocalDate.parse(Database.str(b,"end_date")));validateShift(c,b,s,shift);
      Database.run(c,"UPDATE batch_weekly_schedules SET weekday=?,start_time=?,end_time=? WHERE weekly_schedule_id=?",weekday,Time.valueOf(s.start()),Time.valueOf(s.end()),shift);return null;});
  }

  // OP3 - Instructors and specialization
  public static void saveBatch(com.labsync.model.BatchData form) throws Exception { saveBatch(form.id(),form.code(),form.technologyId(),form.track(),form.startDate(),form.endDate(),form.capacity(),form.status()); }
}
