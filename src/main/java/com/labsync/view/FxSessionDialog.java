package com.labsync.view;

import com.labsync.dao.Database;
import com.labsync.service.SchedulingService;
import com.labsync.service.DomainChecks;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Screen;
import java.sql.Connection;
import java.sql.Timestamp;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** One date, a weekly shift and a bounded time interval; service rechecks every write. */
final class FxSessionDialog {
  private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("dd/MM/uuuu");
  private static final DateTimeFormatter TIME=DateTimeFormatter.ofPattern("HH:mm");
  private record ClassChoice(long id,String code,String teacher,LocalDate first,LocalDate last,String status,String blocked){
    public String toString(){return code+" • "+status+(blocked.isEmpty()?"":" • Locked: "+blocked);}
  }
  private record Shift(int day,LocalTime start,LocalTime end){public String toString(){return TIME.format(start)+" – "+TIME.format(end);}}
  private record Existing(long id,long batch,long teacher,LocalDateTime start,LocalDateTime end,String code){}
  private static Label label(String text){Label l=new Label(text);l.setWrapText(true);return l;}
  private static LocalTime parse(TextField field){try{return LocalTime.parse(field.getText().strip(),TIME.withResolverStyle(java.time.format.ResolverStyle.STRICT));}catch(Exception ex){throw new IllegalArgumentException("Enter a valid time as HH:mm, e.g. 07:30.");}}
  private static LocalDate firstDate(ClassChoice b,List<Shift> shifts){LocalDate d=b.first().isAfter(LocalDate.now())?b.first():LocalDate.now();for(int i=0;i<7&&!d.isAfter(b.last());i++,d=d.plusDays(1)){LocalDate day=d;if(shifts.stream().anyMatch(s->s.day()==day.getDayOfWeek().getValue()&&day.atTime(s.end()).isAfter(LocalDateTime.now())))return day;}return null;}
  static Optional<LocalDate> show(Long editId)throws Exception{
    if(editId!=null)SchedulingService.checkSessionEditable(editId);
    List<ClassChoice> classes=new ArrayList<>();Map<Long,List<Shift>> shifts=new HashMap<>();Map<Long,Long> teachers=new HashMap<>();List<Existing> events=new ArrayList<>();Map<String,Object> old=null;
    try(Connection c=Database.open()){
      if(editId!=null){old=Database.one(c,"SELECT * FROM practical_sessions WHERE session_id=?",editId);Database.check(old!=null,"Session not found.");}
      for(var r:Database.rows(c,"SELECT batch_id,weekday,start_time,end_time FROM batch_weekly_schedules ORDER BY weekday,start_time"))shifts.computeIfAbsent(Database.id(r,"batch_id"),x->new ArrayList<>()).add(new Shift(((Number)r.get("weekday")).intValue(),LocalTime.parse(Database.str(r,"start_time")),LocalTime.parse(Database.str(r,"end_time"))));
      for(var r:Database.rows(c,"SELECT b.batch_id,b.batch_code,b.start_date,b.end_date,b.status,i.instructor_id,i.full_name,i.status AS instructor_status FROM batches b LEFT JOIN instructor_assignments a ON a.batch_id=b.batch_id AND a.ended_at IS NULL LEFT JOIN instructors i ON i.instructor_id=a.instructor_id ORDER BY b.batch_code")){
        long id=Database.id(r,"batch_id");if(old!=null&&id!=Database.id(old,"batch_id"))continue;String state=Database.str(r,"status"),why="";LocalDate first=LocalDate.parse(Database.str(r,"start_date")),last=LocalDate.parse(Database.str(r,"end_date"));
        if(!Set.of("OPEN","IN_PROGRESS").contains(state))why="Class must be Open or In Progress";else if(last.isBefore(LocalDate.now()))why="Course ended";else if(r.get("instructor_id")==null)why="No assigned instructor";else if(!"ACTIVE".equals(Database.str(r,"instructor_status")))why="Instructor inactive";else if(shifts.getOrDefault(id,List.of()).isEmpty())why="No weekly shifts";
        if(r.get("instructor_id")!=null)teachers.put(id,Database.id(r,"instructor_id"));classes.add(new ClassChoice(id,Database.str(r,"batch_code"),Database.str(r,"full_name"),first,last,state,why));
      }
      for(var r:Database.rows(c,"SELECT s.session_id,s.batch_id,s.instructor_id,s.start_at,s.end_at,b.batch_code FROM practical_sessions s JOIN batches b ON b.batch_id=s.batch_id WHERE s.status<>'CANCELLED' AND s.end_at>=CURRENT_DATE ORDER BY s.start_at"))events.add(new Existing(Database.id(r,"session_id"),Database.id(r,"batch_id"),Database.id(r,"instructor_id"),((Timestamp)r.get("start_at")).toLocalDateTime(),((Timestamp)r.get("end_at")).toLocalDateTime(),Database.str(r,"batch_code")));
    }
    Dialog<LocalDate> dialog=new Dialog<>();FxDialogs.style(dialog);dialog.setTitle("LabSync • "+(editId==null?"Create Practical Session":"Reschedule Practical Session"));dialog.setHeaderText("Select a class, practice date and weekly shift. Locked classes remain visible.");dialog.setResizable(true);dialog.getDialogPane().getStyleClass().add("modern-dialog");ButtonType save=new ButtonType("Save & View Timetable",ButtonBar.ButtonData.OK_DONE);dialog.getDialogPane().getButtonTypes().addAll(save,ButtonType.CANCEL);Button saveButton=(Button)dialog.getDialogPane().lookupButton(save);
    TextField search=new TextField();search.setPromptText("Search class code, instructor or status...");FilteredList<ClassChoice> filtered=new FilteredList<>(FXCollections.observableArrayList(classes),x->true);ComboBox<ClassChoice> batch=new ComboBox<>(filtered);batch.setPromptText("Select class");batch.setMaxWidth(Double.MAX_VALUE);batch.setVisibleRowCount(9);
    search.textProperty().addListener((o,a,b)->{batch.setValue(null);String q=b.strip().toLowerCase(Locale.ROOT);filtered.setPredicate(x->(x.toString()+" "+x.teacher()).toLowerCase(Locale.ROOT).contains(q));if(filtered.size()==1)batch.setValue(filtered.get(0));});
    Label info=label("Select a class."),preview=label(""),issue=label("");info.getStyleClass().add("form-label");issue.getStyleClass().add("form-error");
    DatePicker date=new DatePicker();date.setEditable(false);date.setMaxWidth(Double.MAX_VALUE);date.setPromptText("Choose a valid practice date");
    ComboBox<Shift> shift=new ComboBox<>();shift.setPromptText("Select a weekly shift");shift.setMaxWidth(Double.MAX_VALUE);
    TextField start=new TextField(),end=new TextField();start.setPromptText("HH:mm");end.setPromptText("HH:mm");
    TextArea reason=new TextArea();reason.setPromptText("Reason for changing this session (1–500 characters)");reason.setPrefRowCount(2);reason.setWrapText(true);
    ListView<String> existing=new ListView<>();existing.setPrefHeight(105);existing.setPlaceholder(label("No existing class/instructor sessions on this date"));
    GridPane times=new GridPane();times.setHgap(12);times.setVgap(5);for(int i=0;i<2;i++){ColumnConstraints col=new ColumnConstraints();col.setPercentWidth(50);col.setHgrow(Priority.ALWAYS);times.getColumnConstraints().add(col);}times.add(label("Start time (HH:mm)"),0,0);times.add(label("End time (HH:mm)"),1,0);times.add(start,0,1);times.add(end,1,1);
    Runnable validate=()->{String problem="";ClassChoice b=batch.getValue();LocalDate d=date.getValue();Shift sh=shift.getValue();try{Database.check(b!=null,"Select a class.");Database.check(b.blocked().isEmpty(),b.blocked());Database.check(d!=null&&sh!=null,"Select a practice date and weekly shift.");LocalTime st=parse(start),en=parse(end);LocalDateTime a=d.atTime(st),z=d.atTime(en);DomainChecks.requireSessionWindow(a,z,b.first(),b.last());Database.check(a.isAfter(LocalDateTime.now()),"Start time must be in the future.");Database.check(sh.day()==d.getDayOfWeek().getValue()&&!st.isBefore(sh.start())&&!en.isAfter(sh.end()),"Times must be within the selected weekly shift.");for(Existing x:events)if(!Objects.equals(editId,x.id())&&(x.batch()==b.id()||Objects.equals(teachers.get(b.id()),x.teacher()))&&DomainChecks.overlaps(a,z,x.start(),x.end()))throw new IllegalArgumentException("Overlaps "+x.code()+" "+TIME.format(x.start())+"–"+TIME.format(x.end()));if(editId!=null)Database.check(!reason.getText().isBlank()&&reason.getText().strip().length()<=500,"Enter a change reason (1–500 characters).");preview.setText(DATE.format(d)+" • "+TIME.format(st)+"–"+TIME.format(en)+" • "+Duration.between(a,z).toMinutes()+" minutes • "+b.teacher());}catch(Exception ex){problem=FxDialogs.message(ex);preview.setText(problem);}saveButton.setDisable(!problem.isEmpty());};
    Runnable onDate=()->{ClassChoice b=batch.getValue();LocalDate d=date.getValue();shift.getItems().clear();existing.getItems().clear();start.clear();end.clear();if(b!=null&&d!=null&&b.blocked().isEmpty()&&!d.isBefore(b.first())&&!d.isAfter(b.last())&&!d.isBefore(LocalDate.now())){shift.getItems().setAll(shifts.getOrDefault(b.id(),List.of()).stream().filter(s->s.day()==d.getDayOfWeek().getValue()).toList());for(Existing x:events)if(!Objects.equals(editId,x.id())&&x.start().toLocalDate().equals(d)&&(x.batch()==b.id()||Objects.equals(teachers.get(b.id()),x.teacher())))existing.getItems().add(TIME.format(x.start())+"–"+TIME.format(x.end())+" • "+x.code());if(shift.getItems().size()==1)shift.getSelectionModel().selectFirst();}validate.run();};
    shift.valueProperty().addListener((o,a,b)->{if(b!=null){start.setText(TIME.format(b.start()));end.setText(TIME.format(b.end()));}validate.run();});
    date.setDayCellFactory(dp->new DateCell(){@Override public void updateItem(LocalDate d,boolean empty){super.updateItem(d,empty);ClassChoice b=batch.getValue();setDisable(empty||d==null||b==null||!b.blocked().isEmpty()||d.isBefore(LocalDate.now())||d.isBefore(b.first())||d.isAfter(b.last())||shifts.getOrDefault(b.id(),List.of()).stream().noneMatch(s->s.day()==d.getDayOfWeek().getValue()));}});
    date.valueProperty().addListener((o,a,b)->onDate.run());start.textProperty().addListener((o,a,b)->validate.run());end.textProperty().addListener((o,a,b)->validate.run());reason.textProperty().addListener((o,a,b)->validate.run());
    batch.valueProperty().addListener((o,a,b)->{date.setValue(null);boolean locked=b==null||!b.blocked().isEmpty();date.setDisable(locked);shift.setDisable(locked);start.setDisable(locked);end.setDisable(locked);info.setText(b==null?"Select a class.":b.code()+" • "+(locked?b.blocked():b.teacher()+" • "+DATE.format(b.first())+" – "+DATE.format(b.last())));if(!locked)date.setValue(firstDate(b,shifts.getOrDefault(b.id(),List.of())));onDate.run();});
    VBox body=new VBox(9,label("1. Class"),search,batch,info,new Separator(),label("2. Practice date"),date,label("Weekly shift"),shift,times,label("Existing sessions for class / instructor"),existing,label("3. Review before saving"),preview,issue);if(editId!=null)body.getChildren().addAll(label("Change reason"),reason);body.setPadding(new Insets(12));
    existing.setMaxHeight(Double.MAX_VALUE);VBox.setVgrow(existing,Priority.ALWAYS);
    ScrollPane scroll=new ScrollPane(body);scroll.setFitToWidth(true);scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);var screen=FxDialogs.activeScreenBounds();scroll.setPrefViewportHeight(Math.min(590,Math.max(180,screen.getHeight()-220)));dialog.getDialogPane().setPrefWidth(Math.min(screen.getWidth()>=1600?760:650,screen.getWidth()-50));dialog.getDialogPane().setContent(scroll);
    if(old!=null){Database.check(!classes.isEmpty(),"Class not found.");batch.setValue(classes.get(0));batch.setDisable(true);search.setVisible(false);search.setManaged(false);LocalDateTime st=((Timestamp)old.get("start_at")).toLocalDateTime(),en=((Timestamp)old.get("end_at")).toLocalDateTime();date.setValue(st.toLocalDate());for(Shift sh:shift.getItems())if(!st.toLocalTime().isBefore(sh.start())&&!en.toLocalTime().isAfter(sh.end())){shift.setValue(sh);break;}start.setText(TIME.format(st));end.setText(TIME.format(en));}else if(classes.size()==1)batch.setValue(classes.get(0));
    validate.run();dialog.getDialogPane().lookupButton(save).addEventFilter(ActionEvent.ACTION,e->{issue.setText("");try{ClassChoice b=batch.getValue();LocalDate d=date.getValue();String st=d.atTime(parse(start)).toString(),en=d.atTime(parse(end)).toString();if(editId==null)SchedulingService.session(b.id(),st,en);else SchedulingService.editSession(editId,st,en,false,reason.getText().strip());}catch(Exception ex){issue.setText(FxDialogs.message(ex));scroll.setVvalue(1);e.consume();}});dialog.setResultConverter(button->button==save?date.getValue():null);return dialog.showAndWait();
  }
}
