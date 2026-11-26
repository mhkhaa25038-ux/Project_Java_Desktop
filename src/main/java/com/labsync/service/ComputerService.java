package com.labsync.service;

import com.labsync.dao.Database;
import com.labsync.service.AuthService;
import java.sql.*;
import java.time.*;
import java.util.*;

/** Domain service. Transactions and validations are kept out of JavaFX views. */
public final class ComputerService extends BusinessRules {
  public static void saveComputer(Long id,String code,String cpu,int cores,double ram,double storage,String os,String status,String reason)throws Exception{
    tech();String normalized=EquipmentValidation.code(code);EquipmentValidation.specs(cpu,cores,ram,storage,os);pos(cores,"CPU cores");Database.check(Double.isFinite(ram)&&Double.isFinite(storage)&&ram>0&&storage>0,"RAM/storage must be positive finite numbers");
    DomainChecks.requireNonblank(code,"Computer code");DomainChecks.requireNonblank(cpu,"CPU model");
    DomainChecks.requireChoice("Computer status",status,"WORKING","FAULTY","UNDER_MAINTENANCE");
    Database.tx(c->{String json="{\"cpu\":\""+escape(cpu)+"\",\"cores\":"+cores+",\"ram\":"+ram+",\"storage\":"+storage+",\"os\":\""+escape(os)+"\",\"status\":\""+escape(status)+"\"}";
      Database.check(Database.num(c,"SELECT COUNT(*) FROM computers WHERE computer_code=? AND (? IS NULL OR computer_id<>?)",normalized,id,id)==0,"Computer code already exists.");
      Database.check(Database.num(c,"SELECT COUNT(*) FROM laboratories WHERE lab_code=?",normalized.substring(0,6))==1,"The room prefix must match an existing lab.");
      if(id==null){Database.check("WORKING".equals(status),"Register new computers as Working; report faults through Incidents.");long created=Database.insert(c,"INSERT INTO computers(computer_code,cpu_model,cpu_cores,ram_gb,storage_gb,os_name,status) VALUES(?,?,?,?,?,?,?)",normalized,cpu,cores,ram,storage,os,status);
        Database.run(c,"INSERT INTO computer_configuration_history(computer_id,new_configuration,change_reason,changed_by) VALUES(?,?,?,?)",created,json,"Computer registered",AuthService.uid());}
      else {Map<String,Object> old=Database.one(c,"SELECT * FROM computers WHERE computer_id=? FOR UPDATE",id);Database.check(old!=null,"Computer not found");
        Database.check(old.get("lab_id")==null && Database.num(c,"SELECT COUNT(*) FROM computer_room_history WHERE computer_id=?",id)==0 && Database.num(c,"SELECT COUNT(*) FROM incident_tickets WHERE computer_id=?",id)==0,"Computer profile locked: placement or incident data exists.");
        Database.check(Database.num(c,"SELECT COUNT(*) FROM computer_configuration_history WHERE computer_id=?",id)<=1,"Computer profile locked: specification history exists.");
        EquipmentValidation.text(reason,"Change reason",3,255);
        Database.check(status.equals(Database.str(old,"status")),"Use Incident Management to change the computer condition.");
        if(status.equals("WORKING"))Database.check(Database.num(c,"SELECT COUNT(*) FROM incident_tickets WHERE computer_id=? AND status NOT IN('RESOLVED','CLOSED')",id)==0,"Cannot mark Working while open incidents exist.");
        Database.run(c,"UPDATE computers SET computer_code=?,cpu_model=?,cpu_cores=?,ram_gb=?,storage_gb=?,os_name=?,status=? WHERE computer_id=?",normalized,cpu,cores,ram,storage,os,status,id);
        Database.run(c,"INSERT INTO computer_configuration_history(computer_id,old_configuration,new_configuration,change_reason,changed_by) VALUES(?,?,?,?,?)",id,computerJSON(old),json,reason,AuthService.uid());
}
      return null;});
  }
  public static String escape(String v){return v.replace("\\","\\\\").replace("\"","\\\"").replace("\n"," ");}
  public static String computerJSON(Map<String,Object> c){return "{\"cpu\":\""+escape(Database.str(c,"cpu_model"))+"\",\"cores\":"+c.get("cpu_cores")+",\"ram\":"+c.get("ram_gb")+",\"storage\":"+c.get("storage_gb")+",\"os\":\""+escape(Database.str(c,"os_name"))+"\",\"status\":\""+escape(Database.str(c,"status"))+"\"}";}
  // OP8 - Computer relocation
  public static String moveComputer(long computer,Long newLab,String reason)throws Exception{
    tech();EquipmentValidation.text(reason,"Movement reason",3,255);return Database.tx(c->{Map<String,Object> comp=Database.one(c,"SELECT * FROM computers WHERE computer_id=? FOR UPDATE",computer);Database.check(comp!=null,"Computer not found");
      Long oldLab=comp.get("lab_id")==null?null:((Number)comp.get("lab_id")).longValue();
      Database.check(Database.num(c,"SELECT COUNT(*) FROM incident_tickets WHERE computer_id=? AND status NOT IN ('RESOLVED','CLOSED')",computer)==0,"Computer placement locked: unresolved incident exists.");
      // Never disturb a lab during a live scheduled session. Future reservations retain the existing readiness guard.
      for(Long labId:new Long[]{oldLab,newLab})if(labId!=null){Database.one(c,"SELECT lab_id FROM laboratories WHERE lab_id=? FOR UPDATE",labId);Database.check(Database.num(c,"SELECT COUNT(*) FROM lab_allocations a JOIN practical_sessions s ON s.session_id=a.session_id WHERE a.lab_id=? AND a.released_at IS NULL AND s.status='SCHEDULED' AND s.start_at<=NOW() AND s.end_at>NOW()",labId)==0,"Placement locked: a practical session is in progress in this lab.");}
      Database.check(!Objects.equals(oldLab,newLab),"Computer already located in this lab.");
      if(oldLab!=null && "WORKING".equals(Database.str(comp,"status"))){
        long remaining=Database.num(c,"SELECT COUNT(*) FROM computers WHERE lab_id=? AND status='WORKING' AND computer_id<>?",oldLab,computer);
        List<Map<String,Object>> upcoming=Database.rows(c,"SELECT s.batch_id,s.session_id FROM lab_allocations a JOIN practical_sessions s ON s.session_id=a.session_id WHERE a.lab_id=? AND a.released_at IS NULL AND s.status='SCHEDULED' AND s.end_at>NOW()",oldLab);
        for(Map<String,Object> booked:upcoming){
          long required=Database.num(c,"SELECT COUNT(*) FROM enrollments WHERE batch_id=? AND status='ACTIVE'",booked.get("batch_id"));
          Database.check(remaining>=required,"Cannot remove or move this computer: lab has session #"+booked.get("session_id")+" requiring "+required+" working computers; moving it would leave only "+remaining+".");
        }
      }
      if(newLab!=null){Map<String,Object> lab=Database.one(c,"SELECT * FROM laboratories WHERE lab_id=? FOR UPDATE",newLab);
        Database.check(lab!=null&&Database.str(lab,"status").equals("ACTIVE"),"Destination lab not available.");
        Database.check(Database.num(c,"SELECT COUNT(*) FROM computers WHERE lab_id=?",newLab)<((Number)lab.get("capacity")).longValue(),"Lab capacity exceeded.");}
      Database.run(c,"UPDATE computers SET lab_id=? WHERE computer_id=?",newLab,computer);
      Database.run(c,"INSERT INTO computer_room_history(computer_id,old_lab_id,new_lab_id,moved_by,reason) VALUES(?,?,?,?,?)",computer,oldLab,newLab,AuthService.uid(),reason);
      StringBuilder warning=new StringBuilder("Computer moved. Check the number of working computers before the practical session.");
      for(Long labId:new Long[]{oldLab,newLab}){
        if(labId==null)continue;
        List<Map<String,Object>> booked=Database.rows(c,"SELECT s.session_id,s.batch_id FROM lab_allocations a JOIN practical_sessions s ON s.session_id=a.session_id WHERE a.lab_id=? AND a.released_at IS NULL AND s.status='SCHEDULED' AND s.start_at>NOW()",labId);
        long working=Database.num(c,"SELECT COUNT(*) FROM computers WHERE lab_id=? AND status='WORKING'",labId);
        for(Map<String,Object> item:booked){long enrolled=Database.num(c,"SELECT COUNT(*) FROM enrollments WHERE batch_id=? AND status='ACTIVE'",item.get("batch_id"));
          if(working<enrolled)warning.append("\nWARNING: Lab ").append(labId).append(" has ").append(working).append(" working PCs for session ").append(item.get("session_id")).append(" (active students: ").append(enrolled).append(").");
        }
      }
      return warning.toString();});
  }
  /** Basic room readiness only: status, room capacity, WORKING computer count and enrollment. */
  public static String readiness(long sessionId) throws Exception {
    tech();
    try(Connection c=Database.open()){
      Map<String,Object> session=Database.one(c,
        "SELECT s.session_id,s.batch_id,s.status,l.lab_id,l.lab_code,l.capacity,l.status AS lab_status " +
        "FROM practical_sessions s " +
        "JOIN lab_allocations a ON a.session_id=s.session_id AND a.released_at IS NULL " +
        "JOIN laboratories l ON l.lab_id=a.lab_id WHERE s.session_id=?",sessionId);
      Database.check(session!=null,"Session not found or not assigned to a lab.");
      Database.check("SCHEDULED".equals(Database.str(session,"status")),"Only scheduled sessions can be checked.");
      long required=Database.num(c,"SELECT COUNT(*) FROM enrollments WHERE batch_id=? AND status='ACTIVE'",session.get("batch_id"));
      long working=Database.num(c,"SELECT COUNT(*) FROM computers WHERE lab_id=? AND status='WORKING'",session.get("lab_id"));
      long capacity=((Number)session.get("capacity")).longValue();
      boolean ready="ACTIVE".equals(Database.str(session,"lab_status")) && required>0 && required<=capacity && working>=required;
      return "Lab: "+Database.str(session,"lab_code")+"\nResult: "+(ready?"READY":"NOT READY")+
        "\nEnrolled Students: "+required+"\nWORKING Computers: "+working+"\nLab Capacity: "+capacity+
        "\nLab Status: "+Database.str(session,"lab_status");
    }
  }
  // OP9 - Equipment incidents
  public static void saveComputer(com.labsync.model.ComputerData form) throws Exception { saveComputer(form.id(),form.code(),form.cpuModel(),form.cpuCores(),form.ramGb(),form.storageGb(),form.operatingSystem(),form.status(),form.reason()); }
}
