package com.labsync.dao;

import java.sql.*;
import java.util.*;
/** Read-only DAO with role checks at the data access boundary (not just hidden menus). */
public final class TableDao {
  private static void authorize(String title) {
    switch(title) {
      case "User Accounts / OP10", "Report: Lab Equipment", "Report: Enrollment", "Report: Room Usage History",
           "Report: Session Usage", "Report: Incidents", "Report: Attendance" ->
        Database.requireRole("ADMINISTRATOR");
      case "My Practical Sessions", "My Attendance", "My Class Roster", "Attendance Audit",
           "Report Equipment Incident", "Reference: Computer IDs" ->
        Database.requireRole("INSTRUCTOR");
      case "Computers / OP7", "Configuration History", "Computer Placement / OP8",
           "Computer Movement History",
           "Incidents / OP9", "Incident Status History", "Maintenance Records",
           "Reference: Practical Sessions", "Reference: Laboratories", "Reference: Technical Accounts" ->
        Database.requireRole("TECHNICAL_STAFF");
      case "Guide / Home" -> Database.requireRole("ADMINISTRATOR", "TRAINING_STAFF", "INSTRUCTOR", "TECHNICAL_STAFF");
      case "Students / OP1", "Enrollments / OP1", "Technologies", "Batches / OP2",
           "Batch Weekly Shifts", "Instructors / OP3", "Instructor Skills", "Instructor Assignments",
           "Practical Sessions / OP4", "Schedule Change History", "Laboratories / OP6",
           "Lab Allocations / OP5" -> Database.requireRole("TRAINING_STAFF");
      default -> throw new SecurityException("Unknown or unauthorized data view: "+title);
    }
  }
  public List<Map<String,Object>> findAll(String title,String selectSql) throws SQLException {
    authorize(title);
    try(Connection c=Database.open()) { return Database.rows(c,selectSql); }
  }
  public List<String> columns(String title,String selectSql) throws SQLException {
    authorize(title);
    try(Connection c=Database.open();PreparedStatement p=c.prepareStatement(selectSql);ResultSet rs=p.executeQuery()) {
      ResultSetMetaData md=rs.getMetaData(); List<String> names=new ArrayList<>();
      for(int i=1;i<=md.getColumnCount();i++) names.add(md.getColumnLabel(i));
      return names;
    }
  }
}
