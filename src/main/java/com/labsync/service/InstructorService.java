package com.labsync.service;

import com.labsync.dao.Database;
import java.sql.*;
import java.util.*;

/** Instructor writes are guarded in the domain layer, not only the JavaFX forms. */
public final class InstructorService extends BusinessRules {
  private static final String PROFILE_LOCK="Instructor profile is locked because qualifications or teaching history exist.";
  private static final String SKILL_LOCK="This qualification has teaching history and cannot be edited or removed.";
  private static final String ASSIGN_LOCK="Assignment is locked: the class has started, closed, or has practical session history.";
  private static Map<String,Object> lockInstructor(Connection c,long id)throws Exception{
    var r=Database.one(c,"SELECT * FROM instructors WHERE instructor_id=? FOR UPDATE",id);
    Database.check(r!=null,"Instructor not found.");return r;
  }
  private static void editableProfile(Connection c,long id)throws Exception{
    Database.check(Database.num(c,"SELECT (SELECT COUNT(*) FROM instructor_skills WHERE instructor_id=?)+(SELECT COUNT(*) FROM instructor_assignments WHERE instructor_id=?)+(SELECT COUNT(*) FROM practical_sessions WHERE instructor_id=?)+(SELECT COUNT(*) FROM schedule_change_history WHERE old_instructor_id=? OR new_instructor_id=?)",id,id,id,id,id)==0,PROFILE_LOCK);
  }
  public static void checkInstructorEditable(long id)throws Exception{training();Database.tx(c->{lockInstructor(c,id);editableProfile(c,id);return null;});}
  public static void saveInstructor(Long id,String code,String name,String email,String phone,String status,Long account)throws Exception{
    training();String cleanCode=InstructorValidation.code(code),cleanName=InstructorValidation.clean(name),cleanEmail=InstructorValidation.clean(email).toLowerCase(Locale.ROOT),rawPhone=InstructorValidation.clean(phone),cleanPhone=InstructorValidation.phone(phone);
    InstructorValidation.validate(cleanCode,cleanName,cleanEmail,rawPhone,status);
    Database.tx(c->{
      // Serialize contact uniqueness checks even though legacy SQL has no unique phone index.
      Database.one(c,"SELECT role_id FROM roles WHERE role_code='INSTRUCTOR' FOR UPDATE");
      if(id!=null){lockInstructor(c,id);editableProfile(c,id);}
      long exclude=id==null?0:id;
      Database.check(Database.num(c,"SELECT COUNT(*) FROM instructors WHERE instructor_code=? AND instructor_id<>?",cleanCode,exclude)==0,"Instructor code already exists.");
      if(!cleanEmail.isBlank())Database.check(Database.num(c,"SELECT COUNT(*) FROM instructors WHERE email=? AND instructor_id<>?",cleanEmail,exclude)==0,"Instructor email already exists.");
      if(!cleanPhone.isBlank())Database.check(Database.num(c,"SELECT COUNT(*) FROM instructors WHERE phone IN (?,?) AND instructor_id<>?",cleanPhone,"+84"+cleanPhone.substring(1),exclude)==0,"Instructor phone already exists.");
      if(account!=null){
        Database.check(Database.num(c,"SELECT COUNT(*) FROM user_accounts u JOIN roles r ON r.role_id=u.role_id WHERE u.user_id=? AND u.is_active=1 AND r.role_code='INSTRUCTOR'",account)>0,"Linked account must be an active INSTRUCTOR account.");
        Database.check(Database.num(c,"SELECT COUNT(*) FROM instructors WHERE user_id=? AND instructor_id<>?",account,exclude)==0,"This account is already linked to another instructor.");
      }
      if(id==null)Database.insert(c,"INSERT INTO instructors(instructor_code,full_name,email,phone,status,user_id) VALUES(?,?,?,?,?,?)",cleanCode,cleanName,cleanEmail,cleanPhone,status,account);
      else Database.run(c,"UPDATE instructors SET instructor_code=?,full_name=?,email=?,phone=?,status=?,user_id=? WHERE instructor_id=?",cleanCode,cleanName,cleanEmail,cleanPhone,status,account,id);
      return null;
    });
  }
  private static void editableSkill(Connection c,long instructor,long tech)throws Exception{
    Database.check(Database.num(c,"SELECT COUNT(*) FROM instructor_skills WHERE instructor_id=? AND technology_id=?",instructor,tech)>0,"Qualification not found.");
    Database.check(Database.num(c,"SELECT (SELECT COUNT(*) FROM instructor_assignments a JOIN batches b ON b.batch_id=a.batch_id WHERE a.instructor_id=? AND b.technology_id=?)+(SELECT COUNT(*) FROM practical_sessions s JOIN batches b ON b.batch_id=s.batch_id WHERE s.instructor_id=? AND b.technology_id=?)",instructor,tech,instructor,tech)==0,SKILL_LOCK);
  }
  public static void checkSkillEditable(long instructor,long tech)throws Exception{training();Database.tx(c->{lockInstructor(c,instructor);editableSkill(c,instructor,tech);return null;});}
  private static void newSkill(Connection c,long instructor,long tech)throws Exception{
    Database.check(Database.num(c,"SELECT COUNT(*) FROM instructors WHERE instructor_id=? AND status='ACTIVE'",instructor)>0,"Instructor must be active.");
    Database.check(Database.one(c,"SELECT technology_id FROM training_technologies WHERE technology_id=? AND is_active=1 FOR UPDATE",tech)!=null,"Technology must be active.");
    Database.check(Database.num(c,"SELECT COUNT(*) FROM instructor_skills WHERE instructor_id=? AND technology_id=?",instructor,tech)==0,"Instructor already has this qualification.");
  }
  public static void removeSkill(long instructor,long tech)throws Exception{training();Database.tx(c->{lockInstructor(c,instructor);editableSkill(c,instructor,tech);Database.run(c,"DELETE FROM instructor_skills WHERE instructor_id=? AND technology_id=?",instructor,tech);return null;});}
  public static void addSkill(long instructor,long tech)throws Exception{training();Database.tx(c->{lockInstructor(c,instructor);newSkill(c,instructor,tech);Database.run(c,"INSERT INTO instructor_skills(instructor_id,technology_id) VALUES(?,?)",instructor,tech);return null;});}
  public static void replaceSkill(long instructor,long oldTechnology,long newTechnology)throws Exception{
    training();Database.check(oldTechnology!=newTechnology,"Select a different qualification.");
    Database.tx(c->{lockInstructor(c,instructor);editableSkill(c,instructor,oldTechnology);newSkill(c,instructor,newTechnology);Database.run(c,"DELETE FROM instructor_skills WHERE instructor_id=? AND technology_id=?",instructor,oldTechnology);Database.run(c,"INSERT INTO instructor_skills(instructor_id,technology_id) VALUES(?,?)",instructor,newTechnology);return null;});
  }
  private static Map<String,Object> editableBatch(Connection c,long batch)throws Exception{
    var b=Database.one(c,"SELECT * FROM batches WHERE batch_id=? FOR UPDATE",batch);Database.check(b!=null,"Class not found.");
    Database.check(Set.of("PLANNED","OPEN").contains(Database.str(b,"status"))&&Database.num(c,"SELECT COUNT(*) FROM practical_sessions WHERE batch_id=?",batch)==0,ASSIGN_LOCK);return b;
  }
  private static Map<String,Object> activeAssignment(Connection c,long batch)throws Exception{return Database.one(c,"SELECT * FROM instructor_assignments WHERE batch_id=? AND ended_at IS NULL FOR UPDATE",batch);}
  private static long assignmentBatch(Connection c,long assignment)throws Exception{var a=Database.one(c,"SELECT batch_id FROM instructor_assignments WHERE assignment_id=?",assignment);Database.check(a!=null,"Assignment not found.");return Database.id(a,"batch_id");}
  private static void expectAssignment(Map<String,Object> curr,Long expected)throws Exception{
    Database.check(expected==null?curr==null:curr!=null&&Database.id(curr,"assignment_id")==expected,"Assignment changed or ended. Refresh and select again.");
  }
  public static void checkAssignmentEditable(long assignment)throws Exception{training();Database.tx(c->{long b=assignmentBatch(c,assignment);editableBatch(c,b);expectAssignment(activeAssignment(c,b),assignment);return null;});}
  /** For callers other than the confirmation dialog: create only, never silently replace. */
  public static void assignInstructor(long batch,long instructor)throws Exception{assignInstructor(batch,instructor,null);}
  public static void assignInstructor(long batch,long instructor,Long expectedAssignment)throws Exception{
    training();Database.tx(c->{var b=editableBatch(c,batch);
      var curr=activeAssignment(c,batch);expectAssignment(curr,expectedAssignment);
      Database.check(Database.num(c,"SELECT COUNT(*) FROM batch_weekly_schedules WHERE batch_id=?",batch)>0,"Set weekly class shifts before assigning an instructor.");
      lockInstructor(c,instructor);
      Database.check(Database.num(c,"SELECT COUNT(*) FROM instructors i JOIN instructor_skills k ON k.instructor_id=i.instructor_id JOIN training_technologies t ON t.technology_id=k.technology_id WHERE i.instructor_id=? AND i.status='ACTIVE' AND k.technology_id=? AND t.is_active=1",instructor,b.get("technology_id"))>0,"Instructor inactive or lacks subject qualification.");
      if(curr!=null)Database.check(Database.id(curr,"instructor_id")!=instructor,"Instructor already assigned.");
      long conflict=Database.num(c,"SELECT COUNT(*) FROM instructor_assignments a JOIN batches b ON b.batch_id=a.batch_id JOIN batch_weekly_schedules s ON s.batch_id=b.batch_id JOIN batch_weekly_schedules p ON p.batch_id=? AND p.weekday=s.weekday AND p.start_time<s.end_time AND s.start_time<p.end_time WHERE a.instructor_id=? AND a.ended_at IS NULL AND a.batch_id<>? AND b.status IN('PLANNED','OPEN','IN_PROGRESS') AND b.start_date<=? AND b.end_date>=?",batch,instructor,batch,b.get("end_date"),b.get("start_date"));
      Database.check(conflict==0,"Instructor has overlapping batch weekly schedules.");
      if(curr!=null)Database.run(c,"UPDATE instructor_assignments SET ended_at=GREATEST(NOW(),DATE_ADD(assigned_at, INTERVAL 1 SECOND)) WHERE assignment_id=?",Database.id(curr,"assignment_id"));
      Database.insert(c,"INSERT INTO instructor_assignments(batch_id,instructor_id,assigned_by) VALUES(?,?,?)",batch,instructor,AuthService.uid());return null;
    });
  }
  public static void endAssignment(long assignmentId)throws Exception{
    training();Database.tx(c->{long b=assignmentBatch(c,assignmentId);editableBatch(c,b);expectAssignment(activeAssignment(c,b),assignmentId);Database.run(c,"UPDATE instructor_assignments SET ended_at=GREATEST(NOW(),DATE_ADD(assigned_at,INTERVAL 1 SECOND)) WHERE assignment_id=? AND ended_at IS NULL",assignmentId);return null;});
  }
}
