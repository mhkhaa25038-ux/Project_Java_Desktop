package com.labsync.view;

import com.labsync.dao.Database;
import com.labsync.service.SchedulingService;
import com.labsync.service.DomainChecks;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.sql.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

/** Select several real dates/weekly shifts, then commit the selected sessions in one transaction. */
final class FxBatchSessionDialog {
  private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("EEE dd/MM/yyyy",Locale.ENGLISH), TIME=DateTimeFormatter.ofPattern("HH:mm");
  private record Batch(long id,String code,String teacher,LocalDate first,LocalDate last,String reason){public String toString(){return code+" · "+teacher+(reason.isEmpty()?"":" · Locked: "+reason);}}
  private record Shift(int day,LocalTime start,LocalTime end){}
  private record Event(long batch,long teacher,LocalDateTime start,LocalDateTime end,String code){}
  private record Row(CheckBox check,LocalDate date,Shift shift,ComboBox<LocalTime> start,ComboBox<LocalTime> end,Label state){}
  private static Label label(String t){Label l=new Label(t);l.setWrapText(true);return l;}
  private static ComboBox<LocalTime> times(Shift s,LocalTime selected){ComboBox<LocalTime> c=new ComboBox<>();for(LocalTime t=s.start();!t.isAfter(s.end());){c.getItems().add(t);LocalTime n=t.plusMinutes(15);if(!n.isAfter(t)||n.isAfter(s.end()))break;t=n;}if(!c.getItems().contains(s.end()))c.getItems().add(s.end());c.setValue(selected);c.setMaxWidth(Double.MAX_VALUE);return c;}
  static Optional<LocalDate> show()throws Exception{
    List<Batch> batches=new ArrayList<>();Map<Long,List<Shift>> shifts=new HashMap<>();Map<Long,Long> teachers=new HashMap<>();List<Event> events=new ArrayList<>();
    try(Connection c=Database.open()){
      for(var r:Database.rows(c,"SELECT batch_id,weekday,start_time,end_time FROM batch_weekly_schedules ORDER BY weekday,start_time"))shifts.computeIfAbsent(Database.id(r,"batch_id"),x->new ArrayList<>()).add(new Shift(((Number)r.get("weekday")).intValue(),LocalTime.parse(Database.str(r,"start_time")),LocalTime.parse(Database.str(r,"end_time"))));
      for(var r:Database.rows(c,"SELECT b.batch_id,b.batch_code,b.start_date,b.end_date,b.status,i.instructor_id,i.full_name,i.status AS instructor_status FROM batches b LEFT JOIN instructor_assignments a ON a.batch_id=b.batch_id AND a.ended_at IS NULL LEFT JOIN instructors i ON i.instructor_id=a.instructor_id ORDER BY b.batch_code")){
        long id=Database.id(r,"batch_id");LocalDate first=LocalDate.parse(Database.str(r,"start_date")),last=LocalDate.parse(Database.str(r,"end_date"));String why="";
        if(!Set.of("OPEN","IN_PROGRESS").contains(Database.str(r,"status")))why="Class not Open/In Progress";else if(last.isBefore(LocalDate.now()))why="Course ended";else if(r.get("instructor_id")==null)why="No instructor";else if(!"ACTIVE".equals(Database.str(r,"instructor_status")))why="Inactive instructor";else if(shifts.getOrDefault(id,List.of()).isEmpty())why="No weekly shifts";
        if(r.get("instructor_id")!=null)teachers.put(id,Database.id(r,"instructor_id"));batches.add(new Batch(id,Database.str(r,"batch_code"),Database.str(r,"full_name"),first,last,why));}
      for(var r:Database.rows(c,"SELECT s.batch_id,s.instructor_id,s.start_at,s.end_at,b.batch_code FROM practical_sessions s JOIN batches b ON b.batch_id=s.batch_id WHERE s.status<>'CANCELLED' AND s.end_at>=CURRENT_DATE ORDER BY s.start_at"))events.add(new Event(Database.id(r,"batch_id"),Database.id(r,"instructor_id"),((Timestamp)r.get("start_at")).toLocalDateTime(),((Timestamp)r.get("end_at")).toLocalDateTime(),Database.str(r,"batch_code")));
    }
    Dialog<LocalDate> dialog=new Dialog<>();FxDialogs.style(dialog);dialog.setTitle("LabSync • Create Practical Sessions");dialog.setHeaderText("Select a class and tick the practice dates you want to create.");dialog.setResizable(true);dialog.getDialogPane().getStyleClass().add("modern-dialog");ButtonType save=new ButtonType("Save Selected Sessions",ButtonBar.ButtonData.OK_DONE);dialog.getDialogPane().getButtonTypes().addAll(save,ButtonType.CANCEL);Button saveButton=(Button)dialog.getDialogPane().lookupButton(save);
    TextField search=new TextField();search.setPromptText("Search class code or instructor...");FilteredList<Batch> filtered=new FilteredList<>(FXCollections.observableArrayList(batches));ComboBox<Batch> batch=new ComboBox<>(filtered);batch.setPromptText("Select class");batch.setMaxWidth(Double.MAX_VALUE);search.textProperty().addListener((o,a,b)->{batch.setValue(null);filtered.setPredicate(x->x.toString().toLowerCase(Locale.ROOT).contains(b.strip().toLowerCase(Locale.ROOT)));if(filtered.size()==1)batch.setValue(filtered.get(0));});
    Label info=label("Select a class."),summary=label("No sessions selected."),error=label("");error.getStyleClass().add("form-error");DatePicker week=new DatePicker(LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)));week.setEditable(false);Button prev=new Button("‹ Previous"),next=new Button("Next ›"),all=new Button("Select available"),clear=new Button("Clear");Label weekLabel=label("");FlowPane weekBar=new FlowPane(8,8,prev,week,next,weekLabel);
    VBox list=new VBox(6);list.setPadding(new Insets(0,10,0,10));
    List<Row> rows=new ArrayList<>();
    java.util.function.Function<Row,String> problem=r->{Batch b=batch.getValue();if(b==null||!b.reason().isEmpty())return "Class locked";if(r.start().getValue()==null||r.end().getValue()==null)return "Choose times";LocalDateTime a=r.date().atTime(r.start().getValue()),z=r.date().atTime(r.end().getValue());if(!a.isBefore(z))return "End must follow start";if(!a.isAfter(LocalDateTime.now()))return "Already started / past";if(r.date().isBefore(b.first())||r.date().isAfter(b.last()))return "Outside course dates";for(Event x:events)if((x.batch()==b.id()||Objects.equals(teachers.get(b.id()),x.teacher()))&&DomainChecks.overlaps(a,z,x.start(),x.end()))return "Busy: "+x.code()+" "+TIME.format(x.start())+"–"+TIME.format(x.end());return "";};
    Runnable validate=()->{int count=0;boolean valid=true;for(Row r:rows){String p=problem.apply(r);r.state().setText(p.isEmpty()?"Available":p);r.state().setStyle(p.isEmpty()?"-fx-text-fill:#166534;":"-fx-text-fill:#9F2637;");if(r.check().isSelected()){count++;if(!p.isEmpty())valid=false;}}summary.setText(count+" selected · "+(valid?"Ready to save":"Correct or uncheck conflicting slots")+". Student conflicts are checked again on save.");saveButton.setDisable(count==0||!valid);};
    Runnable rebuild=()->{
      rows.clear();list.getChildren().clear();
      Batch b=batch.getValue();
      LocalDate mon=week.getValue()==null?LocalDate.now():week.getValue().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
      weekLabel.setText(mon+" — "+mon.plusDays(6));
      info.setText(b==null?"Select a class.":b.reason().isEmpty()?b.code()+" · "+b.first()+" to "+b.last():"Locked: "+b.reason());
      if(b!=null&&b.reason().isEmpty()){
        // Show only dates with configured shifts, not seven mostly empty cards.
        for(int i=0;i<7;i++){
          LocalDate day=mon.plusDays(i);
          List<Shift> dayShifts=new ArrayList<>();
          for(Shift sh:shifts.getOrDefault(b.id(),List.of()))if(sh.day()==i+1)dayShifts.add(sh);
          if(dayShifts.isEmpty())continue;
          VBox group=new VBox(5);
          group.setPadding(new Insets(8));
          group.setStyle("-fx-background-color:#FFFFFF;-fx-background-radius:8;-fx-border-color:#E6D9DD;-fx-border-radius:8;");
          Label heading=label(DATE.format(day));heading.getStyleClass().add("form-label");
          group.getChildren().add(heading);
          for(Shift sh:dayShifts){
            CheckBox check=new CheckBox("Create");
            ComboBox<LocalTime> st=times(sh,sh.start()),en=times(sh,sh.end());
            Label state=label("");
            Row r=new Row(check,day,sh,st,en,state);rows.add(r);
            HBox line=new HBox(8,check,st,label("to"),en);line.setAlignment(Pos.CENTER_LEFT);
            HBox.setHgrow(st,Priority.ALWAYS);HBox.setHgrow(en,Priority.ALWAYS);
            group.getChildren().addAll(line,state);
            check.selectedProperty().addListener((o,a,z)->validate.run());
            st.valueProperty().addListener((o,a,z)->validate.run());
            en.valueProperty().addListener((o,a,z)->validate.run());
            if(day.isBefore(b.first())||day.isAfter(b.last())||day.atTime(sh.end()).isBefore(LocalDateTime.now())){
              check.setDisable(true);st.setDisable(true);en.setDisable(true);
            }
          }
          list.getChildren().add(group);
        }
        if(list.getChildren().isEmpty())list.getChildren().add(label("No weekly shifts on the selected week."));
      }
      if(b==null)list.getChildren().add(label("Select a class to display its practice dates."));
      validate.run();
      FxDialogs.growDialogToContent(dialog);
    };
    batch.valueProperty().addListener((o,a,b)->{if(b!=null&&b.first().isAfter(LocalDate.now()))week.setValue(b.first().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)));rebuild.run();});week.valueProperty().addListener((o,a,b)->rebuild.run());prev.setOnAction(e->week.setValue(week.getValue().minusWeeks(1)));next.setOnAction(e->week.setValue(week.getValue().plusWeeks(1)));all.setOnAction(e->{for(Row r:rows)r.check().setSelected(!r.check().isDisabled()&&problem.apply(r).isEmpty());});clear.setOnAction(e->{for(Row r:rows)r.check().setSelected(false);});
    // Scroll the complete form on small screens; date cards are not trapped in a second viewport.
    VBox controls=new VBox(7,label("1. Class"),search,batch,info,label("2. Week and practice dates"),weekBar,new HBox(8,all,clear));
    controls.setPadding(new Insets(10,12,0,12));
    VBox footer=new VBox(4,summary,error);
    footer.setPadding(new Insets(0,12,3,12));
    VBox content=new VBox(8,controls,list,footer);
    dialog.getDialogPane().setContent(content);
    var bounds=FxDialogs.activeScreenBounds();
    dialog.getDialogPane().setPrefWidth(Math.min(bounds.getWidth()>=1600?800:685,bounds.getWidth()-64));
    if(batches.size()==1)batch.setValue(batches.get(0));rebuild.run();final LocalDate[] saved={null};saveButton.addEventFilter(javafx.event.ActionEvent.ACTION,e->{try{List<SchedulingService.SessionSlot> slots=rows.stream().filter(r->r.check().isSelected()).map(r->new SchedulingService.SessionSlot(r.date().atTime(r.start().getValue()),r.date().atTime(r.end().getValue()))).toList();SchedulingService.createSessions(batch.getValue().id(),slots);saved[0]=slots.get(0).start().toLocalDate();}catch(Exception ex){error.setText("Nothing saved: "+FxDialogs.message(ex));e.consume();}});dialog.setResultConverter(b->b==save?saved[0]:null);return dialog.showAndWait();
  }
}
