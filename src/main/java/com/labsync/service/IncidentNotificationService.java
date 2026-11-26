package com.labsync.service;

import com.labsync.dao.Database;
import java.sql.*;
import java.util.*;

/** Database-backed notification summary for the currently authenticated role.
 *  Instructor tickets are visible to technicians; instructors see only their own tickets.
 *  No client-side trusted identifiers are used for permission decisions.
 */
public final class IncidentNotificationService {
  private IncidentNotificationService() {}
  public record Notice(long id,String code,String computer,String title,String reporter,
                       String severity,String status,String reportedAt){ }
  public record Feed(int unread,List<Notice> items){ }
  public static Feed read() throws Exception {
    Database.requireRole("TECHNICAL_STAFF","INSTRUCTOR");
    boolean technician="TECHNICAL_STAFF".equals(AuthService.role());
    try(Connection c=Database.open()){
      String filter=technician?
        "JOIN user_accounts u ON u.user_id=t.reported_by JOIN roles r ON r.role_id=u.role_id " +
        "WHERE r.role_code='INSTRUCTOR' AND t.status NOT IN ('CLOSED') ":
        "JOIN user_accounts u ON u.user_id=t.reported_by WHERE t.reported_by=? ";
      String sql="SELECT t.incident_id,t.incident_code,t.title,t.severity,t.status,t.reported_at,"+
        "pc.computer_code,u.full_name FROM incident_tickets t JOIN computers pc ON pc.computer_id=t.computer_id " +
        filter+"ORDER BY t.reported_at DESC,t.incident_id DESC LIMIT 10";
      List<Notice> items=new ArrayList<>();
      List<Map<String,Object>> rows=technician?Database.rows(c,sql):Database.rows(c,sql,AuthService.uid());
      for(Map<String,Object> row:rows)items.add(new Notice(Database.id(row,"incident_id"),
        Database.str(row,"incident_code"),Database.str(row,"computer_code"),Database.str(row,"title"),
        Database.str(row,"full_name"),Database.str(row,"severity"),Database.str(row,"status"),
        Database.str(row,"reported_at")));
      long count=technician?Database.num(c,
        "SELECT COUNT(*) FROM incident_tickets t JOIN user_accounts u ON u.user_id=t.reported_by " +
        "JOIN roles r ON r.role_id=u.role_id WHERE r.role_code='INSTRUCTOR' AND t.status='OPEN'"):
        Database.num(c,"SELECT COUNT(*) FROM incident_tickets WHERE reported_by=? " +
          "AND status IN ('OPEN','ASSIGNED','IN_PROGRESS')",AuthService.uid());
      return new Feed((int)Math.min(99,count),List.copyOf(items));
    }
  }
}
