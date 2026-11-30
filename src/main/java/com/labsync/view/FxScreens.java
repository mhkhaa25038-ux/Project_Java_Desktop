package com.labsync.view;

import com.labsync.controller.*;
import com.labsync.service.SafeDeleteService;
import com.labsync.service.BatchService;
import com.labsync.dao.TableQueries;
import com.labsync.report.ExcelReportExporter;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import javafx.stage.FileChooser;
import static com.labsync.view.FxDialogs.*;

/** Controller-backed JavaFX screens for the agreed business operations and support catalogs. */
public final class FxScreens {
  private FxScreens(){}
  private static long id(String s){return Long.parseLong(s.trim());}
  private static int num(String s){return Integer.parseInt(s.trim());}
  private static double real(String s){return Double.parseDouble(s.trim());}
  private static Long maybe(String s){return s==null||s.isBlank()?null:id(s);}
  private static boolean yes(String s){return Set.of("1","true","yes").contains(s.toLowerCase(Locale.ROOT));}
  private static String date(String s){return s==null?"":s.length()>=10?s.substring(0,10):s;}
  private static String dateTime(String s){return s==null?"":s.replace(' ','T').replaceAll("\\.0$","").replaceAll(":00$", "");}
  private static String[] f(String title,String[] labels,String... defaults){return FxDialogs.form(title,labels,defaults);}

  public static void training(FxWorkbench w){
    TrainingController c=new TrainingController();
    FxModule students=w.mod("Training / Students & Training","Students / OP1");
    String[] studentFields={"Student code","Full name","National ID","Email","Phone","Birth date YYYY-MM-DD"};
    students.action("Add Student",()->FxDialogs.form("Add student",studentFields,new String[6],a->c.saveStudent(null,a[0],a[1],a[2],a[3],a[4],a[5])));
    students.action("Edit selected",()->{
      long student=students.selected();com.labsync.service.StudentService.checkStudentEditable(student);
      FxDialogs.form("Edit student",studentFields,new String[]{students.get("student_code"),students.get("full_name"),students.get("national_id"),students.get("email"),students.get("phone"),date(students.get("date_of_birth"))},a->c.saveStudent(student,a[0],a[1],a[2],a[3],a[4],a[5]));
    });
    students.action("Delete selected",()->{long selected=students.selected();com.labsync.service.StudentService.checkStudentEditable(selected);if(confirm("Permanently delete this student with no enrollments or attendance history?"))SafeDeleteService.deleteUnused("student",selected);});
    FxModule enroll=w.mod("Training / Students & Training","Enrollments / OP1");
    enroll.action("Enroll student",()->FxEnrollmentDialog.show(null));
    enroll.action("Edit enrollment",()->{long selected=enroll.selected();com.labsync.service.StudentService.checkEnrollmentEditable(selected);FxEnrollmentDialog.show(selected);});
    enroll.action("Cancel selected",()->{long selected=enroll.selected();com.labsync.service.StudentService.checkEnrollmentEditable(selected);if(confirm("Cancel enrollment for "+enroll.get("full_name")+"? The record will be retained for audit history."))c.cancelEnrollment(selected);});
    FxModule tech=w.mod("Training / Students & Training","Technologies");String[] techFields={"Technology code","Technology name","Description","Active? true/false"};
    tech.action("Add technology",()->FxDialogs.form("New technology",techFields,new String[]{"","","","true"},a->c.saveTechnology(null,a[0],a[1],a[2],yes(a[3]))));
    tech.action("Edit selected",()->{long selected=tech.selected();BatchService.checkTechnologyEditable(selected);FxDialogs.form("Edit technology",techFields,new String[]{tech.get("technology_code"),tech.get("technology_name"),tech.get("description"),tech.get("is_active")},a->c.saveTechnology(selected,a[0],a[1],a[2],yes(a[3])));});
    tech.action("Delete selected",()->{if(confirm("Delete this technology if it has never been used by a class or instructor qualification?"))SafeDeleteService.deleteUnused("technology",tech.selected());});
    FxModule batch=w.mod("Training / Students & Training","Batches / OP2");
    String[] batchFields={"Batch code","Technology ID","Track FAST_TRACK/NORMAL_TRACK/SLOW_TRACK","Start date YYYY-MM-DD","End date YYYY-MM-DD","Maximum students","Status PLANNED/OPEN/IN_PROGRESS/COMPLETED/CANCELLED"};
    batch.action("Create batch",()->FxDialogs.form("Create New Class • Initially Planned",Arrays.copyOf(batchFields,6),new String[]{"","","NORMAL_TRACK","","","20"},a->c.saveBatch(null,a[0],id(a[1]),a[2],a[3],a[4],num(a[5]),"PLANNED")));
    batch.action("Edit selected",()->{long selected=batch.selected();BatchService.checkBatchEditable(selected);String status=batch.get("status");FxDialogs.form("Edit batch",Arrays.copyOf(batchFields,6),new String[]{batch.get("batch_code"),batch.get("technology_id"),batch.get("track_type"),date(batch.get("start_date")),date(batch.get("end_date")),batch.get("max_students")},a->c.saveBatch(selected,a[0],id(a[1]),a[2],a[3],a[4],num(a[5]),status));});
    batch.action("Change Class Status",()->{
      long selected=batch.selected();String previous=batch.get("status");
      List<String> choices=List.of("OPEN","IN_PROGRESS","COMPLETED","CANCELLED").stream().filter(next->BatchService.allowedTransition(previous,next)).toList();
      if(choices.isEmpty()){info("This class has no permitted status transitions.");return;}
      var dialog=new javafx.scene.control.ChoiceDialog<String>(choices.get(0),choices);
      style(dialog);dialog.setTitle("LabSync - Change Class Status");dialog.setHeaderText(batch.get("batch_code")+" - Current status: "+previous);dialog.setContentText("New status:");
      var result=dialog.showAndWait();if(result.isEmpty())return;
      String next=result.get();if("CANCELLED".equals(next)&&!confirm("Cancel this class? Eligible future sessions and active enrollments may be cancelled, with history retained. Existing cancellation safeguards apply."))return;
      BatchService.changeBatchStatus(selected,next);
    });
    batch.action("Delete selected",()->{if(confirm("Delete this class if it has no shifts, enrollments, assignments, or timetable history?"))SafeDeleteService.deleteUnused("batch",batch.selected());});
    FxModule weekly=w.mod("Training / Students & Training","Batch Weekly Shifts");
    weekly.action("Add weekly shift",()->FxWeeklyShiftDialog.show(null));
    weekly.action("Edit selected",()->{long selected=weekly.selected();BatchService.checkWeeklyEditable(selected);FxWeeklyShiftDialog.show(selected);});
    weekly.action("Remove selected",()->{if(confirm("Delete the selected weekly shift? Shifts with scheduled sessions cannot be deleted."))c.removeWeekly(weekly.selected());});
    FxModule instructor=w.mod("Training / Students & Training","Instructors / OP3");
    String[] instructorFields={"Instructor code","Full name","Email","Phone","Status ACTIVE/INACTIVE","Linked user account ID (optional)"};
    instructor.action("Add instructor",()->FxDialogs.form("New instructor",instructorFields,new String[]{"","","","","ACTIVE",""},a->c.saveInstructor(null,a[0],a[1],a[2],a[3],a[4],maybe(a[5]))));
    instructor.action("Edit selected",()->{long selected=instructor.selected();com.labsync.service.InstructorService.checkInstructorEditable(selected);FxDialogs.form("Edit instructor",instructorFields,new String[]{instructor.get("instructor_code"),instructor.get("full_name"),instructor.get("email"),instructor.get("phone"),instructor.get("status"),instructor.get("user_id")},a->c.saveInstructor(selected,a[0],a[1],a[2],a[3],a[4],maybe(a[5])));});
    instructor.action("Delete selected",()->{long selected=instructor.selected();com.labsync.service.InstructorService.checkInstructorEditable(selected);if(confirm("Delete this instructor if no qualifications, assignments, or history exist?"))SafeDeleteService.deleteUnused("instructor",selected);});
    FxModule skills=w.mod("Training / Students & Training","Instructor Skills");
    skills.action("Add qualification",()->FxInstructorDialog.qualification(null,null));
    skills.action("Edit qualification",()->{long ins=id(skills.get("instructor_id")),techId=id(skills.get("technology_id"));com.labsync.service.InstructorService.checkSkillEditable(ins,techId);FxInstructorDialog.qualification(ins,techId);});
    skills.action("Remove selected",()->{long ins=id(skills.get("instructor_id")),techId=id(skills.get("technology_id"));com.labsync.service.InstructorService.checkSkillEditable(ins,techId);if(confirm("Delete this unused qualification?"))c.removeSkill(ins,techId);});
    FxModule assignments=w.mod("Training / Students & Training","Instructor Assignments");
    assignments.action("Assign / replace",()->FxInstructorDialog.assignment(null));
    assignments.action("Edit instructor assignment",()->{long selected=assignments.selected();com.labsync.service.InstructorService.checkAssignmentEditable(selected);FxInstructorDialog.assignment(selected);});
    assignments.action("End instructor assignment",()->{long selected=assignments.selected();com.labsync.service.InstructorService.checkAssignmentEditable(selected);if(confirm("End this unused teaching assignment? The historical record will be retained."))com.labsync.service.InstructorService.endAssignment(selected);});
  }

  public static void scheduling(FxWorkbench w){
    SchedulingController c=new SchedulingController();
    FxModule sessions=w.mod("Scheduling / Scheduling & Labs","Practical Sessions / OP4");
    sessions.action("Create session",()->FxBatchSessionDialog.show().ifPresent(sessions::showSessionWeek));
    sessions.action("Reschedule",()->FxSessionDialog.show(sessions.selected()).ifPresent(sessions::showSessionWeek));
    sessions.action("Cancel session",()->{long sid=sessions.selected();com.labsync.service.SchedulingService.checkSessionEditable(sid);FxDialogs.form("Cancel session",new String[]{"Cancellation reason"},new String[]{""},a->c.editSession(sid,"","",true,a[0]));});
    sessions.action("Complete selected session",()->{if(confirm("Confirm this session has ended and attendance is complete?"))c.completeSession(sessions.selected());});
    FxModule lab=w.mod("Scheduling / Scheduling & Labs","Laboratories / OP6");
    String[] fields={"Laboratory code","Name","Location","Capacity","Status ACTIVE/MAINTENANCE/INACTIVE"};
    lab.action("Add lab",()->{FxDialogs.form("New laboratory",fields,new String[]{"","","","20","ACTIVE"},a->c.saveLab(null,a[0],a[1],a[2],num(a[3]),a[4]));});
    lab.action("Edit selected",()->{long id=lab.selected();com.labsync.service.LaboratoryService.checkLabEditable(id);FxDialogs.form("Edit laboratory",fields,new String[]{lab.get("lab_code"),lab.get("lab_name"),lab.get("location"),lab.get("capacity"),lab.get("status")},a->c.saveLab(id,a[0],a[1],a[2],num(a[3]),a[4]));});
    lab.action("Delete selected",()->{if(confirm("Delete this lab if it has no computers or room assignment history?"))SafeDeleteService.deleteUnused("lab",lab.selected());});
    FxModule allocation=w.mod("Scheduling / Scheduling & Labs","Lab Allocations / OP5");
    allocation.action("Allocate / change",()->{
      Long sessionId=null;
      try{sessionId=Long.parseLong(allocation.get("session_id"));}catch(Exception ignored){}
      FxAllocationWizard.open(sessionId);
    });
    allocation.action("Edit room allocation",()->{
      if(!allocation.get("released_at").isBlank())throw new IllegalArgumentException("This is a cancelled room assignment; historical data cannot be edited.");
      FxAllocationWizard.open(id(allocation.get("session_id")));
    });
    allocation.action("Release lab",()->{
      if(!allocation.get("released_at").isBlank())throw new IllegalArgumentException("This room assignment has already been cancelled.");
      if(confirm("Cancel room assignment "+allocation.get("lab_code")+" for this session? Session scheduling and room assignment history will be retained."))
        c.releaseLab(id(allocation.get("session_id")));
    });
  }

  /** Instructor attendance is now a single dedicated screen (FxAttendanceReview) with a bulk-mark button.
      The existing equipment-incident reporting permission is preserved. */
  public static void instructor(FxWorkbench w){
    FxModule report=w.mod("Instructor / Equipment incidents","Report Equipment Incident");
    report.action("Report incident",()->FxInstructorIncidentDialog.open());
    report.action("View incident image",()->FxIncidentImage.view(report.selected()));
    report.action("Edit own teaching incident",()->{
      if(!"OPEN".equals(report.get("status"))||!report.get("incident_code").startsWith("GV-"))
        throw new IllegalArgumentException("You may edit only your own ticket before technical staff accept it.");
      String original=report.get("description");
      int separator=original.indexOf('\n');
      String detail=separator<0?original:original.substring(separator+1);
      long ticket=report.selected();
      FxIncidentImage image=new FxIncidentImage(com.labsync.service.IncidentService.incidentImage(ticket));
      FxDialogs.form("Edit Reported Computer Fault · "+report.get("incident_code"),
        new String[]{"Title","Description","Severity LOW/MEDIUM/HIGH/CRITICAL"},
        new String[]{report.get("title"),detail,report.get("severity")},
        a->com.labsync.service.IncidentService.correctOwnTeachingIncident(ticket,a[0],a[1],a[2],image.bytes(),image.changed()),image);
    });
  }
  public static void equipment(FxWorkbench w){
    EquipmentController c=new EquipmentController();
    FxModule pc=w.mod("Technical / Computers","Computers / OP7");
    String[] pcFields={"Computer code","CPU model","CPU cores","RAM GB","Storage GB","Operating system","Status WORKING/FAULTY/UNDER_MAINTENANCE","Change reason"};
    pc.action("Add computer",()->FxDialogs.form("Register computer",pcFields,new String[]{"","","4","8","256","Windows 11","WORKING",""},a->c.saveComputer(null,a[0],a[1],num(a[2]),real(a[3]),real(a[4]),a[5],a[6],a[7])));
    pc.action("Edit selected",()->{long selected=pc.selected();FxDialogs.form("Update computer",pcFields,new String[]{pc.get("computer_code"),pc.get("cpu_model"),pc.get("cpu_cores"),pc.get("ram_gb"),pc.get("storage_gb"),pc.get("os_name"),pc.get("status"),""},a->c.saveComputer(selected,a[0],a[1],num(a[2]),real(a[3]),real(a[4]),a[5],a[6],a[7]));});
    pc.action("Delete selected",()->{if(confirm("Delete this computer if it has no incidents or placement/specification history?"))SafeDeleteService.deleteUnused("computer",pc.selected());});
    FxModule place=w.mod("Technical / Computers","Computer Placement / OP8");
    place.action("Move / allocate",()->FxEquipmentPlacement.show(null));
    place.action("Edit computer placement",()->{
      FxEquipmentPlacement.show(id(place.get("computer_id")));
    });
    place.action("Detach computer",()->{
      if(place.get("lab_id").isBlank())throw new IllegalArgumentException("This computer is not assigned to any lab.");
      if(confirm("Remove computer "+place.get("computer_code")+" from its current lab? The system checks that scheduled sessions still have enough computers."))
        info(c.moveComputer(id(place.get("computer_id")),null,"Remove computer from lab as requested by management"));
    });
    place.action("Check readiness",()->{
      String[] a=form("Check working computer count before the practical session", "Session ID");
      if(a!=null)info(c.readiness(id(a[0])));
    });
  }
  private static void reportIncident(IncidentController c)throws Exception {
    String year=String.valueOf(java.time.LocalDate.now().getYear());
    long number;try(var db=com.labsync.dao.Database.open()){number=com.labsync.dao.Database.num(db,"SELECT COALESCE(MAX(CAST(RIGHT(incident_code,4) AS UNSIGNED)),0)+1 FROM incident_tickets WHERE incident_code REGEXP ?","^SC-"+year+"-[0-9]{4}$");}
    String suggested=number<=9999?String.format(java.util.Locale.ROOT,"SC-%s-%04d",year,number):"";
    FxIncidentImage image=new FxIncidentImage(null);
    FxDialogs.form("Report equipment incident",new String[]{"Computer ID","Ticket code (unique)","Title","Description","Severity LOW/MEDIUM/HIGH/CRITICAL"},new String[]{"",suggested,"","","MEDIUM"},a->c.reportIncident(id(a[0]),a[1],a[2],a[3],a[4],image.bytes()),image);
  }
  public static void incidents(FxWorkbench w){
    IncidentController c=new IncidentController();
    FxModule m=w.mod("Technical / Incidents & Maintenance","Incidents / OP9");
    m.action("Report incident",()->reportIncident(c));
    m.action("View incident image",()->FxIncidentImage.view(m.selected()));
    m.action("Edit incident",()->{
      long ticket=m.selected();FxIncidentImage image=new FxIncidentImage(com.labsync.service.IncidentService.incidentImage(ticket));
      FxDialogs.form("Edit Unassigned Technical Ticket",new String[]{"Title","Description","Severity LOW/MEDIUM/HIGH/CRITICAL"},new String[]{m.get("title"),m.get("description"),m.get("severity")},a->com.labsync.service.IncidentService.editUnassignedIncident(ticket,a[0],a[1],a[2],image.bytes(),image.changed()),image);
    });
    m.action("Delete mistaken incident",()->{
      if(confirm("Permanently delete ticket "+m.get("incident_code")+" entered by mistake? Only unassigned OPEN tickets without processing history may be deleted. Instructor tickets cannot be deleted."))
        com.labsync.service.IncidentService.deleteMistakenIncident(m.selected());
    });
    m.action("Next state / repair",()->{
      long ticket=m.selected();String previous=m.get("status");String next=switch(previous){
        case "OPEN"->"ASSIGNED";case "ASSIGNED"->"IN_PROGRESS";case "IN_PROGRESS"->"RESOLVED";case "RESOLVED"->"CLOSED";default->"";};
      if(next.isBlank())throw new IllegalArgumentException("This incident ticket is closed and cannot be processed further.");
      if(next.equals("RESOLVED")){
        FxDialogs.form("Complete Repair · "+m.get("incident_code"),new String[]{"Repair Work Performed", "Computer Test Results After Repair", "Reason for Update"},new String[]{"","",""},a->c.processIncident(ticket,next,null,a[1],a[0],a[2]));
      }else{
        String actionName=switch(next){
          case "ASSIGNED"->"Accept Incident";
          case "IN_PROGRESS"->"Start Repair";
          case "CLOSED"->"Close Ticket After Resolution";
          default->"Update Incident";
        };
        String note=next.equals("ASSIGNED")?"I have accepted this ticket and will inspect the computer":
          next.equals("IN_PROGRESS")?"Computer inspection and repair have started":"Incident resolution has been confirmed";
        String[] a=f(actionName+" · "+m.get("incident_code"),new String[]{"Notes / Reason for Update"},note);
        // The technician using this account accepts new OPEN tickets themselves.
        // Subsequent steps preserve the already assigned technician.
        if(a!=null)c.processIncident(ticket,next,next.equals("ASSIGNED")?
            com.labsync.service.AuthService.uid():null,"","",a[0]);
      }
    });
  }
  public static void technicalReferences(FxWorkbench w){ /* Internal references remain available in dropdowns. */ }
  public static void accounts(FxWorkbench w){
    AuthController c=new AuthController();
    FxModule m=w.mod("Admin / System & Accounts","User Accounts / OP10");
    m.action("Create account",()->{
      String[] a=f("Create user account",new String[]{"Username","Full name","Password","Role code ADMINISTRATOR/TRAINING_STAFF/INSTRUCTOR/TECHNICAL_STAFF"},"","","", "TRAINING_STAFF");
      if(a!=null){char[] pass=a[2].toCharArray();try{c.addUser(a[0],pass,a[1],a[3]);}finally{Arrays.fill(pass,'\0');}}
    });
    m.action("Update selected",()->{
      String[] a=f("Update user account",new String[]{"Full name","Role code ADMINISTRATOR/TRAINING_STAFF/INSTRUCTOR/TECHNICAL_STAFF","Active true/false"},m.get("full_name"),m.get("role_code"),m.get("is_active"));
      if(a!=null)c.updateUser(m.selected(),a[0],a[1],yes(a[2]));
    });
    m.action("Toggle account active",()->{
      boolean currentlyActive=yes(m.get("is_active"));
      String operation=currentlyActive?"Lock":"Unlock";
      if(confirm(operation+" account "+m.get("username")+"? Accounts with links or history are not deleted; instructors must hand over active classes before their accounts are locked."))
        c.updateUser(m.selected(),m.get("full_name"),m.get("role_code"),!currentlyActive);
    });
    m.action("Generate Recovery Code",()->{
      long target=m.selected();
      String username=m.get("username"),fullName=m.get("full_name"),role=m.get("role_code");
      if(!yes(m.get("is_active")))
        throw new IllegalArgumentException("This account is locked. Unlock it before generating a recovery code.");
      String message="Generate a password recovery code for this account?\n\n"+
          "Username: " + username + "\n"+
          "Full Name: " + fullName + "\n"+
          "Role: " + role + "\n\n"+
          "LS-... codes are valid for 30 minutes and can be used only once. Generating a new code invalidates the previous one. " +
          "Only generate a code after verifying the account owner's identity.";
      if(confirm(message)){
        String code=c.issueRecoveryCode(target);
        FxPasswordRecovery.showIssuedCode(code,username,fullName,role);
      }
    });
  }
  public static void reports(FxWorkbench w){
    for(String[] definition:TableQueries.reports()){
      final String title=definition[0];
      FxModule report=w.mod("Admin / Reports & Statistics",title,definition[1]);
      report.configureReport(()->{
        if(report.columns().isEmpty())
          throw new IllegalArgumentException("Report structure could not be loaded. Check the database connection.");
        if(report.visibleRows().isEmpty()){
          info("No records match the selected criteria. Adjust filters before exporting to Excel.");
          return;
        }
        FileChooser chooser=new FileChooser();
        chooser.setTitle("Export Excel Report (.xlsx)");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Excel Workbook (*.xlsx)", "*.xlsx"));
        chooser.setInitialFileName(title.substring("Report: ".length()).replaceAll("[^A-Za-z0-9]", "_") + ".xlsx");
        java.io.File destination=chooser.showSaveDialog(report.getScene().getWindow());
        if(destination==null)return;
        java.nio.file.Path path=destination.toPath();
        if(!destination.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".xlsx"))
          path=path.resolveSibling(destination.getName()+".xlsx");
        if(Files.exists(path) && !confirm("This file already exists. Overwrite it?"))return;
        ExcelReportExporter.write(path,title,report.columns(),report.visibleRows(),
          report.filterSummary(),report.reportMetrics(),report.reportDescription());
        info("Exported " + report.visibleRows().size() + " records to Excel:\n"+path.toAbsolutePath());
      });
    }
  }
}
