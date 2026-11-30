package com.labsync.service;

import com.labsync.dao.Database;
import com.labsync.service.AuthService;
import java.sql.*;
import java.time.*;
import java.util.*;

/** Domain service. Transactions and validations are kept out of JavaFX views. */
public final class IncidentService extends BusinessRules {
  public static void reportIncident(long computer,String code,String title,String description,String severity)throws Exception{
    reportIncident(computer,code,title,description,severity,null);
  }
  public static void reportIncident(long computer,String code,String title,String description,String severity,byte[] image)throws Exception{
    tech();IncidentImage.validate(image);String normalized=EquipmentValidation.ticket(code);EquipmentValidation.incident(title,description);DomainChecks.requireNonblank(code,"Incident code");DomainChecks.requireNonblank(title,"Incident title");DomainChecks.requireNonblank(description,"Incident description");
    Database.check(Set.of("LOW","MEDIUM","HIGH","CRITICAL").contains(severity),"Invalid incident severity.");
    Database.tx(c->{
      Map<String,Object> machine=Database.one(c,"SELECT status FROM computers WHERE computer_id=? FOR UPDATE",computer);
      Database.check(machine!=null,"Computer not found.");
      String originalStatus=Database.str(machine,"status");
      Database.check(Database.num(c,"SELECT COUNT(*) FROM incident_tickets WHERE incident_code=?",normalized)==0,"Ticket code already exists.");
      Database.check(Database.num(c,"SELECT COUNT(*) FROM incident_tickets WHERE computer_id=? AND status NOT IN ('RESOLVED','CLOSED') AND LOWER(TRIM(title))=LOWER(TRIM(?))",computer,title)==0,"An unresolved incident with the same title already exists for this computer.");
      long id=Database.insert(c,"INSERT INTO incident_tickets(incident_code,computer_id,reported_by,severity,title,description,image_data) VALUES(?,?,?,?,?,?,?)",normalized,computer,AuthService.uid(),severity,title,description,image);
      Database.run(c,"INSERT INTO incident_status_history(incident_id,new_status,changed_by,change_reason) VALUES(?,'OPEN',?,?)",id,AuthService.uid(),
          "Technical incident report; previous computer status: "+originalStatus);
      // Severity describes priority, not whether a malfunctioning computer is usable.
      // Never downgrade a machine that is already under active maintenance.
      Database.run(c,"UPDATE computers SET status='FAULTY' WHERE computer_id=? AND status='WORKING'",computer);
      return null;});
  }
  /** A teacher can report only a computer located in the room of their LIVE assigned session.
   *  Uses the incident ticket and history tables; evidence is stored with the ticket.
   */
  public record TeachingSession(long id, String batch, String lab, long labId,
                                LocalDateTime start, LocalDateTime end) {
    @Override public String toString() {
      return batch+" · "+lab+" · "+start.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM HH:mm"))+
        "–"+end.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"));
    }
  }
  public record RoomComputer(long id, String code, String status) {
    @Override public String toString(){return code+" · "+(status.equals("WORKING")?"Active":status);}
  }
  public static List<TeachingSession> ongoingTeachingSessions() throws Exception {
    instructor();
    try(Connection c=Database.open()){
      List<TeachingSession> out=new ArrayList<>();
      for(Map<String,Object> row:Database.rows(c,
        "SELECT s.session_id,b.batch_code,l.lab_code,l.lab_id,s.start_at,s.end_at " +
        "FROM practical_sessions s JOIN batches b ON b.batch_id=s.batch_id " +
        "JOIN instructors i ON i.instructor_id=s.instructor_id " +
        "JOIN lab_allocations a ON a.session_id=s.session_id AND a.released_at IS NULL " +
        "JOIN laboratories l ON l.lab_id=a.lab_id " +
        "WHERE i.user_id=? AND s.status='SCHEDULED' AND s.start_at<=NOW() AND s.end_at>NOW() " +
        "AND l.status='ACTIVE' ORDER BY s.start_at,s.session_id", AuthService.uid())){
        out.add(new TeachingSession(Database.id(row,"session_id"),Database.str(row,"batch_code"),
          Database.str(row,"lab_code"),Database.id(row,"lab_id"),
          timestamp(row.get("start_at")),timestamp(row.get("end_at"))));
      }
      return List.copyOf(out);
    }
  }
  public static List<RoomComputer> sessionComputers(long sessionId) throws Exception {
    instructor();
    try(Connection c=Database.open()){
      List<RoomComputer> out=new ArrayList<>();
      for(Map<String,Object> row:Database.rows(c,
        "SELECT pc.computer_id,pc.computer_code,pc.status FROM practical_sessions s " +
        "JOIN instructors i ON i.instructor_id=s.instructor_id " +
        "JOIN lab_allocations a ON a.session_id=s.session_id AND a.released_at IS NULL " +
        "JOIN laboratories l ON l.lab_id=a.lab_id " +
        "JOIN computers pc ON pc.lab_id=l.lab_id " +
        "WHERE s.session_id=? AND i.user_id=? AND s.status='SCHEDULED' " +
        "AND s.start_at<=NOW() AND s.end_at>NOW() AND l.status='ACTIVE' " +
        "ORDER BY pc.computer_code",sessionId,AuthService.uid())){
        out.add(new RoomComputer(Database.id(row,"computer_id"),Database.str(row,"computer_code"),
          Database.str(row,"status")));
      }
      return List.copyOf(out);
    }
  }
  private static LocalDateTime timestamp(Object raw){
    if(raw instanceof Timestamp t)return t.toLocalDateTime();
    if(raw instanceof LocalDateTime t)return t;
    return LocalDateTime.parse(raw.toString().replace(' ','T'));
  }
  public static String reportTeachingIncident(long sessionId,long computerId,String title,
                                              String description,String severity)throws Exception{
    return reportTeachingIncident(sessionId,computerId,title,description,severity,null);
  }
  public static String reportTeachingIncident(long sessionId,long computerId,String title,String description,String severity,byte[] image)throws Exception{
    instructor();IncidentImage.validate(image);
    DomainChecks.requireNonblank(title,"Incident Title");
    DomainChecks.requireNonblank(description,"Incident Description");
    Database.check(title.trim().length()<=180,"Title must be 180 characters or fewer.");
    Database.check(description.trim().length()<=1800,"Description must be 1800 characters or fewer.");
    Database.check(Set.of("LOW","MEDIUM","HIGH","CRITICAL").contains(severity),"Invalid incident severity.");
    return Database.tx(c->{
      Map<String,Object> assigned=Database.one(c,
        "SELECT b.batch_code,l.lab_code,pc.computer_code FROM practical_sessions s " +
        "JOIN batches b ON b.batch_id=s.batch_id " +
        "JOIN instructors i ON i.instructor_id=s.instructor_id " +
        "JOIN lab_allocations a ON a.session_id=s.session_id AND a.released_at IS NULL " +
        "JOIN laboratories l ON l.lab_id=a.lab_id " +
        "JOIN computers pc ON pc.lab_id=l.lab_id " +
        "WHERE s.session_id=? AND pc.computer_id=? AND i.user_id=? " +
        "AND s.status='SCHEDULED' AND s.start_at<=NOW() AND s.end_at>NOW() " +
        "AND l.status='ACTIVE' FOR UPDATE",sessionId,computerId,AuthService.uid());
      Database.check(assigned!=null,"You can only report computers in the lab assigned to an ongoing session you teach.");
      Database.check(Database.num(c,"SELECT COUNT(*) FROM incident_tickets WHERE computer_id=? " +
        "AND status NOT IN ('RESOLVED','CLOSED')",computerId)==0,
        "This computer already has an unresolved incident ticket. Follow the existing ticket instead of filing a duplicate.");
      String code="GV-"+LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyMMddHHmmss"))+
        "-"+UUID.randomUUID().toString().substring(0,8).toUpperCase(Locale.ROOT);
      String context="TEACHING SESSION #"+sessionId+" | Class "+Database.str(assigned,"batch_code")+
        " | Lab "+Database.str(assigned,"lab_code")+" | Computer "+Database.str(assigned,"computer_code")+"\n";
      long incident=Database.insert(c,
        "INSERT INTO incident_tickets(incident_code,computer_id,reported_by,severity,title,description,image_data) " +
        "VALUES(?,?,?,?,?,?,?)",code,computerId,AuthService.uid(),severity,title.trim(),context+description.trim(),image);
      Database.run(c,"INSERT INTO incident_status_history(incident_id,new_status,changed_by,change_reason) " +
        "VALUES(?,'OPEN',?,?)",incident,AuthService.uid(),"Instructor reported a faulty computer during session #"+sessionId);
      Database.run(c,"UPDATE computers SET status='FAULTY' WHERE computer_id=? AND status='WORKING'",computerId);
      return code;
    });
  }

  /** A teacher may correct the content of their own report before a technician accepts it.
   *  The session/room/computer context is immutable, as are reported_by and computer_id.
   *  An audit entry retains the fact that the OPEN ticket was corrected.
   */
  public static void correctOwnTeachingIncident(long incident,String title,String details,String severity)throws Exception{
    correctOwnTeachingIncident(incident,title,details,severity,null,false);
  }
  public static void correctOwnTeachingIncident(long incident,String title,String details,String severity,byte[] image,boolean imageChanged)throws Exception{
    if(imageChanged)IncidentImage.validate(image);
    instructor();
    DomainChecks.requireNonblank(title,"Incident Title");
    DomainChecks.requireNonblank(details,"Incident Description");
    Database.check(title.length()<=180 && details.length()<=1800,"Ticket content exceeds the permitted length.");
    Database.check(Set.of("LOW","MEDIUM","HIGH","CRITICAL").contains(severity),"Invalid incident severity.");
    Database.tx(c->{
      Map<String,Object> ticket=Database.one(c,"SELECT * FROM incident_tickets WHERE incident_id=? FOR UPDATE",incident);
      Database.check(ticket!=null && Database.id(ticket,"reported_by")==AuthService.uid() &&
          Database.str(ticket,"incident_code").startsWith("GV-") &&
          "OPEN".equals(Database.str(ticket,"status")) && ticket.get("assigned_technician_id")==null,
          "You may edit only your own ticket before technical staff accept it.");
      String existing=Database.str(ticket,"description");
      int separator=existing.indexOf('\n');
      Database.check(separator>=0 && existing.startsWith("TEACHING SESSION #"),"Could not verify the teaching session associated with this ticket.");
      String preserved=existing.substring(0,separator+1);
      Database.run(c,"UPDATE incident_tickets SET title=?,description=?,severity=? WHERE incident_id=?",
          title.trim(),preserved+details.trim(),severity,incident);
      if(imageChanged)Database.run(c,"UPDATE incident_tickets SET image_data=? WHERE incident_id=?",image,incident);
      Database.run(c,"INSERT INTO incident_status_history(incident_id,old_status,new_status,changed_by,change_reason) VALUES(?,'OPEN','OPEN',?,?)",
          incident,AuthService.uid(),"Instructor updated ticket before acceptance");
      return null;
    });
  }

  /** Correction is allowed for a newly reported technician ticket, never a live teacher report. */
  public static void editUnassignedIncident(long incident,String title,String description,String severity)throws Exception{
    editUnassignedIncident(incident,title,description,severity,null,false);
  }
  public static void editUnassignedIncident(long incident,String title,String description,String severity,byte[] image,boolean imageChanged)throws Exception{
    if(imageChanged)IncidentImage.validate(image);
    tech();EquipmentValidation.incident(title,description);DomainChecks.requireNonblank(title,"Incident Title");DomainChecks.requireNonblank(description,"Incident Description");
    Database.check(Set.of("LOW","MEDIUM","HIGH","CRITICAL").contains(severity),"Invalid incident severity.");
    Database.tx(c->{
      Map<String,Object> ticket=Database.one(c,"SELECT * FROM incident_tickets WHERE incident_id=? FOR UPDATE",incident);
      Database.check(ticket!=null && "OPEN".equals(Database.str(ticket,"status")) && ticket.get("assigned_technician_id")==null,
        "Only open and unassigned tickets can be edited.");
      Database.check(Database.num(c,"SELECT COUNT(*) FROM user_accounts u JOIN roles r ON r.role_id=u.role_id WHERE u.user_id=? AND r.role_code='TECHNICAL_STAFF'",ticket.get("reported_by"))==1,
        "Tickets reported by instructors must retain the original information; technicians should update them through status transitions.");
      Database.check(Database.num(c,"SELECT COUNT(*) FROM maintenance_logs WHERE incident_id=?",incident)==0 && Database.num(c,"SELECT COUNT(*) FROM incident_status_history WHERE incident_id=? AND (old_status IS NULL AND new_status='OPEN')",incident)==1 && Database.num(c,"SELECT COUNT(*) FROM incident_status_history WHERE incident_id=? AND new_status<>'OPEN'",incident)==0,"Ticket has processing history and cannot be edited.");
      Database.run(c,"UPDATE incident_tickets SET title=?,description=?,severity=? WHERE incident_id=?",title,description,severity,incident);
      if(imageChanged)Database.run(c,"UPDATE incident_tickets SET image_data=? WHERE incident_id=?",image,incident);
      Database.run(c,"UPDATE computers SET status='FAULTY' WHERE computer_id=? AND status='WORKING'",ticket.get("computer_id"));
      return null;
    });
  }
  /** Remove ONLY an untouched mistaken technician ticket; never destroy a teaching incident or repair history. */
  public static void deleteMistakenIncident(long incident)throws Exception{
    tech();Database.tx(c->{
      Map<String,Object> ticket=Database.one(c,"SELECT * FROM incident_tickets WHERE incident_id=? FOR UPDATE",incident);
      Database.check(ticket!=null && "OPEN".equals(Database.str(ticket,"status")) && ticket.get("assigned_technician_id")==null,
        "Accepted, in-progress, or closed tickets cannot be deleted.");
      Database.check(Database.num(c,"SELECT COUNT(*) FROM user_accounts u JOIN roles r ON r.role_id=u.role_id WHERE u.user_id=? AND r.role_code='TECHNICAL_STAFF'",ticket.get("reported_by"))==1,
        "Instructor-submitted tickets must be preserved and cannot be deleted.");
      Database.check(Database.num(c,"SELECT COUNT(*) FROM maintenance_logs WHERE incident_id=?",incident)==0,
        "This ticket has maintenance records and cannot be deleted.");
      var changes=Database.rows(c,"SELECT new_status,old_status,change_reason FROM incident_status_history WHERE incident_id=? FOR UPDATE",incident);
      Database.check(changes.size()==1 && "OPEN".equals(Database.str(changes.get(0),"new_status")) && changes.get(0).get("old_status")==null,
        "This ticket has processing history and cannot be deleted.");
      boolean wasWorking=Database.str(changes.get(0),"change_reason").endsWith("previous status: WORKING");
      Database.run(c,"DELETE FROM incident_status_history WHERE incident_id=?",incident);
      Database.check(Database.run(c,"DELETE FROM incident_tickets WHERE incident_id=?",incident)==1,"Cannot delete ticket.");
      // A genuinely mistaken report can restore the machine only when this ticket
      // changed a WORKING machine to FAULTY and no other active incident remains.
      if(wasWorking && Database.num(c,"SELECT COUNT(*) FROM incident_tickets WHERE computer_id=? " +
          "AND status NOT IN ('RESOLVED','CLOSED')",ticket.get("computer_id"))==0)
        Database.run(c,"UPDATE computers SET status='WORKING' WHERE computer_id=? AND status='FAULTY'",ticket.get("computer_id"));
      return null;
    });
  }

  public static void processIncident(long iid,String next,Long technician,String resolution,String action,String reason)throws Exception{
    tech();EquipmentValidation.text(reason,"Incident change reason",3,255);DomainChecks.requireNonblank(reason,"Incident change reason");
    Database.tx(c->{Map<String,Object> t=Database.one(c,"SELECT * FROM incident_tickets WHERE incident_id=? FOR UPDATE",iid);Database.check(t!=null,"Incident not found.");
      String prev=Database.str(t,"status");String expected=switch(prev){case "OPEN"->"ASSIGNED";case "ASSIGNED"->"IN_PROGRESS";case "IN_PROGRESS"->"RESOLVED";case "RESOLVED"->"CLOSED";default->"NONE";};
      Database.check(expected.equals(next),"Invalid incident status change. Expected: "+expected);
      Long techId=technician!=null?technician:(t.get("assigned_technician_id")==null?null:Database.id(t,"assigned_technician_id"));
      if(techId!=null)Database.check(Database.num(c,"SELECT COUNT(*) FROM user_accounts u JOIN roles r ON r.role_id=u.role_id WHERE u.user_id=? AND u.is_active=1 AND r.role_code='TECHNICAL_STAFF'",techId)>0,"Assignee must be an active Technical Staff account.");
      if(next.equals("ASSIGNED"))Database.check(techId!=null,"A technician is required.");
      if(next.equals("RESOLVED")){EquipmentValidation.text(resolution,"Test results",5,1800);EquipmentValidation.text(action,"Repair action",5,1800);}
      if(next.equals("CLOSED"))Database.check(!Database.str(t,"resolution_summary").isBlank(),"Cannot close without resolution.");
      if(next.equals("IN_PROGRESS")||next.equals("RESOLVED")||next.equals("CLOSED"))
        Database.check(techId!=null,"A responsible technician must be assigned.");
      Database.run(c,"UPDATE incident_tickets SET status=?,assigned_technician_id=?,resolution_summary=CASE WHEN COALESCE(?,'')='' THEN resolution_summary ELSE ? END,resolved_at=CASE WHEN ?='RESOLVED' THEN NOW() ELSE resolved_at END,closed_at=CASE WHEN ?='CLOSED' THEN NOW() ELSE closed_at END WHERE incident_id=?",next,techId,resolution,resolution,next,next,iid);
      Database.run(c,"INSERT INTO incident_status_history(incident_id,old_status,new_status,changed_by,change_reason) VALUES(?,?,?,?,?)",iid,prev,next,AuthService.uid(),reason);
      if(next.equals("ASSIGNED")){
        // Also correct legacy MEDIUM/LOW tickets whose machines were left WORKING.
        Database.run(c,"UPDATE computers SET status='FAULTY' WHERE computer_id=? AND status='WORKING'",t.get("computer_id"));
      }
      if(next.equals("IN_PROGRESS"))
        Database.run(c,"UPDATE computers SET status='UNDER_MAINTENANCE' WHERE computer_id=?",t.get("computer_id"));
      if(next.equals("RESOLVED")) {
        long otherActive=Database.num(c,"SELECT COUNT(*) FROM incident_tickets WHERE computer_id=? " +
          "AND incident_id<>? AND status NOT IN ('RESOLVED','CLOSED')",t.get("computer_id"),iid);
        long otherRepairs=Database.num(c,"SELECT COUNT(*) FROM incident_tickets WHERE computer_id=? " +
          "AND incident_id<>? AND status='IN_PROGRESS'",t.get("computer_id"),iid);
        String machineStatus=otherRepairs>0?"UNDER_MAINTENANCE":otherActive>0?"FAULTY":"WORKING";
        Database.run(c,"INSERT INTO maintenance_logs(incident_id,technician_id,action_taken,result_notes,computer_status_after) VALUES(?,?,?,?,?)",
          iid,AuthService.uid(),action,resolution,machineStatus);
        Database.run(c,"UPDATE computers SET status=? WHERE computer_id=?",machineStatus,t.get("computer_id"));
      }
      return null;});
  }
  /** Load one image on demand; instructors can only access their own reports. */
  public static byte[] incidentImage(long incident)throws Exception{
    technicianOrInstructor();
    boolean own="INSTRUCTOR".equals(AuthService.role());
    try(Connection c=Database.open(); PreparedStatement ps=c.prepareStatement(
      "SELECT image_data FROM incident_tickets WHERE incident_id=?"+(own?" AND reported_by=?":""))){
      ps.setLong(1,incident);if(own)ps.setLong(2,AuthService.uid());
      try(ResultSet rs=ps.executeQuery()){
        Database.check(rs.next(),"Incident not found or access denied.");return rs.getBytes(1);
      }
    }
  }
  // Attendance under training module
}
