package com.labsync.dao;

import com.labsync.service.AuthService;
/** Central read-only SQL query definitions for all JTable-based screens. */
public final class TableQueries {
  private TableQueries(){}
  public static String get(String title){
    return switch(title){
      case "Reference: Practical Sessions" -> "SELECT session_id,batch_id,instructor_id,start_at,end_at,status FROM practical_sessions ORDER BY session_id DESC";
      case "Reference: Laboratories" -> "SELECT lab_id,lab_code,lab_name,capacity,status FROM laboratories ORDER BY lab_id";
      case "Reference: Technical Accounts" -> "SELECT u.user_id,u.username,u.full_name FROM user_accounts u JOIN roles r ON r.role_id=u.role_id WHERE r.role_code='TECHNICAL_STAFF' AND u.is_active=1 ORDER BY u.user_id";
      case "Reference: Computer IDs" -> "SELECT computer_id,computer_code,lab_id,status FROM computers ORDER BY computer_id";
      case "Guide / Home" -> "SELECT role_code AS Available_Roles,role_name AS Role FROM roles ORDER BY role_id";
      case "User Accounts / OP10" -> "SELECT u.user_id,u.username,u.full_name,u.email,r.role_code,u.is_active FROM user_accounts u JOIN roles r ON r.role_id=u.role_id ORDER BY user_id";
      case "My Practical Sessions" -> "SELECT s.session_id,s.batch_id,b.batch_code,s.start_at,s.end_at,s.status FROM practical_sessions s JOIN batches b ON b.batch_id=s.batch_id JOIN instructors i ON i.instructor_id=s.instructor_id WHERE i.user_id="+AuthService.uid()+" ORDER BY s.start_at DESC";
      case "My Attendance" -> "SELECT a.session_id,a.student_id,s.student_code,s.full_name,a.attendance_status,a.updated_at FROM attendance a JOIN students s ON s.student_id=a.student_id JOIN practical_sessions p ON p.session_id=a.session_id JOIN instructors i ON i.instructor_id=p.instructor_id WHERE i.user_id="+AuthService.uid()+" ORDER BY a.session_id DESC,s.student_code";
      case "My Class Roster" -> "SELECT p.session_id,s.student_id,s.student_code,s.full_name,e.status FROM practical_sessions p JOIN instructors i ON i.instructor_id=p.instructor_id JOIN enrollments e ON e.batch_id=p.batch_id JOIN students s ON s.student_id=e.student_id WHERE i.user_id="+AuthService.uid()+" AND e.status='ACTIVE' ORDER BY p.session_id DESC,s.student_id";
      case "Attendance Audit" -> "SELECT h.attendance_change_id,h.session_id,h.student_id,h.old_status,h.new_status,h.action_type,h.change_reason,h.changed_at FROM attendance_change_history h JOIN practical_sessions p ON p.session_id=h.session_id JOIN instructors i ON i.instructor_id=p.instructor_id WHERE i.user_id="+AuthService.uid()+" ORDER BY h.attendance_change_id DESC";
      case "Computers / OP7" -> "SELECT c.computer_id,c.computer_code,c.lab_id,l.lab_code,c.cpu_model,c.cpu_cores,c.ram_gb,c.storage_gb,c.os_name,c.status,CASE WHEN c.lab_id IS NOT NULL THEN 'Locked: assigned lab' WHEN EXISTS(SELECT 1 FROM computer_room_history h WHERE h.computer_id=c.computer_id) THEN 'Locked: movement history' WHEN EXISTS(SELECT 1 FROM incident_tickets t WHERE t.computer_id=c.computer_id) THEN 'Locked: incident history' WHEN (SELECT COUNT(*) FROM computer_configuration_history h WHERE h.computer_id=c.computer_id)>1 THEN 'Locked: specification history' ELSE 'Editable' END AS edit_state FROM computers c LEFT JOIN laboratories l ON l.lab_id=c.lab_id ORDER BY c.computer_id DESC";
      case "Configuration History" -> "SELECT history_id,computer_id,change_reason,changed_by,changed_at,old_configuration,new_configuration FROM computer_configuration_history ORDER BY history_id DESC";
      case "Computer Placement / OP8" -> "SELECT c.computer_id,c.computer_code,c.lab_id,l.lab_code,c.status,CASE WHEN EXISTS(SELECT 1 FROM incident_tickets t WHERE t.computer_id=c.computer_id AND t.status NOT IN ('RESOLVED','CLOSED')) THEN 'Locked: open incident' WHEN EXISTS(SELECT 1 FROM lab_allocations a JOIN practical_sessions s ON s.session_id=a.session_id WHERE a.lab_id=c.lab_id AND a.released_at IS NULL AND s.status='SCHEDULED' AND s.start_at<=NOW() AND s.end_at>NOW()) THEN 'Locked: live session' ELSE 'Editable' END AS edit_state FROM computers c LEFT JOIN laboratories l ON l.lab_id=c.lab_id ORDER BY c.computer_id";
      case "Computer Movement History" -> "SELECT movement_id,computer_id,old_lab_id,new_lab_id,moved_by,moved_at,reason FROM computer_room_history ORDER BY movement_id DESC";
      case "Report Equipment Incident" -> "SELECT t.incident_id,t.incident_code,c.computer_code,c.status AS computer_status,t.computer_id,t.title,t.severity,t.status,t.reported_at,t.description,t.resolution_summary,CASE WHEN t.image_data IS NULL THEN 'No' ELSE 'Yes' END AS has_image " +
        "FROM incident_tickets t JOIN computers c ON c.computer_id=t.computer_id WHERE t.reported_by=" + AuthService.uid() + " ORDER BY t.incident_id DESC";
      case "Incidents / OP9" -> "SELECT t.incident_id,t.incident_code,c.computer_code,c.status AS computer_status,t.computer_id,t.title,t.severity,t.status,t.assigned_technician_id,t.resolution_summary,t.description,t.reported_at,CASE WHEN t.image_data IS NULL THEN 'No' ELSE 'Yes' END AS has_image,CASE WHEN t.status<>'OPEN' OR t.assigned_technician_id IS NOT NULL THEN 'Locked: processing history' WHEN NOT EXISTS(SELECT 1 FROM user_accounts u JOIN roles r ON r.role_id=u.role_id WHERE u.user_id=t.reported_by AND r.role_code='TECHNICAL_STAFF') THEN 'Locked: instructor report' WHEN EXISTS(SELECT 1 FROM maintenance_logs m WHERE m.incident_id=t.incident_id) THEN 'Locked: repair history' WHEN (SELECT COUNT(*) FROM incident_status_history h WHERE h.incident_id=t.incident_id)<>1 THEN 'Locked: status history' ELSE 'Editable' END AS edit_state " +
        "FROM incident_tickets t JOIN computers c ON c.computer_id=t.computer_id ORDER BY t.incident_id DESC";
      case "Incident Status History" -> "SELECT incident_status_history_id,incident_id,old_status,new_status,changed_by,change_reason,changed_at FROM incident_status_history ORDER BY incident_status_history_id DESC";
      case "Maintenance Records" -> "SELECT maintenance_id,incident_id,technician_id,action_taken,result_notes,computer_status_after,performed_at FROM maintenance_logs ORDER BY maintenance_id DESC";
      case "Practical Sessions / OP4" -> "SELECT s.session_id,b.batch_code,s.batch_id,i.full_name,s.instructor_id,s.start_at,s.end_at,s.status,CASE WHEN s.status<>'SCHEDULED' THEN 'Locked: closed' WHEN s.start_at<=NOW() THEN 'Locked: started' WHEN EXISTS(SELECT 1 FROM attendance a WHERE a.session_id=s.session_id) THEN 'Locked: attendance' WHEN EXISTS(SELECT 1 FROM lab_allocations a WHERE a.session_id=s.session_id) THEN 'Locked: room history' ELSE 'Editable' END AS edit_state,CASE WHEN s.status<>'SCHEDULED' THEN 'Locked: closed' WHEN s.end_at>NOW() THEN 'Waiting: session not ended' WHEN NOT EXISTS(SELECT 1 FROM lab_allocations a WHERE a.session_id=s.session_id AND a.released_at IS NULL) THEN 'Waiting: room required' WHEN NOT EXISTS(SELECT 1 FROM enrollments e WHERE e.batch_id=s.batch_id AND e.status='ACTIVE') THEN 'Waiting: no students' WHEN EXISTS(SELECT 1 FROM enrollments e WHERE e.batch_id=s.batch_id AND e.status='ACTIVE' AND NOT EXISTS(SELECT 1 FROM attendance a WHERE a.session_id=s.session_id AND a.student_id=e.student_id)) THEN 'Waiting: attendance missing' ELSE 'Ready to complete' END AS completion_state,(SELECT COUNT(*) FROM enrollments e WHERE e.batch_id=s.batch_id AND e.status='ACTIVE') AS active_students,(SELECT COUNT(*) FROM enrollments e WHERE e.batch_id=s.batch_id AND e.status='ACTIVE' AND EXISTS(SELECT 1 FROM attendance a WHERE a.session_id=s.session_id AND a.student_id=e.student_id)) AS attendance_recorded FROM practical_sessions s JOIN batches b ON b.batch_id=s.batch_id JOIN instructors i ON i.instructor_id=s.instructor_id ORDER BY s.start_at DESC";
      case "Schedule Change History" -> "SELECT change_id,session_id,old_start_at,new_start_at,old_instructor_id,new_instructor_id,old_status,new_status,reason,changed_at FROM schedule_change_history ORDER BY change_id DESC";
      case "Laboratories / OP6" -> "SELECT l.lab_id,l.lab_code,l.lab_name,l.location,l.capacity,l.status,CASE WHEN EXISTS(SELECT 1 FROM lab_allocations a WHERE a.lab_id=l.lab_id) THEN 'Locked: room history' WHEN EXISTS(SELECT 1 FROM computers c WHERE c.lab_id=l.lab_id) THEN 'Locked: computers' WHEN EXISTS(SELECT 1 FROM computer_room_history h WHERE h.old_lab_id=l.lab_id OR h.new_lab_id=l.lab_id) THEN 'Locked: movement history' ELSE 'Editable' END AS edit_state FROM laboratories l ORDER BY l.lab_id";
      case "Lab Allocations / OP5" -> "SELECT a.allocation_id,b.batch_code,a.session_id,l.lab_code,a.lab_id,s.start_at,s.end_at," +
        " CASE WHEN a.released_at IS NULL THEN 'ACTIVE' ELSE 'RELEASED' END AS allocation_status," +
        " CASE WHEN a.released_at IS NOT NULL THEN 'Locked: released' WHEN s.status<>'SCHEDULED' THEN 'Locked: closed' WHEN s.start_at<=NOW() THEN 'Locked: started' WHEN EXISTS(SELECT 1 FROM attendance att WHERE att.session_id=s.session_id) THEN 'Locked: attendance' ELSE 'Editable' END AS edit_state, a.allocated_at,a.released_at,a.note FROM lab_allocations a " +
        " JOIN laboratories l ON l.lab_id=a.lab_id JOIN practical_sessions s ON s.session_id=a.session_id " +
        " JOIN batches b ON b.batch_id=s.batch_id ORDER BY a.allocation_id DESC";
      case "Students / OP1" -> "SELECT student_id,student_code,full_name,national_id,email,phone,date_of_birth FROM students ORDER BY student_id DESC";
      case "Enrollments / OP1" -> "SELECT e.enrollment_id,s.student_code,s.full_name,b.batch_code,e.status,e.enrolled_at,e.cancelled_at FROM enrollments e JOIN students s ON s.student_id=e.student_id JOIN batches b ON b.batch_id=e.batch_id ORDER BY e.enrollment_id DESC";
      case "Technologies" -> "SELECT t.technology_id,t.technology_code,t.technology_name,t.description,t.is_active,"+TrainingLocks.TECHNOLOGY_STATE+" AS edit_state FROM training_technologies t ORDER BY t.technology_id";
      case "Batches / OP2" -> "SELECT b.batch_id,b.batch_code,t.technology_name,b.technology_id,b.track_type,b.start_date,b.end_date,b.max_students,b.status,"+TrainingLocks.BATCH_STATE+" AS edit_state FROM batches b JOIN training_technologies t ON t.technology_id=b.technology_id ORDER BY b.batch_id DESC";
      case "Batch Weekly Shifts" -> "SELECT w.weekly_schedule_id,b.batch_code,w.batch_id,w.weekday,w.start_time,w.end_time,b.start_date AS class_start_date,b.end_date AS class_end_date,"+TrainingLocks.WEEKLY_STATE+" AS edit_state FROM batch_weekly_schedules w JOIN batches b ON b.batch_id=w.batch_id ORDER BY w.weekly_schedule_id DESC";
      case "Instructors / OP3" -> "SELECT instructor_id,instructor_code,full_name,email,phone,status,user_id FROM instructors ORDER BY instructor_id DESC";
      case "Instructor Skills" -> "SELECT i.instructor_id,i.full_name,t.technology_id,t.technology_name FROM instructor_skills s JOIN instructors i ON i.instructor_id=s.instructor_id JOIN training_technologies t ON t.technology_id=s.technology_id ORDER BY i.instructor_id";
      case "Instructor Assignments" -> "SELECT a.assignment_id,b.batch_code,a.batch_id,i.full_name,a.instructor_id,a.assigned_at,b.end_date AS expected_end_date,a.ended_at,CASE WHEN a.ended_at IS NOT NULL THEN 'Ended' WHEN b.status='IN_PROGRESS' OR EXISTS(SELECT 1 FROM practical_sessions s WHERE s.batch_id=b.batch_id AND s.status<>'CANCELLED' AND s.start_at<=NOW()) THEN 'Teaching' ELSE 'Assigned' END AS assignment_state FROM instructor_assignments a JOIN batches b ON b.batch_id=a.batch_id JOIN instructors i ON i.instructor_id=a.instructor_id ORDER BY a.assignment_id DESC";
      default -> throw new IllegalArgumentException("No registered table query: "+title);
    };
  }
  /** Administrator-only read-only reports. Each column comes from the bundled database schema. */
  public static String[][] reports(){
    return new String[][] {
      {"Report: Enrollment", "SELECT v.batch_id,v.batch_code,t.technology_name,v.track_type,b.start_date,b.end_date," +
        " v.status,v.max_students,v.active_students,v.remaining_seats," +
        " (SELECT COUNT(*) FROM enrollments e WHERE e.batch_id=v.batch_id AND e.status='CANCELLED') AS cancelled_enrollments" +
        " FROM v_batch_enrollment v JOIN batches b ON b.batch_id=v.batch_id" +
        " JOIN training_technologies t ON t.technology_id=b.technology_id ORDER BY v.batch_id DESC"},
      {"Report: Lab Equipment", "SELECT v.lab_id,v.lab_code,v.lab_name,v.capacity,v.status," +
        " v.total_computers,v.working_computers,v.faulty_computers,v.maintenance_computers" +
        " FROM v_lab_computer_status v UNION ALL " +
        " SELECT NULL AS lab_id,'UNASSIGNED' AS lab_code,'Computers Not Assigned to Any Lab' AS lab_name," +
        " 0 AS capacity,'UNASSIGNED' AS status,COUNT(*) AS total_computers," +
        " COALESCE(SUM(c.status='WORKING'),0) AS working_computers," +
        " COALESCE(SUM(c.status='FAULTY'),0) AS faulty_computers," +
        " COALESCE(SUM(c.status='UNDER_MAINTENANCE'),0) AS maintenance_computers" +
        " FROM computers c WHERE c.lab_id IS NULL HAVING total_computers > 0 ORDER BY lab_code"},
      {"Report: Room Usage History", "SELECT a.allocation_id,b.batch_code,l.lab_code," +
        " s.session_id,s.start_at,s.end_at,s.status AS session_status," +
        " CASE WHEN a.released_at IS NULL THEN 'ACTIVE' ELSE 'RELEASED' END AS allocation_status," +
        " a.allocated_at,a.released_at,a.note FROM lab_allocations a" +
        " JOIN laboratories l ON l.lab_id=a.lab_id" +
        " JOIN practical_sessions s ON s.session_id=a.session_id" +
        " JOIN batches b ON b.batch_id=s.batch_id ORDER BY s.start_at DESC,a.allocation_id DESC"},
      {"Report: Session Usage", "SELECT s.session_id,b.batch_code,i.full_name AS instructor_name," +
        " s.start_at,s.end_at,s.status AS session_status," +
        " (SELECT l.lab_code FROM lab_allocations a JOIN laboratories l ON l.lab_id=a.lab_id" +
        " WHERE a.session_id=s.session_id AND a.released_at IS NULL ORDER BY a.allocation_id DESC LIMIT 1) AS lab_code" +
        " FROM practical_sessions s JOIN batches b ON b.batch_id=s.batch_id" +
        " JOIN instructors i ON i.instructor_id=s.instructor_id ORDER BY s.start_at DESC"},
      {"Report: Incidents", "SELECT t.incident_id,t.incident_code,c.computer_code,c.status AS computer_status," +
        " COALESCE(l.lab_code,'Unassigned') AS lab_code,t.title,t.severity,t.status," +
        " t.reported_at,t.resolved_at,t.closed_at,u.full_name AS technician_name" +
        " FROM incident_tickets t JOIN computers c ON c.computer_id=t.computer_id" +
        " LEFT JOIN laboratories l ON l.lab_id=c.lab_id" +
        " LEFT JOIN user_accounts u ON u.user_id=t.assigned_technician_id" +
        " ORDER BY t.reported_at DESC,t.incident_id DESC"},
      {"Report: Attendance", "SELECT a.session_id,b.batch_code,s.student_code," +
        " s.full_name AS student_name,a.attendance_status,a.recorded_at,a.updated_at," +
        " i.full_name AS instructor_name FROM attendance a" +
        " JOIN students s ON s.student_id=a.student_id" +
        " JOIN practical_sessions p ON p.session_id=a.session_id" +
        " JOIN batches b ON b.batch_id=p.batch_id" +
        " JOIN instructors i ON i.instructor_id=p.instructor_id" +
        " ORDER BY a.recorded_at DESC,a.session_id DESC,s.student_code"}
    };
  }
}
