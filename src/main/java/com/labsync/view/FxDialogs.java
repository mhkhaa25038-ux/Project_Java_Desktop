package com.labsync.view;

import com.labsync.dao.Database;
import javafx.geometry.Insets;
import javafx.geometry.Rectangle2D;
import javafx.application.Platform;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.Pair;
import java.sql.Connection;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;
import java.time.temporal.WeekFields;
import java.util.function.Supplier;
import javafx.event.ActionEvent;
import javafx.util.StringConverter;
import java.util.*;
import java.util.regex.Pattern;

/** JavaFX dialogs and optional database-backed ID selectors. */
public final class FxDialogs {
  private FxDialogs(){}
  private static final Map<String,String> LOOKUPS=Map.ofEntries(
    Map.entry("student","SELECT student_id,CONCAT(student_code,' - ',full_name) FROM students ORDER BY student_id DESC"),
    Map.entry("batch","SELECT batch_id,batch_code FROM batches ORDER BY batch_id DESC"),
    Map.entry("instructor","SELECT instructor_id,CONCAT(instructor_code,' - ',full_name) FROM instructors ORDER BY instructor_id DESC"),
    Map.entry("technology","SELECT technology_id,technology_name FROM training_technologies ORDER BY technology_id"),
    Map.entry("lab","SELECT l.lab_id,CONCAT(l.lab_code,' / ',l.lab_name,' / ',l.status,' / ',(SELECT COUNT(*) FROM computers c WHERE c.lab_id=l.lab_id),' of ',l.capacity,' PCs') FROM laboratories l ORDER BY l.lab_code"),
    Map.entry("session","SELECT s.session_id,CONCAT('Class ',b.batch_code,' / ',DATE_FORMAT(s.start_at,'%d/%m/%Y %H:%i')) FROM practical_sessions s JOIN batches b ON b.batch_id=s.batch_id ORDER BY s.session_id DESC"),
    Map.entry("computer","SELECT c.computer_id,CONCAT(c.computer_code,' / ',COALESCE(l.lab_code,'Unassigned'),' / ',c.status) FROM computers c LEFT JOIN laboratories l ON l.lab_id=c.lab_id ORDER BY c.computer_code"),
    Map.entry("user","SELECT user_id,CONCAT(username,' - ',full_name) FROM user_accounts ORDER BY user_id"));
  public static String message(Throwable throwable){
    Throwable x=throwable;while(x.getCause()!=null)x=x.getCause();
    String raw=x.getMessage()==null?x.toString():x.getMessage();
    return switch(raw){
      case "Attendance cannot be recorded before the practical session begins." -> "Attendance can only be recorded after the practical session starts.";
      case "Batch needs an instructor." -> "This class has no assigned instructor. Go to Training → Instructors & Assignments before creating a session.";
      case "Cannot schedule a session in the past." -> "Cannot schedule a session in the past.";
      case "Session outside batch dates." -> "The session date must be within the class start and end dates.";
      case "Session outside weekly class shift." -> "The weekday or time does not match the weekly schedule. Select 'View Weekly Shifts for This Class' in the form.";
      case "Batch or instructor has an overlapping session." -> "Time conflicts with another session for this class or instructor. Choose another time.";
      case "Batch must be Open or In Progress." -> "The class must be Open for Enrollment or In Progress.";
      case "Instructor not currently assigned to batch." -> "No valid instructor is assigned to this class.";
      case "Change reason required." -> "Enter a reason for rescheduling.";
      case "Laboratory unavailable." -> "The computer lab is inactive or under maintenance.";
      case "Laboratory booking conflict." -> "This lab is already booked during the selected period.";
      case "Batch is not OPEN." -> "Enrollment is not open for this class.";
      case "Batch full." -> "The class is full; no more students can enroll.";
      case "Student already enrolled in this batch." -> "This student is already enrolled in the class.";
      case "Room is smaller than active enrollment." -> "The lab capacity is insufficient for the number of enrolled students.";
      case "Do not edit a shift while the batch has scheduled sessions." -> "Cannot edit a weekly shift after sessions have been scheduled. Reschedule or cancel those sessions first.";
      case "Updated weekly shift overlaps another batch taught by the assigned instructor." -> "The new shift conflicts with another class taught by the same instructor.";
      case "Weekly shift not found." -> "The weekly shift to edit was not found.";
      case "Instructor currently teaches this technology." -> "The instructor teaches this technology. Reassign teaching duties before removing the qualification.";
      case "Session already allocated to this lab." -> "This session is already assigned to this lab. Choose another lab to change the assignment.";
      case "Technology code and name are required." -> "Technology code and name are required.";
      case "Invalid batch dates." -> "The class end date cannot precede its start date.";
      case "A new batch must begin in PLANNED state." -> "New classes must start in Planned status. Use Edit to open enrollment afterward.";
      case "Training technology is not active." -> "The training technology is inactive.";
      case "Batch not found.", "Batch missing" -> "Class not found.";
      case "New technology must be active." -> "The new technology must be active.";
      case "Cannot change class technology, track or dates after an instructor is assigned or sessions exist. Create a new class instead." -> "This class already has teaching assignments or sessions. Technology, class type, and start/end dates cannot be changed. Create another class.";
      case "Complete or cancel every scheduled practical session before closing the batch." -> "Complete or cancel outstanding practical sessions before closing the class.";
      case "Weekday must be 1 to 7" -> "The weekday must be between Monday and Sunday.";
      case "Invalid shift hours" -> "The shift end time must be later than its start time.";
      case "New weekly shift overlaps another batch taught by the assigned instructor." -> "The weekly shift conflicts with another class taught by the same instructor.";
      case "Weekly shifts for one batch must not overlap." -> "The new shift overlaps an existing shift for this class.";
      case "Set weekly class shifts before assigning an instructor." -> "Set up a weekly shift before assigning an instructor.";
      case "Instructor inactive or lacks subject qualification." -> "The instructor is inactive or does not have the required qualification.";
      case "Instructor has overlapping batch weekly schedules." -> "The instructor has a conflicting class schedule.";
      case "New instructor conflicts with future sessions." -> "The new instructor has a conflicting upcoming practical session.";
      case "Instructor already assigned." -> "This instructor is already assigned to the class.";
      case "Linked account must be an active INSTRUCTOR account." -> "The linked account must be an active instructor account.";
      case "Instructor not found." -> "Instructor not found.";
      case "Instructor has current assignments. Reassign them before deactivation." -> "The instructor still teaches active classes. Reassign those classes before deactivating the instructor.";
      case "Student not found." -> "Student not found.";
      case "Enrollment would exceed capacity of an allocated lab. Reallocate the room first." -> "Additional enrollments would exceed the assigned lab capacity. Change the lab first.";
      case "Active enrollment not found." -> "No active enrollment found.";
      case "Session not found." -> "Practical session not found.";
      case "Only scheduled sessions can change." -> "Only scheduled, non-cancelled sessions can be rescheduled.";
      case "Past sessions cannot be edited." -> "Past sessions cannot be edited.";
      case "Session has not finished yet." -> "The session has not reached its end time.";
      case "Session unavailable." -> "This practical session is not eligible for a lab assignment.";
      case "Cannot allocate a room for a past session." -> "Cannot assign a lab to a session that has already started or expired.";
      case "Cannot release historical room allocations." -> "Historical room assignments cannot be cancelled.";
      case "No active room allocation found." -> "This session has no active lab assignment.";
      case "Lab not found." -> "Computer lab not found.";
      case "Capacity below computers physically in lab." -> "The new capacity is smaller than the number of installed computers.";
      case "Reassign upcoming sessions before disabling this room." -> "Reassign upcoming sessions to another lab before deactivating this lab.";
      case "New room capacity is below enrolled students of an upcoming session." -> "The new capacity is smaller than the number of students enrolled in upcoming sessions.";
      case "Computer not found" -> "Computer not found.";
      case "Computer already located in this lab." -> "This computer is already assigned to the selected lab.";
      case "Lab capacity exceeded." -> "The computer count would exceed the lab capacity.";
      case "Cannot mark Working while open incidents exist." -> "This computer has unresolved incidents and cannot be marked Working.";
      case "Incident not found." -> "Incident ticket not found.";
      case "Assignee must be an active Technical Staff account." -> "The assignee must be an active technical staff account.";
      case "A technician is required.", "A responsible technician must be assigned." -> "Select the responsible technical staff member.";
      case "Repair action and resolution required." -> "Repair work and resolution details are required.";
      case "Cannot close without resolution." -> "Resolution details are required before closing the ticket.";
      case "Password requires at least 8 characters." -> "The password must contain at least 8 characters.";
      case "Cannot disable your current account." -> "You cannot lock your own signed-in account.";
      case "Cannot demote your current admin account." -> "You cannot remove administrator privileges from your own signed-in account.";
      case "Account linked to an instructor profile; unlink it before changing role." -> "This account is linked to an instructor profile. Unlink it before changing roles.";
      case "You are not the session instructor." -> "You are not the instructor assigned to this session.";
      case "Student is not actively enrolled." -> "The student has not enrolled in this class or the enrollment was cancelled.";

      default -> raw;
    };
  }
  public static void style(Dialog<?> dialog){
    var css=FxDialogs.class.getResource("/com/labsync/theme.css");
    if(css!=null)dialog.getDialogPane().getStylesheets().add(css.toExternalForm());
    dialog.getDialogPane().getStyleClass().add("responsive-dialog");
    // Attach forms to their actual parent before showing, including on a second monitor.
    Window invokingWindow=focusedAppWindow();
    if(dialog.getOwner()==null && invokingWindow!=null)dialog.initOwner(invokingWindow);
    dialog.setResizable(true);
    dialog.setOnShowing(event -> {
      if(dialog instanceof Alert)prepareAlertContent(dialog);
      prepareDialogContent(dialog);
    });
    dialog.setOnShown(event -> Platform.runLater(() -> fitDialogOnScreen(dialog,invokingWindow)));
  }

  private static Screen screenFor(Window window){
    if(window==null)return Screen.getPrimary();
    double x=window.getX(),y=window.getY(),w=Math.max(1,window.getWidth()),h=Math.max(1,window.getHeight());
    if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(w)||!Double.isFinite(h))return Screen.getPrimary();
    var matches=Screen.getScreensForRectangle(x,y,w,h);
    return matches.stream().max(Comparator.comparingDouble(screen->{
      Rectangle2D b=screen.getBounds();
      return Math.max(0,Math.min(x+w,b.getMaxX())-Math.max(x,b.getMinX()))*
             Math.max(0,Math.min(y+h,b.getMaxY())-Math.max(y,b.getMinY()));
    })).orElse(Screen.getPrimary());
  }

  private static Window focusedAppWindow(){
    Window visible=null;
    for(Window window:Window.getWindows()){
      if(!window.isShowing() || !(window instanceof Stage))continue;
      if(visible==null)visible=window;
      if(window.isFocused())return window;
    }
    return visible;
  }
  public static Rectangle2D activeScreenBounds(){
    return screenFor(focusedAppWindow()).getVisualBounds();
  }

  /** Alerts have their own readable opening width; the message can wrap and scroll. */
  private static void prepareAlertContent(Dialog<?> dialog){
    DialogPane pane=dialog.getDialogPane();
    Window owner=dialog.getOwner();
    Rectangle2D area=screenFor(owner!=null?owner:focusedAppWindow()).getVisualBounds();
    double available=Math.max(1,area.getWidth()-64);
    double preferred=pane.getPrefWidth();
    double width=Math.min(available,Math.max(560,Double.isFinite(preferred)?preferred:0));
    pane.setMinWidth(Math.min(440,width));
    pane.setPrefWidth(width);
    // Keep existing custom alert content (e.g. recovery-code copy controls).
    if(pane.getContent()==null && pane.getContentText()!=null){
      Label body=new Label();
      body.textProperty().bind(pane.contentTextProperty());
      body.setWrapText(true);
      body.setMinWidth(0);
      body.setMaxWidth(Double.MAX_VALUE);
      body.setPadding(new Insets(10,12,10,12));
      pane.setContent(body);
    }
  }

  /** Forms can shrink safely on small displays and use all the space when enlarged. */
  private static void prepareDialogContent(Dialog<?> dialog){
    DialogPane pane=dialog.getDialogPane();
    if(!dialog.isResizable())return;
    Node content=pane.getContent();
    if(content==null)return;
    if(!(content instanceof ScrollPane)){
      double preferred=pane.getPrefWidth();
      double natural=content.prefWidth(-1);
      pane.setContent(null);
      ScrollPane wrapper=new ScrollPane(content);
      wrapper.setFitToWidth(true);
      wrapper.setFitToHeight(true);
      if(content instanceof Region region)region.setMinHeight(Region.USE_PREF_SIZE);
      pane.setContent(wrapper);
      if(preferred<=0 && Double.isFinite(natural) && natural>0)
        pane.setPrefWidth(Math.max(440,natural+48));
    }
    if(pane.getContent() instanceof ScrollPane scroll){
      scroll.setFitToWidth(true);
      scroll.setFitToHeight(true);
      if(scroll.getContent() instanceof Region region)region.setMinHeight(Region.USE_PREF_SIZE);
      scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
      scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
      scroll.setMinSize(0,0);
      scroll.setPrefHeight(Region.USE_COMPUTED_SIZE);
      scroll.setMaxSize(Double.MAX_VALUE,Double.MAX_VALUE);
    }
  }

  private static double chromeHeight(Stage stage){
    return Math.max(24,stage.getHeight()-stage.getScene().getHeight());
  }

  /** Measure the opening size, not the maximum user-resizable size. */
  private static void fitDialogOnScreen(Dialog<?> dialog,Window invokingWindow){
    DialogPane pane=dialog.getDialogPane();
    if(pane.getScene()==null || !(pane.getScene().getWindow() instanceof Stage stage)
        || !stage.isShowing() || stage.isMaximized() || stage.isFullScreen())return;
    Window owner=stage.getOwner();
    Rectangle2D area=screenFor(owner!=null?owner:invokingWindow!=null?invokingWindow:stage).getVisualBounds();
    double availableWidth=Math.max(1,area.getWidth()-32);
    double availableHeight=Math.max(1,area.getHeight()-32);
    // No artificial maximum: Windows can maximize to the monitor's usable desktop.
    stage.setMaxWidth(Double.MAX_VALUE);
    stage.setMaxHeight(Double.MAX_VALUE);
    pane.applyCss();
    double chromeW=Math.max(0,stage.getWidth()-stage.getScene().getWidth());
    double preferred=pane.prefWidth(-1);
    if(!Double.isFinite(preferred)||preferred<=0)preferred=560;
    double minimum=pane.minWidth(-1);
    if(!Double.isFinite(minimum)||minimum<0)minimum=0;
    // A window smaller than its pane's minimum clips the header and button bar.
    double minWidth=Math.min(availableWidth,Math.max(440,minimum+chromeW));
    double width=Math.min(availableWidth,Math.max(minWidth,preferred+chromeW));
    double height=measureDialogHeight(pane,stage,width,availableHeight);
    if(dialog instanceof Alert){
      stage.setMinWidth(minWidth);
      double minHeight=pane.minHeight(Math.max(1,width-chromeW))+chromeHeight(stage);
      if(Double.isFinite(minHeight))stage.setMinHeight(Math.min(height,Math.max(180,minHeight)));
    }
    stage.setWidth(width);
    stage.setHeight(height);
    stage.setX(area.getMinX()+(area.getWidth()-width)/2);
    stage.setY(area.getMinY()+(area.getHeight()-height)/2);
  }

  private static double measureDialogHeight(DialogPane pane,Stage stage,double width,double availableHeight){
    pane.applyCss();
    double chromeW=Math.max(0,stage.getWidth()-stage.getScene().getWidth());
    double paneWidth=Math.max(1,width-chromeW);
    if(pane.getContent() instanceof ScrollPane scroll && scroll.getContent()!=null){
      Node content=scroll.getContent();
      double bodyInsets=64;
      if(pane.getHeader()==null && (pane.getHeaderText()==null || pane.getHeaderText().isBlank()) && pane.getGraphic()!=null){
        double graphicWidth=pane.getGraphic().prefWidth(-1);
        if(Double.isFinite(graphicWidth)&&graphicWidth>0)bodyInsets+=graphicWidth;
      }
      double natural=content.prefHeight(Math.max(1,paneWidth-bodyInsets));
      if(Double.isFinite(natural)&&natural>0){
        // Account for the actual header and button bar rather than a fixed 170px guess.
        scroll.setPrefViewportHeight(1);
        double overhead=pane.prefHeight(paneWidth)+chromeHeight(stage);
        double cap=Math.max(1,availableHeight-overhead);
        scroll.setPrefViewportHeight(Math.min(natural+8,cap));
      }
    }
    double desired=pane.prefHeight(paneWidth)+chromeHeight(stage);
    if(!Double.isFinite(desired)||desired<=0)desired=500;
    return Math.min(availableHeight,Math.max(Math.min(180,availableHeight),desired));
  }

  /** Dynamic forms may grow to reveal newly loaded fields, but never shrink or
   *  override a user-maximized window. Extra content remains scrollable. */
  static void growDialogToContent(Dialog<?> dialog){
    Platform.runLater(()->{
      DialogPane pane=dialog.getDialogPane();
      if(pane.getScene()==null || !(pane.getScene().getWindow() instanceof Stage stage)
          || !stage.isShowing() || stage.isMaximized() || stage.isFullScreen())return;
      Rectangle2D area=screenFor(stage).getVisualBounds();
      double wanted=measureDialogHeight(pane,stage,stage.getWidth(),Math.max(1,area.getHeight()-32));
      if(wanted<=stage.getHeight())return;
      stage.setHeight(wanted);
      stage.setY(Math.max(area.getMinY(),Math.min(stage.getY(),area.getMaxY()-wanted)));
    });
  }

  public static void error(String heading,Throwable err){Alert a=new Alert(Alert.AlertType.ERROR);style(a);a.setTitle("LabSync - Error");a.setHeaderText(heading);a.setContentText(message(err));a.showAndWait();}
  public static void info(String message){Alert a=new Alert(Alert.AlertType.INFORMATION);style(a);a.setTitle("LabSync");a.setHeaderText(null);a.setContentText(message);a.showAndWait();}
  public static boolean confirm(String message){Alert a=new Alert(Alert.AlertType.CONFIRMATION);style(a);a.setTitle("Confirm Action");a.setHeaderText(message);a.setContentText("Confirming will save changes to the database.");return a.showAndWait().orElse(ButtonType.CANCEL)==ButtonType.OK;}
  /** A typed form: dates/times and identifiers are chosen instead of typed as SQL strings. */
  public static String[] form(String title,String... labels){return form(title,labels,new String[labels.length]);}
  private static final DateTimeFormatter VI_DATE=DateTimeFormatter.ofPattern("dd/MM/uuuu");
  private static final Map<String,String> CHOICE_TEXT=Map.ofEntries(
    Map.entry("PLANNED","Planned"),Map.entry("OPEN","Open for Enrollment"),
    Map.entry("IN_PROGRESS","In Progress"),Map.entry("COMPLETED","Completed"),
    Map.entry("CANCELLED","Cancelled"),Map.entry("ACTIVE","Active"),
    Map.entry("INACTIVE","Inactive"),Map.entry("MAINTENANCE","Under Maintenance"),
    Map.entry("PRESENT","Present"),Map.entry("ABSENT","Absent"),
    Map.entry("LATE","Late"),Map.entry("EXCUSED","Excused"),
    Map.entry("WORKING","Working"),Map.entry("FAULTY","Faulty"),
    Map.entry("UNDER_MAINTENANCE","Under Repair"),Map.entry("FAST_TRACK","Fast Track"),
    Map.entry("NORMAL_TRACK","Normal Track"),Map.entry("SLOW_TRACK","Slow Track"),
    Map.entry("ADMINISTRATOR","Administrator"),Map.entry("TRAINING_STAFF","Training Staff"),
    Map.entry("INSTRUCTOR","Instructor"),Map.entry("TECHNICAL_STAFF","Technical Staff"),
    Map.entry("LOW","Low"),Map.entry("MEDIUM","Medium"),Map.entry("HIGH","High"),
    Map.entry("CRITICAL","Critical"),Map.entry("true","Yes"),Map.entry("false","No")
  );
  private static final class UiField {
    final String label;
    final Node node;
    final Control control;
    final Supplier<String> read;
    final boolean optional;
    UiField(String label,Node node,Control control,Supplier<String> read,boolean optional){
      this.label=label;this.node=node;this.control=control;this.read=read;this.optional=optional;
    }
    String value(){String result=read.get();return result==null?"":result.trim();}
  }
  @FunctionalInterface public interface FormSave {void save(String[] values)throws Exception;}
  public static String[] form(String title,String[] labels,String[] initial){return form(title,labels,initial,null);}
  public static String[] form(String title,String[] labels,String[] initial,FormSave commit){
    return form(title,labels,initial,commit,null);
  }
  public static String[] form(String title,String[] labels,String[] initial,FormSave commit,Node extra){
    boolean studentForm=title.equals("Add student")||title.equals("Edit student");
    boolean instructorForm=title.equals("New instructor")||title.equals("Edit instructor");
    boolean technologyForm=title.equals("New technology")||title.equals("Edit technology");
    boolean classForm=title.startsWith("Create New Class")||title.equals("Edit batch");
    boolean equipmentForm=title.equals("Register computer")||title.equals("Update computer");
    boolean ticketForm=title.equals("Report equipment incident")||title.equals("Edit Unassigned Technical Ticket");
    boolean labForm=title.equals("New laboratory")||title.equals("Edit laboratory");
    Dialog<String[]> dialog=new Dialog<>();dialog.setTitle("LabSync • "+viTitle(title));style(dialog);
    dialog.setResizable(true); // Users can resize forms; overflowing fields stay scrollable.
    dialog.setHeaderText(equipmentForm?"Computer profile • Enter a valid equipment code and specifications.":ticketForm?"Incident ticket • Select a computer and describe the actual fault.":labForm?"Computer Lab • Required: code, name, location, capacity and status.":instructorForm?"Instructor profile • Code and full name are required.":technologyForm?"Technology catalog • Code and name are required.":classForm?"Class details • Select technology and dates.":studentForm?"Student profile • Required: code, full name and date of birth.":"Enter Details • Select dates, times, and IDs from the lists.");
    ButtonType save=new ButtonType("Save",ButtonBar.ButtonData.OK_DONE);
    ButtonType cancel=new ButtonType("Cancel",ButtonBar.ButtonData.CANCEL_CLOSE);
    dialog.getDialogPane().getButtonTypes().addAll(save,cancel);
    dialog.getDialogPane().getStyleClass().add("modern-dialog");
    GridPane grid=new GridPane();grid.getStyleClass().add("modern-form-grid");
    grid.setHgap(14);grid.setVgap(10);grid.setPadding(new Insets(10,10,10,10));
    // Compact weekly shifts (4 fields) and practical sessions (3 fields):
    // two columns on wide screens, a scrollable single column on small ones.
    boolean containsDateTime=Arrays.stream(labels).anyMatch(label ->
      label.toLowerCase(Locale.ROOT).contains("yyyy-mm-ddthh:mm"));
    boolean wideScreen=activeScreenBounds().getWidth()>=1050;
    int columns=wideScreen && (labels.length>=4 || (containsDateTime && labels.length>=3))?2:1;
    for(int x=0;x<columns;x++){
      ColumnConstraints cc=new ColumnConstraints();cc.setMinWidth(295);cc.setHgrow(Priority.ALWAYS);
      grid.getColumnConstraints().add(cc);
    }
    List<UiField> fields=new ArrayList<>();
    for(int i=0;i<labels.length;i++){
      String label=labels[i];String value=i<initial.length&&initial[i]!=null?initial[i]:"";
      UiField field=createField(label,value,title);
      fields.add(field);
      Label caption=new Label(viLabel(label));caption.getStyleClass().add("form-label");caption.setWrapText(true);
      VBox unit=new VBox(5,caption,field.node);unit.setMaxWidth(Double.MAX_VALUE);
      unit.getStyleClass().add("modern-form-field");
      grid.add(unit,i%columns,i/columns);
    }
    Label issue=new Label();issue.setWrapText(true);issue.getStyleClass().add("form-error");
    Label hint=new Label(equipmentForm?"Code: PM-NNN-NN (e.g. PM-202-01). Room prefix must exist on registration; 01–99 is the machine number. Code stays fixed when moved. CPU cores: positive integer; RAM/disk: positive, at most 2 decimals. Use incidents to change condition.":ticketForm?"Ticket: SC-YYYY-NNNN (e.g. SC-2026-0005), unique. Title: 3–180 characters; description: 5–1800. Accepted tickets cannot be edited or deleted.":labForm?"Code: PM-001 to PM-999 (e.g. PM-202). Name: 2–100 characters. Location: 2–200 characters. Capacity: positive whole number. Rooms with linked data cannot be edited or deleted.":instructorForm?"Code: INS-TECH-NN (e.g. INS-JAVA-01). Two hyphens; technology label 2–12 letters/digits starting with a letter; last two digits. Email, phone and linked account are optional. Phone: 0 + 9 digits or +84 + 9 digits.":technologyForm?"Code: 2–12 letters/digits, starts with a letter; no spaces or punctuation (JAVA, DOTNET). Name: 2–100 characters; description: max 500.":classForm?"Class code: TECHNOLOGY-MMYY-A (e.g. JAVA-1126-D). MMYY must match the start date; last letter A–Z. Capacity must be a positive integer.":studentForm?"Code: HVYY-NNNN (e.g. HV26-0106). Age must be over 10. National ID: 9 or 12 digits. Phone: 0 + 9 digits or +84 + 9 digits. Email, phone and National ID are optional.":"Tip: Use the calendar icon to select a date; select hours and minutes from the lists. Optional fields may be left blank.");
    hint.setWrapText(true);hint.getStyleClass().add("subtitle");
    VBox contents=new VBox(9,grid,issue,hint);contents.setPadding(new Insets(4,8,7,8));
    if(extra!=null)contents.getChildren().add(1,extra);
    // A weekly shift describes a recurring WEEKDAY, not a concrete session date.
    // Show the exact dates from the selected batch so "Tuesday" cannot be mistaken
    // for a calendar date or an automatically created practical session.
    if(Arrays.stream(labels).anyMatch(s->s.toLowerCase(Locale.ROOT).contains("weekday 1-7"))){
      Label recurrence = new Label();
      recurrence.getStyleClass().add("weekly-preview");
      recurrence.setWrapText(true);
      int batchIndex=-1,weekdayIndex=-1;
      for(int i=0;i<labels.length;i++){
        String key=labels[i].toLowerCase(Locale.ROOT);
        if(key.contains("batch id"))batchIndex=i;
        if(key.contains("weekday 1-7"))weekdayIndex=i;
      }
      if(batchIndex>=0 && weekdayIndex>=0){
        final UiField batchField=fields.get(batchIndex);
        final UiField dayField=fields.get(weekdayIndex);
        Runnable update=()->updateWeeklyPreview(recurrence,batchField,dayField);
        if(batchField.control instanceof ComboBox<?> cb)cb.valueProperty().addListener((o,a,b)->update.run());
        if(dayField.control instanceof ComboBox<?> cb)cb.valueProperty().addListener((o,a,b)->update.run());
        update.run();
        contents.getChildren().add(0,recurrence);
        hint.setText("Weekly shifts repeat on the selected weekday during the class period. Saving a shift does NOT create sessions; schedule them separately in Timetable.");
      }
    }
    contents.getStyleClass().add("modern-form-content");
    boolean sessionForm=Arrays.stream(labels).anyMatch(s->s.toLowerCase(Locale.ROOT).contains("batch id"))
      && Arrays.stream(labels).anyMatch(s->s.toLowerCase(Locale.ROOT).contains("yyyy-mm-ddthh:mm"));
    if(sessionForm){
      Button showShifts=new Button("View Weekly Shifts for This Class");
      showShifts.setOnAction(ev->{
        try{
          int index=-1;
          for(int i=0;i<fields.size();i++)if(labels[i].toLowerCase(Locale.ROOT).contains("batch id")){index=i;break;}
          if(index<0||fields.get(index).value().isBlank()){
            issue.setText("Select a class before viewing its weekly shifts.");return;
          }
          long batch=Long.parseLong(fields.get(index).value());
          try(Connection c=Database.open()){
            List<Map<String,Object>> rows=Database.rows(c,
              "SELECT weekday,start_time,end_time FROM batch_weekly_schedules WHERE batch_id=? ORDER BY weekday,start_time",batch);
            if(rows.isEmpty()){info("This class has no weekly shifts. Go to Training → Weekly Shifts to set them up.");return;}
            String[] day={"","Monday","Tuesday","Wednesday","Thursday","Friday","Saturday","Sunday"};
            StringBuilder summary=new StringBuilder("The session date and time must fall within these shifts:\n\n");
            for(Map<String,Object> row:rows){
              int wd=((Number)row.get("weekday")).intValue();
              summary.append(day[wd]).append("   ").append(row.get("start_time"))
                .append(" – ").append(row.get("end_time")).append('\n');
            }
            info(summary.toString());
          }
        }catch(Exception ex){error("Could not load weekly shifts",ex);}
      });
      contents.getChildren().add(showShifts);
    }
    ScrollPane scroll=new ScrollPane(contents);
    scroll.setFitToWidth(true);
    scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
    scroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
    scroll.setMinHeight(0);
    // Do not let a tall form push the window title bar above the screen.
    // A fixed visible viewport keeps the remaining fields accessible by scrolling.
    Rectangle2D desktop=activeScreenBounds();
    double viewportHeight=Math.max(180,Math.min(studentForm?480:560,desktop.getHeight()-245));
    scroll.setPrefViewportHeight(viewportHeight);
    scroll.setMaxHeight(Double.MAX_VALUE);
    dialog.getDialogPane().setContent(scroll);
    dialog.getDialogPane().setPrefWidth(Math.min(columns==2?(desktop.getWidth()>=1600?900:805):580,desktop.getWidth()-64));
    Node saveButton=dialog.getDialogPane().lookupButton(save);
    saveButton.addEventFilter(ActionEvent.ACTION,e->{
      issue.setText("");for(UiField field:fields)field.control.setStyle("");
      String problem=validate(fields);
      if(problem!=null){issue.setText(problem);scroll.setVvalue(1);e.consume();return;}
      if(commit!=null){
        String[] values=fields.stream().map(UiField::value).toArray(String[]::new);
        try{commit.save(values);}catch(Exception ex){issue.setText(message(ex));scroll.setVvalue(1);e.consume();}
      }
    });
    dialog.setResultConverter(button->{
      if(button!=save)return null;
      String[] out=new String[fields.size()];
      for(int i=0;i<out.length;i++)out[i]=fields.get(i).value();
      return out;
    });
    return dialog.showAndWait().orElse(null);
  }
  private static UiField createField(String label,String current,String dialogTitle){
    String low=label.toLowerCase(Locale.ROOT);
    String context=dialogTitle.toLowerCase(Locale.ROOT);
    boolean optional=low.contains("optional")||low.contains("blank")||low.contains("keep")||
      low.equals("email")||low.equals("phone")||low.equals("national id")||
      low.contains("filter")||low.contains("contains text")||low.contains("notes")||
      (low.contains("description")&&!context.contains("incident"))||
      low.equals("reason / note")||
      ((low.contains("resolution summary")||low.contains("repair actions"))&&!context.contains("resolved"))||
      (low.equals("change reason")&&context.contains("register computer"))||
      low.contains("date of birth")||low.contains("birth date")||low.contains("required for correction")||
      low.startsWith("from date")||low.startsWith("to date");
    boolean timeOnly=low.contains("hh:mm:ss") && !low.contains("yyyy");
    boolean dateTime=(low.contains("yyyy-mm-ddthh:mm")||low.contains("yyyy-mm-dd hh:mm"));
    boolean dateOnly=(low.contains("yyyy-mm-dd")&&!dateTime)||low.startsWith("birth date");
    if(dateTime||timeOnly){
      LocalDate initialDate=LocalDate.now();int hour=low.startsWith("end")?10:8,minute=0;
      if(!current.isBlank()){
        try{
          if(dateTime){LocalDateTime stamp=LocalDateTime.parse(current.replace(' ','T'));initialDate=stamp.toLocalDate();hour=stamp.getHour();minute=stamp.getMinute();}
          else{LocalTime stamp=LocalTime.parse(current);hour=stamp.getHour();minute=stamp.getMinute();}
        }catch(DateTimeParseException ignored){}
      }
      DatePicker picker=dateTime?new DatePicker(initialDate):null;
      if(picker!=null){preparePicker(picker);picker.setMaxWidth(Double.MAX_VALUE);}
      ComboBox<String> hours=numberList(0,23,hour);
      ComboBox<String> minutes=numberList(0,59,minute);
      hours.getStyleClass().add("time-combo");
      minutes.getStyleClass().add("time-combo");
      hours.setMinWidth(95);hours.setPrefWidth(105);
      minutes.setMinWidth(95);minutes.setPrefWidth(105);
      Label hourLabel=new Label("Hour");hourLabel.getStyleClass().add("time-part-label");
      Label minuteLabel=new Label("Minute");minuteLabel.getStyleClass().add("time-part-label");
      HBox timeRow=new HBox(9,hourLabel,hours,minuteLabel,minutes);
      timeRow.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
      timeRow.setMinWidth(0);
      Label chosen=new Label();chosen.getStyleClass().add("time-chosen");
      Runnable update=()->chosen.setText("Selected: "+hours.getValue()+":"+minutes.getValue());
      hours.valueProperty().addListener((o,a,b)->update.run());
      minutes.valueProperty().addListener((o,a,b)->update.run());
      update.run();
      VBox fieldBox=new VBox(7);
      if(dateTime){
        Label dateLabel=new Label("Practice Date");dateLabel.getStyleClass().add("time-part-label");
        fieldBox.getChildren().addAll(dateLabel,picker);
      }
      fieldBox.getChildren().addAll(timeRow,chosen);
      fieldBox.setMaxWidth(Double.MAX_VALUE);
      Supplier<String> read=()->{
        if(hours.getValue()==null||minutes.getValue()==null)return "";
        String hm=hours.getValue()+":"+minutes.getValue();
        if(timeOnly)return hm+":00";
        return picker.getValue()==null?"":picker.getValue()+"T"+hm;
      };
      return new UiField(label,fieldBox,dateTime?picker:hours,read,false);
    }
    if(dateOnly){
      DatePicker picker=new DatePicker();preparePicker(picker);
      boolean studentBirth=low.startsWith("birth date") && (context.equals("add student")||context.equals("edit student"));
      if(studentBirth){
        optional=false;
        picker.setPromptText("Calendar");
        picker.setDayCellFactory(dp->new DateCell(){@Override public void updateItem(LocalDate day,boolean empty){super.updateItem(day,empty);setDisable(empty||day==null||!day.isBefore(LocalDate.now().minusYears(10)));}});
      }
      if(!current.isBlank()){
        try{picker.setValue(LocalDate.parse(current.substring(0,10)));}
        catch(Exception ignored){}
      }
      picker.setMaxWidth(Double.MAX_VALUE);
      if(studentBirth){
        // Keep manual entry independent from JavaFX DatePicker editor commits;
        // invalid typed dates must never silently revert to a previous valid date.
        TextField birthText=new TextField(picker.getValue()==null?"":VI_DATE.format(picker.getValue()));
        birthText.setPromptText("dd/MM/yyyy");birthText.setMaxWidth(Double.MAX_VALUE);
        picker.setPrefWidth(42);picker.setMaxWidth(42);picker.setMinWidth(42);picker.getStyleClass().add("birth-calendar");
        picker.setOnAction(e->{if(picker.getValue()!=null)birthText.setText(VI_DATE.format(picker.getValue()));});
        HBox birthRow=new HBox(5,birthText,picker);HBox.setHgrow(birthText,Priority.ALWAYS);
        return new UiField(label,birthRow,birthText,()->{
          String raw=birthText.getText().trim();if(raw.isBlank())return "";
          try{return LocalDate.parse(raw,VI_DATE.withResolverStyle(java.time.format.ResolverStyle.STRICT)).toString();}
          catch(DateTimeParseException ex){return "INVALID DATE";}
        },false);
      }
      return new UiField(label,picker,picker,()->picker.getValue()==null?"":picker.getValue().toString(),optional);
    }
    if(low.contains("weekday 1-7")){
      ComboBox<String> weekday=new ComboBox<>();weekday.getItems().addAll(
        "1 — Monday","2 — Tuesday","3 — Wednesday","4 — Thursday","5 — Friday","6 — Saturday","7 — Sunday");
      weekday.setValue(weekday.getItems().stream().filter(s->s.startsWith((current.isBlank()?"1":current)+" — ")).findFirst().orElse("1 — Monday"));
      weekday.setMaxWidth(Double.MAX_VALUE);
      weekday.setTooltip(new Tooltip("Day of the WEEK, repeated weekly during the course; not a calendar day of the month."));
      return new UiField(label,weekday,weekday,()->weekday.getValue()==null?"":weekday.getValue().substring(0,1),false);
    }
    List<String> values=options(low);
    if(values!=null){
      ComboBox<String> dropdown=new ComboBox<>();dropdown.getItems().addAll(values);
      dropdown.setConverter(new StringConverter<>(){
        @Override public String toString(String code){return code==null?"":CHOICE_TEXT.getOrDefault(code,code)+"  ("+code+")";}
        @Override public String fromString(String value){return value;}
      });
      String normalized=current;
      if(values.equals(List.of("true","false"))){
        if("1".equals(current))normalized="true";
        if("0".equals(current))normalized="false";
      }
      dropdown.setValue(values.contains(normalized)?normalized:values.get(0));dropdown.setMaxWidth(Double.MAX_VALUE);
      return new UiField(label,dropdown,dropdown,()->dropdown.getValue(),false);
    }
    String type=lookupType(low);
    if(type!=null && !low.contains("national id")){
      ComboBox<String> select=new ComboBox<>();select.getItems().add("— Select a Record —");
      try(Connection c=Database.open()){
        String sql=LOOKUPS.get(type);
        if("technology".equals(type)&&(context.startsWith("create new class")||context.equals("edit batch")))
          sql="SELECT technology_id,CONCAT(technology_code,' / ',technology_name) FROM training_technologies WHERE is_active=1"+(current.matches("[0-9]+")?" OR technology_id="+current:"")+" ORDER BY technology_code";
        // Instructors may only choose their own upcoming lessons when requesting absence.
        if("session".equals(type) && "INSTRUCTOR".equals(com.labsync.service.AuthService.role()))
          sql="SELECT s.session_id,CONCAT(b.batch_code,' / ',DATE_FORMAT(s.start_at,'%d/%m/%Y %H:%i')) " +
              "FROM practical_sessions s JOIN batches b ON b.batch_id=s.batch_id " +
              "JOIN instructors i ON i.instructor_id=s.instructor_id WHERE i.user_id="+
              com.labsync.service.AuthService.uid()+" AND s.status='SCHEDULED' AND s.start_at>NOW() ORDER BY s.start_at";
        if(low.contains("technical staff") && "user".equals(type))
          sql="SELECT u.user_id,CONCAT(u.username,' - ',u.full_name) FROM user_accounts u JOIN roles r ON r.role_id=u.role_id WHERE r.role_code='TECHNICAL_STAFF' AND u.is_active=1 ORDER BY u.user_id";
        if(low.contains("linked user") && "user".equals(type))
          sql="SELECT u.user_id,CONCAT(u.username,' - ',u.full_name,IF(u.is_active=1,'',' [Inactive]')) FROM user_accounts u JOIN roles r ON r.role_id=u.role_id WHERE (r.role_code='INSTRUCTOR' AND u.is_active=1 AND NOT EXISTS(SELECT 1 FROM instructors i WHERE i.user_id=u.user_id))"+(current.matches("[0-9]+")?" OR u.user_id="+current:"")+" ORDER BY u.username";
        for(Map<String,Object> row:Database.rows(c,sql)){
          List<Object> cells=new ArrayList<>(row.values());
          if(cells.size()>=2)select.getItems().add(cells.get(0)+" — "+cells.get(1));
        }
      }catch(Exception ex){
        throw new IllegalStateException("Could not load list: " + viLabel(label) + ": " + message(ex),ex);
      }
      select.setValue(select.getItems().stream().filter(s->s.startsWith(current+" — ")&&!current.isBlank())
        .findFirst().orElse(select.getItems().get(0)));
      select.setMaxWidth(Double.MAX_VALUE);
      Node selector=select;
      if(Set.of("computer","lab","session").contains(type)||low.contains("linked user")&&(context.equals("new instructor")||context.equals("edit instructor"))){
        TextField search=new TextField();search.setPromptText("Search code, name, room or status...");
        List<String> all=new ArrayList<>(select.getItems());
        search.textProperty().addListener((o,a,b)->{String q=searchKey(b);String chosen=select.getValue();select.getItems().setAll(all.stream().filter(v->v.startsWith("—")||Objects.equals(v,chosen)||searchKey(v).contains(q)).toList());select.setValue(select.getItems().contains(chosen)?chosen:select.getItems().get(0));});
        selector=new VBox(5,search,select);
      }
      return new UiField(label,selector,select,()->{
        String value=select.getValue();return value==null||value.startsWith("—")?"":value.split(" — ",2)[0];
      },optional);
    }
    if(low.contains("password")){
      PasswordField password=new PasswordField();password.setText(current);password.setPromptText("Enter Password");
      password.setMaxWidth(Double.MAX_VALUE);
      FxPasswordInput passwordInput=new FxPasswordInput(password);
      return new UiField(label,passwordInput,password,password::getText,optional);
    }
    TextField value=new TextField(current);value.setPromptText(viLabel(label));value.setMaxWidth(Double.MAX_VALUE);
    if(low.equals("computer code"))value.setPromptText("PM-202-01");
    if(low.startsWith("ticket code"))value.setPromptText("SC-2026-0005");
    if(low.equals("student code"))value.setPromptText("HV26-0106");
    if(low.equals("instructor code"))value.setPromptText("INS-JAVA-01");
    if(low.equals("technology code"))value.setPromptText("JAVA or DOTNET");
    if(low.equals("batch code"))value.setPromptText("JAVA-1126-D");
    if(low.equals("technology name"))value.setPromptText("Java Programming");
    return new UiField(label,value,value,value::getText,optional);
  }
  private static String searchKey(String s){return java.text.Normalizer.normalize(s.toLowerCase(Locale.ROOT),java.text.Normalizer.Form.NFD).replaceAll("\\p{M}+","").replace('đ','d').strip();}
  private static void preparePicker(DatePicker picker){
    picker.setShowWeekNumbers(false);
    picker.setEditable(false); // users select a date; no fragile text parsing
    picker.setPromptText("Select Date");
    picker.setConverter(new StringConverter<>(){
      @Override public String toString(LocalDate d){return d==null?"":VI_DATE.format(d);}
      @Override public LocalDate fromString(String s){return s==null||s.isBlank()?null:LocalDate.parse(s,VI_DATE.withResolverStyle(java.time.format.ResolverStyle.STRICT));}
    });
  }
  private static ComboBox<String> numberList(int first,int last,int selected){
    ComboBox<String> list=new ComboBox<>();
    for(int n=first;n<=last;n++)list.getItems().add(String.format("%02d",n));
    list.getSelectionModel().select(String.format("%02d",Math.max(first,Math.min(last,selected))));
    // A dedicated button cell makes the selected value visible even when the
    // default ComboBox skin allocates little space next to its arrow button.
    list.setButtonCell(new ListCell<>(){
      @Override protected void updateItem(String item,boolean empty){
        super.updateItem(item,empty);
        setText(empty||item==null?"--":item);
        setStyle("-fx-text-fill: #30242A; -fx-font-weight: bold; -fx-font-size: 15px; -fx-alignment: CENTER_LEFT;");
      }
    });
    list.setMaxWidth(120);
    return list;
  }
  /** Display preview only. Never creates a session or writes to MySQL. */
  private static void updateWeeklyPreview(Label target,UiField batch,UiField weekday){
    try{
      if(batch.value().isBlank()||weekday.value().isBlank()){
        target.setText("Select a class and weekday to see actual dates during the course.");return;
      }
      int day=Integer.parseInt(weekday.value());
      if(day<1||day>7){target.setText("Invalid weekday.");return;}
      try(Connection connection=Database.open()){
        Map<String,Object> row=Database.one(connection,
          "SELECT batch_code,start_date,end_date FROM batches WHERE batch_id=?",Long.parseLong(batch.value()));
        if(row==null){target.setText("Class not found.");return;}
        LocalDate start=LocalDate.parse(String.valueOf(row.get("start_date")).substring(0,10));
        LocalDate end=LocalDate.parse(String.valueOf(row.get("end_date")).substring(0,10));
        String weekdayName=List.of("Monday","Tuesday","Wednesday","Thursday","Friday","Saturday","Sunday").get(day-1);
        LocalDate occurrence=start.with(TemporalAdjusters.nextOrSame(DayOfWeek.of(day)));
        List<String> examples=new ArrayList<>();int total=0;
        LocalDate first=null;
        while(!occurrence.isAfter(end) && total<1000){
          if(first==null)first=occurrence;
          if(examples.size()<5)examples.add(VI_DATE.format(occurrence));
          occurrence=occurrence.plusWeeks(1);total++;
        }
        if(total==0){target.setText("Class "+row.get("batch_code")+" has no "+weekdayName+" between "
          +VI_DATE.format(start)+" and "+VI_DATE.format(end)+". Choose another weekday.");return;}
        int week=first.get(WeekFields.ISO.weekOfWeekBasedYear());
        int weekYear=first.get(WeekFields.ISO.weekBasedYear());
        target.setText("RECURRING WEEKLY SCHEDULE • "+weekdayName+"\n"
          +"Course: "+VI_DATE.format(start)+" – "+VI_DATE.format(end)+" ("+total+" class days)\n"
          +"First dates: "+String.join(", ",examples)+(total>examples.size()?", ...":"")+"\n"
          +"First date: "+VI_DATE.format(first)+" (week "+week+"/"+weekYear+").");
      }
    }catch(Exception ex){target.setText("Could not load scheduled dates: "+message(ex));}
  }
  private static List<String> options(String lower){
    if(lower.contains("true/false"))return List.of("true","false");
    if(lower.contains("track fast_track"))return List.of("FAST_TRACK","NORMAL_TRACK","SLOW_TRACK");
    if(lower.contains("severity low/"))return List.of("LOW","MEDIUM","HIGH","CRITICAL");
    if(lower.contains("role code administrator/"))return List.of("ADMINISTRATOR","TRAINING_STAFF","INSTRUCTOR","TECHNICAL_STAFF");
    if(lower.contains("status present/"))return List.of("PRESENT","ABSENT","LATE","EXCUSED");
    if(lower.contains("status working/"))return List.of("WORKING","FAULTY","UNDER_MAINTENANCE");
    if(lower.contains("status active/maintenance/"))return List.of("ACTIVE","MAINTENANCE","INACTIVE");
    if(lower.contains("status planned/"))return List.of("PLANNED","OPEN","IN_PROGRESS","COMPLETED","CANCELLED");
    if(lower.contains("status active/inactive"))return List.of("ACTIVE","INACTIVE");
    return null;
  }
  /** Invalid values never reach Service; Service still enforces all business rules. */
  private static String validate(List<UiField> fields){
    Map<String,String> data=new HashMap<>();
    for(UiField field:fields){
      String val=field.value(),low=field.label.toLowerCase(Locale.ROOT);
      if(val.isBlank()&&!field.optional)return bad(field,"Required field: "+viLabel(field.label));
      if(val.isBlank())continue;
      if(low.equals("email")||low.contains(" email")){
        if(!val.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"))return bad(field,"Invalid email format.");
      }
      if(low.equals("national id")&& !val.matches("\\d{9}|\\d{12}"))return bad(field,"National ID must have 9 or 12 digits.");
      if(low.equals("phone")&&!val.matches("\\+?[0-9][0-9 .-]{7,19}"))return bad(field,"Invalid phone number.");
      if(low.equals("capacity")||low.equals("maximum students")||low.contains("cpu cores")){
        try{if(Integer.parseInt(val)<=0)return bad(field,"Value must be greater than 0: "+viLabel(field.label));}
        catch(NumberFormatException ex){return bad(field,"Enter a valid integer: "+viLabel(field.label));}
      }
      if(low.contains("ram gb")||low.contains("storage gb")){
        try{if(Double.parseDouble(val)<=0)return bad(field,"Value must be greater than 0.");}
        catch(NumberFormatException ex){return bad(field,"Enter a valid number.");}
      }
      if(low.startsWith("birth date")){
        try{if(!LocalDate.parse(val).isBefore(LocalDate.now().minusYears(10)))return bad(field,"Student must be older than 10 years.");}
        catch(java.time.format.DateTimeParseException ex){return bad(field,"Invalid date of birth. Use dd/MM/yyyy.");}
      }
      if(low.startsWith("start date")||low.startsWith("end date")||low.startsWith("start yyyy")||low.startsWith("end yyyy")||low.startsWith("start time")||low.startsWith("end time")){
        data.put(low.startsWith("start")?"start":"end",val);
      }
    }
    String start=data.get("start"),end=data.get("end");
    if(start!=null&&end!=null&&start.compareTo(end)>=0){
      // Date ranges may start and end on the same date, unlike timestamps/time shifts.
      boolean dateOnly=start.length()==10&&end.length()==10;
      if(!dateOnly||start.compareTo(end)>0)return "End date/time must be later than start date/time.";
    }
    return null;
  }
  private static String bad(UiField field,String message){
    field.control.setStyle("-fx-border-color: #D92D20; -fx-border-radius: 5;");
    field.control.requestFocus();return message;
  }
  /** Titles shown to users. The original title is still used by form validation. */
  private static String viTitle(String raw){
    if(raw.startsWith("Transition "))return "Change ticket status: " + raw.substring("Transition ".length());
    String translated=Map.ofEntries(
      Map.entry("Add student","Add Student"),
      Map.entry("Edit student","Edit Student"),
      Map.entry("Enroll a student","Enroll Student in Class"),
      Map.entry("New technology","Add Training Technology"),
      Map.entry("Edit technology","Edit Training Technology"),
      Map.entry("Edit batch","Edit Class"),
      Map.entry("Add weekly shift (Monday 1 – Sunday 7)","Add Weekly Shift"),
      Map.entry("New instructor","Add Instructor"),
      Map.entry("Edit instructor","Edit Instructor"),
      Map.entry("Add instructor qualification","Add Instructor Qualification"),
      Map.entry("Assign instructor","Assign Instructor"),
      Map.entry("Create practical session","Create Practical Session"),
      Map.entry("Change session time","Reschedule Practical Session"),
      Map.entry("Cancel session","Cancel Practical Session"),
      Map.entry("New laboratory","Add Computer Lab"),
      Map.entry("Edit laboratory","Edit Computer Lab"),
      Map.entry("Register computer","Add Computer"),
      Map.entry("Update computer","Edit Computer"),
      Map.entry("Move computer to lab","Assign / Move Computer to Lab"),
      Map.entry("Report equipment incident","Report Computer Incident"),
      Map.entry("Create user account","Create Account"),
      Map.entry("Update user account","Edit Account"),
      Map.entry("Report filter (blank = no filter)","Filter Report Data")
    ).get(raw);
    return translated!=null?translated:raw;
  }

  /** UI-only translation: keep original English keys for validation and database pickers. */
  private static String viLabel(String raw){
    String s=raw.toLowerCase(Locale.ROOT);
    if(s.equals("cpu model"))return "CPU Model";
    if(s.equals("operating system"))return "Operating System";
    if(s.startsWith("ticket code"))return "Ticket Code (Unique)";
    if(s.equals("movement reason"))return "Reason for Moving Computer";
    if(s.startsWith("resolution summary"))return "Resolution Result";
    if(s.startsWith("repair actions"))return "Repair Work";
    if(s.equals("cancellation reason"))return "Reason for Cancelling Session";
    if(s.equals("contains text"))return "Search Keyword";
    if(s.startsWith("from date"))return "From Date";
    if(s.startsWith("to date"))return "To Date";
    if(s.equals("reason / note"))return "Reason / Notes";
    if(s.equals("assigned technical staff user id (blank = keep)"))return "Assigned Technician (blank: unchanged)";
    if(s.equals("change reason"))return "Reason for Change";
    if(s.equals("reason"))return "Reason";
    if(s.equals("username")||s.equals("admin username"))return "Username";
    if(s.equals("password")||s.equals("admin password"))return "Password";
    if(s.equals("confirm password"))return "Confirm Password";
    if(s.equals("full name"))return "Full Name";
    if(s.equals("student code"))return "Student Code";
    if(s.equals("instructor code"))return "Instructor Code";
    if(s.equals("batch code"))return "Class Code";
    if(s.equals("technology code"))return "Technology Code";
    if(s.equals("technology name"))return "Technology Name";
    if(s.equals("laboratory code"))return "Lab Code";
    if(s.equals("computer code"))return "Computer Code";
    if(s.equals("software code"))return "Software Code";
    if(s.equals("national id"))return "National ID";
    if(s.equals("email"))return "Email";
    if(s.equals("phone"))return "Phone Number";
    if(s.startsWith("birth date"))return s.contains("optional")?"Date of Birth (Optional)":"Date of Birth";
    if(s.equals("description"))return "Description";
    if(s.equals("title"))return "Title";
    if(s.equals("name"))return "Name";
    if(s.equals("location"))return "Lab Location";
    if(s.equals("capacity"))return "Capacity";
    if(s.equals("maximum students"))return "Maximum Enrollment";
    if(s.startsWith("role code"))return "Account Role";
    if(s.contains("status")&&s.contains("/"))return "Status";
    if(s.startsWith("track"))return "Class Type";
    if(s.startsWith("severity"))return "Incident Severity";
    if(s.startsWith("active?")||s.contains("active true/false"))return "Active";
    if(s.contains("student id"))return "Student";
    if(s.contains("batch id"))return "Class";
    if(s.contains("instructor id"))return "Instructor";
    if(s.contains("technology id"))return "Technology";
    if(s.contains("session id"))return "Practical Session";
    if(s.contains("lab id")||s.contains("laboratory id"))return "Computer Lab";
    if(s.contains("computer id"))return "Computer";
    if(s.contains("software id"))return "Select Software (ID)";
    if(s.contains("user id")||s.contains("account id"))return "Account";
    if(s.contains("weekday 1-7"))return "Weekday (repeats weekly)";
    if(s.startsWith("start time"))return "Start Time";
    if(s.startsWith("end time"))return "End Time";
    if(s.startsWith("start date"))return "Start Date";
    if(s.startsWith("end date"))return "End Date";
    if(s.startsWith("start "))return "Start Date & Time";
    if(s.startsWith("end "))return "End Date & Time";
    if(s.equals("change reason")||s.equals("reason"))return "Reason for Change";
    if(s.startsWith("minimum ram"))return "Minimum RAM (GB)";
    if(s.startsWith("minimum storage"))return "Minimum Storage (GB)";
    if(s.contains("cpu cores"))return "CPU Cores";
    if(s.contains("ram gb"))return "RAM (GB)";
    if(s.contains("storage gb"))return "Disk Capacity (GB)";
    if(s.startsWith("current password"))return "Current Password";
    if(s.startsWith("new password"))return "New Password";
    return raw;
  }
  private static String lookupType(String label){
    if(!label.contains("id")||label.contains("national id"))return null;
    if(label.contains("student"))return "student";
    if(label.contains("batch"))return "batch";
    if(label.contains("instructor"))return "instructor";
    if(label.contains("technology"))return "technology";
    if(label.contains("lab"))return "lab";
    if(label.contains("session"))return "session";
    if(label.contains("computer"))return "computer";
    if(label.contains("software"))return "software";
    if(label.contains("user")||label.contains("account")||label.contains("technician"))return "user";
    return null;
  }
}
