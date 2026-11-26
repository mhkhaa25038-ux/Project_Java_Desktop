package com.labsync.service;

import com.labsync.dao.Database;
import com.labsync.service.AuthService;
import java.sql.*;
import java.time.*;
import java.util.*;

/** Domain service. Transactions and validations are kept out of JavaFX views. */
public final class LaboratoryService extends BusinessRules {
  public static void verifyLabAvailable(Connection c,long lab,Timestamp st,Timestamp en,long excludeSession)throws Exception{
    Map<String,Object> l=Database.one(c,"SELECT * FROM laboratories WHERE lab_id=? FOR UPDATE",lab);Database.check(l!=null&&Database.str(l,"status").equals("ACTIVE"),"Laboratory unavailable.");
    Database.check(Database.num(c,"SELECT COUNT(*) FROM lab_allocations a JOIN practical_sessions s ON s.session_id=a.session_id WHERE a.lab_id=? AND a.released_at IS NULL AND s.status<>'CANCELLED' AND s.session_id<>? AND s.start_at<? AND s.end_at>?",lab,excludeSession,en,st)==0,"Laboratory booking conflict.");
  }
  public static void allocateLab(long sid,long lab,String note)throws Exception{
    training();String cleanNote=LabValidation.note(note);Database.tx(c->{
      Map<String,Object> reference=Database.one(c,"SELECT batch_id FROM practical_sessions WHERE session_id=?",sid);
      Database.check(reference!=null,"Session unavailable.");
      Database.one(c,"SELECT batch_id FROM batches WHERE batch_id=? FOR UPDATE",reference.get("batch_id"));
      Map<String,Object> s=Database.one(c,"SELECT * FROM practical_sessions WHERE session_id=? FOR UPDATE",sid);
      Database.check(s!=null&&Database.str(s,"status").equals("SCHEDULED"),"Session unavailable.");
      Database.check(((Timestamp)s.get("start_at")).after(new Timestamp(System.currentTimeMillis())),"Cannot allocate a room for a past session.");
      Database.check(Database.num(c,"SELECT COUNT(*) FROM attendance WHERE session_id=?",sid)==0,"Room assignment locked: attendance exists.");
      verifyLabAvailable(c,lab,(Timestamp)s.get("start_at"),(Timestamp)s.get("end_at"),sid);
      long enrollment=Database.num(c,"SELECT COUNT(*) FROM enrollments WHERE batch_id=? AND status='ACTIVE'",s.get("batch_id"));
      long capacity=Database.num(c,"SELECT capacity FROM laboratories WHERE lab_id=?",lab);Database.check(enrollment<=capacity,"Room is smaller than active enrollment.");
      Map<String,Object> previous=Database.one(c,"SELECT allocation_id,lab_id FROM lab_allocations WHERE session_id=? AND released_at IS NULL FOR UPDATE",sid);
      if(previous!=null){Database.check(Database.id(previous,"lab_id")!=lab,"Session already allocated to this lab.");Database.run(c,"UPDATE lab_allocations SET released_at=NOW() WHERE allocation_id=?",Database.id(previous,"allocation_id"));}
      Database.insert(c,"INSERT INTO lab_allocations(session_id,lab_id,allocated_by,note) VALUES(?,?,?,?)",sid,lab,AuthService.uid(),cleanNote);return null;});
  }
  public static void releaseLab(long sid)throws Exception{training();Database.tx(c->{
    Map<String,Object> s=Database.one(c,"SELECT start_at,status FROM practical_sessions WHERE session_id=? FOR UPDATE",sid);
    Database.check(s!=null&&"SCHEDULED".equals(Database.str(s,"status")),"Select a scheduled session.");
    Database.check(((Timestamp)s.get("start_at")).after(new Timestamp(System.currentTimeMillis())),"Cannot release historical room allocations.");
    Database.check(Database.num(c,"SELECT COUNT(*) FROM attendance WHERE session_id=?",sid)==0,"Room assignment locked: attendance exists.");
    Database.check(Database.run(c,"UPDATE lab_allocations SET released_at=NOW() WHERE session_id=? AND released_at IS NULL",sid)>0,"No active room allocation found.");return null;});}
  /** Query available ACTIVE labs for a session; actual allocation still validates transactionally. */
  public static String availableLabs(long sid) throws Exception {
    training();
    try(Connection c=Database.open()){
      Map<String,Object> session=Database.one(c,"SELECT batch_id,start_at,end_at,status FROM practical_sessions WHERE session_id=?",sid);
      Database.check(session!=null&&"SCHEDULED".equals(Database.str(session,"status")),"Select a scheduled session.");
      long enrollment=Database.num(c,"SELECT COUNT(*) FROM enrollments WHERE batch_id=? AND status='ACTIVE'",session.get("batch_id"));
      List<Map<String,Object>> labs=Database.rows(c,"SELECT l.lab_id,l.lab_code,l.lab_name,l.capacity FROM laboratories l WHERE l.status='ACTIVE' AND l.capacity>=? AND NOT EXISTS (SELECT 1 FROM lab_allocations a JOIN practical_sessions s ON s.session_id=a.session_id WHERE a.lab_id=l.lab_id AND a.released_at IS NULL AND s.status<>'CANCELLED' AND s.session_id<>? AND s.start_at<? AND s.end_at>?) ORDER BY l.lab_code",enrollment,sid,session.get("end_at"),session.get("start_at"));
      StringBuilder out=new StringBuilder("Available labs (for reference):\n");
      if(labs.isEmpty())out.append("No suitable labs available.");
      for(Map<String,Object> l:labs)out.append(l.get("lab_id")).append(" — ").append(l.get("lab_code")).append(" — ").append(l.get("lab_name")).append(" — capacity ").append(l.get("capacity")).append('\n');
      out.append("\nThe system will recheck lab availability when saving the assignment.");return out.toString();
    }
  }
  private static void requireUnusedLab(Connection c,long id)throws Exception{
    Database.check(Database.one(c,"SELECT lab_id FROM laboratories WHERE lab_id=? FOR UPDATE",id)!=null,"Lab not found.");
    Database.check(Database.num(c,"SELECT COUNT(*) FROM lab_allocations WHERE lab_id=?",id)==0,"Lab locked: room assignment history exists.");
    Database.check(Database.num(c,"SELECT COUNT(*) FROM computers WHERE lab_id=?",id)==0,"Lab locked: computers are assigned.");
    Database.check(Database.num(c,"SELECT COUNT(*) FROM computer_room_history WHERE old_lab_id=? OR new_lab_id=?",id,id)==0,"Lab locked: computer movement history exists.");
  }
  public static void checkLabEditable(long id)throws Exception{training();Database.tx(c->{requireUnusedLab(c,id);return null;});}
  public static void saveLab(Long id,String code,String name,String location,int capacity,String status)throws Exception{
    training();String cleanCode=LabValidation.code(code),cleanName=LabValidation.name(name),cleanLocation=LabValidation.location(location);LabValidation.capacity(capacity);
    DomainChecks.requireChoice("Laboratory status",status,"ACTIVE","MAINTENANCE","INACTIVE");
    Database.tx(c->{
      if(id!=null)requireUnusedLab(c,id);
      Database.check(Database.num(c,"SELECT COUNT(*) FROM laboratories WHERE UPPER(lab_code)=? AND lab_id<>?",cleanCode,id==null?0:id)==0,"Lab code already exists.");
      if(id==null)Database.insert(c,"INSERT INTO laboratories(lab_code,lab_name,location,capacity,status) VALUES(?,?,?,?,?)",cleanCode,cleanName,cleanLocation,capacity,status);
      else Database.run(c,"UPDATE laboratories SET lab_code=?,lab_name=?,location=?,capacity=?,status=? WHERE lab_id=?",cleanCode,cleanName,cleanLocation,capacity,status,id);
      return null;});
  }
  // Operation 4: laboratory management (no destructive deletes)
  public static void saveLab(com.labsync.model.LaboratoryData form) throws Exception { saveLab(form.id(),form.code(),form.name(),form.location(),form.capacity(),form.status()); }
}
