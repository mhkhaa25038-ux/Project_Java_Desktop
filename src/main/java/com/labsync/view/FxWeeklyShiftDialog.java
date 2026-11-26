package com.labsync.view;

import com.labsync.dao.Database;
import com.labsync.service.BatchService;
import com.labsync.service.TrainingValidation;
import com.labsync.service.TrainingValidation.Shift;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Screen;
import java.sql.Connection;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Select multiple weekdays at once; every checked row can have its own times. */
final class FxWeeklyShiftDialog {
  private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("dd/MM/uuuu");
  private static final String[] DAYS={"Monday","Tuesday","Wednesday","Thursday","Friday","Saturday","Sunday"};
  private record ClassChoice(long id,String code,LocalDate first,LocalDate last,String status){public String toString(){return code+"  |  "+DATE.format(first)+" – "+DATE.format(last)+"  |  "+status;}}
  private record DayRow(CheckBox check,ComboBox<LocalTime> start,ComboBox<LocalTime> end){}
  private static ComboBox<LocalTime> time(LocalTime value){
    ComboBox<LocalTime> box=new ComboBox<>();for(int h=0;h<24;h++)for(int m=0;m<60;m+=5)box.getItems().add(LocalTime.of(h,m));if(!box.getItems().contains(value)){box.getItems().add(value);FXCollections.sort(box.getItems());}box.setValue(value);box.setVisibleRowCount(12);box.setMaxWidth(Double.MAX_VALUE);
    box.setEditable(true);box.setConverter(new javafx.util.StringConverter<>(){public String toString(LocalTime t){return t==null?"":t.toString();}public LocalTime fromString(String t){try{return LocalTime.parse(t.trim());}catch(Exception ex){return null;}}});box.getEditor().setText(value.toString());return box;
  }
  private static LocalTime read(ComboBox<LocalTime> box){try{return LocalTime.parse(box.getEditor().getText().trim());}catch(Exception e){throw new IllegalArgumentException("Enter time as HH:mm, for example 07:30.");}}
  private static Label label(String text){Label l=new Label(text);l.getStyleClass().add("form-label");l.setWrapText(true);return l;}
  static void show(Long editId)throws Exception{
    if(editId!=null)BatchService.checkWeeklyEditable(editId);
    List<ClassChoice> choices=new ArrayList<>();Map<Long,List<String>> existing=new HashMap<>();Map<String,Object> editing=null;
    try(Connection c=Database.open()){
      if(editId!=null){editing=Database.one(c,"SELECT * FROM batch_weekly_schedules WHERE weekly_schedule_id=?",editId);Database.check(editing!=null,"Weekly shift not found.");}
      for(var r:Database.rows(c,"SELECT b.batch_id,b.batch_code,b.start_date,b.end_date,b.status FROM batches b WHERE ("+com.labsync.dao.TrainingLocks.WEEKLY_ADD_STATE+")='Editable' ORDER BY b.batch_code"))choices.add(new ClassChoice(Database.id(r,"batch_id"),Database.str(r,"batch_code"),LocalDate.parse(Database.str(r,"start_date")),LocalDate.parse(Database.str(r,"end_date")),Database.str(r,"status")));
      for(var r:Database.rows(c,"SELECT * FROM batch_weekly_schedules ORDER BY weekday,start_time"))existing.computeIfAbsent(Database.id(r,"batch_id"),k->new ArrayList<>()).add(DAYS[((Number)r.get("weekday")).intValue()-1]+"  "+r.get("start_time")+" – "+r.get("end_time"));
    }
    if(editId==null&&choices.isEmpty()){FxDialogs.info("No classes are available for new weekly shifts. Closed classes and classes with practical sessions are locked.");return;}
    final boolean edit=editId!=null;final Map<String,Object> old=editing;
    Dialog<Boolean> dialog=new Dialog<>();FxDialogs.style(dialog);dialog.setTitle("LabSync • Weekly Schedule");dialog.setHeaderText(edit?"Edit one weekly shift":"Create multiple weekly shifts in one step");dialog.setResizable(true);dialog.getDialogPane().getStyleClass().add("modern-dialog");
    ButtonType save=new ButtonType(edit?"Save Change":"Save Selected Days",ButtonBar.ButtonData.OK_DONE);dialog.getDialogPane().getButtonTypes().addAll(save,ButtonType.CANCEL);
    TextField search=new TextField();search.setPromptText("Search class code...");FilteredList<ClassChoice> filtered=new FilteredList<>(FXCollections.observableArrayList(choices),x->true);ComboBox<ClassChoice> batch=new ComboBox<>(filtered);batch.setPromptText("Select a class");batch.setMaxWidth(Double.MAX_VALUE);
    search.textProperty().addListener((o,a,b)->{batch.setValue(null);filtered.setPredicate(x->x.code().toLowerCase(Locale.ROOT).contains(b.strip().toLowerCase(Locale.ROOT)));if(filtered.size()==1)batch.setValue(filtered.get(0));});
    if(edit){batch.setValue(choices.stream().filter(x->x.id()==Database.id(old,"batch_id")).findFirst().orElse(null));Database.check(batch.getValue()!=null,"Class is unavailable or closed.");batch.setDisable(true);search.setVisible(false);search.setManaged(false);}
    Label existingLabel=new Label();existingLabel.setWrapText(true);existingLabel.getStyleClass().add("subtitle");
    ComboBox<LocalTime> commonStart=time(LocalTime.of(8,0)),commonEnd=time(LocalTime.of(10,0));Button apply=new Button("Apply to selected days");
    GridPane common=new GridPane();common.setHgap(8);common.setVgap(5);common.add(label("Shared start"),0,0);common.add(label("Shared end"),1,0);common.add(commonStart,0,1);common.add(commonEnd,1,1);common.add(apply,2,1);
    GridPane grid=new GridPane();grid.setHgap(12);grid.setVgap(6);grid.add(label("Select weekday"),0,0);grid.add(label("Start (HH:mm)"),1,0);grid.add(label("End (HH:mm)"),2,0);
    for(int i=0;i<3;i++){ColumnConstraints col=new ColumnConstraints();col.setHgrow(Priority.ALWAYS);col.setPercentWidth(i==0?38:31);grid.getColumnConstraints().add(col);}
    List<DayRow> days=new ArrayList<>();Label issue=new Label();issue.setWrapText(true);issue.getStyleClass().add("form-error");Label summary=label("");TextArea preview=new TextArea();preview.setEditable(false);preview.setWrapText(true);preview.setPrefRowCount(4);
    for(int i=0;i<7;i++){boolean selected=edit&&((Number)old.get("weekday")).intValue()==i+1;CheckBox check=new CheckBox(DAYS[i]);check.setSelected(selected);var st=time(selected?LocalTime.parse(Database.str(old,"start_time")):LocalTime.of(8,0));var en=time(selected?LocalTime.parse(Database.str(old,"end_time")):LocalTime.of(10,0));st.disableProperty().bind(check.selectedProperty().not());en.disableProperty().bind(check.selectedProperty().not());days.add(new DayRow(check,st,en));grid.add(check,0,i+1);grid.add(st,1,i+1);grid.add(en,2,i+1);}
    Runnable refresh=()->{ClassChoice b=batch.getValue();existingLabel.setText(b==null?"Select a class to view its existing schedule.":"Existing shifts: "+(existing.getOrDefault(b.id(),List.of()).isEmpty()?"None":String.join("  |  ",existing.get(b.id()))));if(b==null){summary.setText("Select a class.");preview.clear();return;}try{var shifts=selected(days);if(shifts.isEmpty()){summary.setText("Select at least one weekday.");preview.clear();return;}TrainingValidation.shifts(shifts,b.first(),b.last());long count=0;StringBuilder text=new StringBuilder();for(Shift s:shifts){long n=TrainingValidation.occurrences(b.first(),b.last(),s.weekday());count+=n;LocalDate d=b.first().plusDays(Math.floorMod(s.weekday()-b.first().getDayOfWeek().getValue(),7));text.append(DAYS[s.weekday()-1]).append(" ").append(s.start()).append("–").append(s.end()).append(" ( ").append(n).append(" dates ): ");for(long i=0;i<Math.min(n,12);i++)text.append(i==0?"":", ").append(DATE.format(d.plusWeeks(i)));if(n>12)text.append(" … through ").append(DATE.format(d.plusWeeks(n-1)));text.append('\n');}summary.setText(shifts.size()+" selected weekday(s) • "+count+" recurring dates (preview only)");preview.setText(text.toString());}catch(Exception e){summary.setText(e.getMessage());preview.clear();}};
    for(DayRow row:days){row.check().selectedProperty().addListener((o,a,b)->{if(edit&&b)for(DayRow other:days)if(other!=row)other.check().setSelected(false);refresh.run();});row.start().getEditor().textProperty().addListener((o,a,b)->refresh.run());row.end().getEditor().textProperty().addListener((o,a,b)->refresh.run());}
    batch.valueProperty().addListener((o,a,b)->refresh.run());
    apply.setOnAction(e->{try{LocalTime st=read(commonStart),en=read(commonEnd);Database.check(st.isBefore(en),"Shared end time must be later than start time.");Database.check(days.stream().anyMatch(d->d.check().isSelected()),"Select weekdays first.");for(DayRow row:days)if(row.check().isSelected()){row.start().setValue(st);row.start().getEditor().setText(st.toString());row.end().setValue(en);row.end().getEditor().setText(en.toString());}issue.setText("");refresh.run();}catch(Exception ex){issue.setText(FxDialogs.message(ex));}});
    Button weekdays=new Button("Mon–Fri"),all=new Button("All days"),clear=new Button("Clear");weekdays.setOnAction(e->{for(int i=0;i<7;i++)days.get(i).check().setSelected(i<5);});all.setOnAction(e->days.forEach(r->r.check().setSelected(true)));clear.setOnAction(e->days.forEach(r->r.check().setSelected(false)));HBox presets=new HBox(8,weekdays,all,clear);if(edit){presets.setVisible(false);presets.setManaged(false);}
    VBox content=new VBox(10,label("1. Select class"),search,batch,existingLabel,new Separator(),label("2. Select days and set times"),presets,common,grid,new Separator(),label("3. Review recurring dates"),summary,preview,issue,new Label("Weekly shifts are templates. Practical sessions are created separately in Timetable."));content.setPadding(new Insets(12));
    ((Label)content.getChildren().get(content.getChildren().size()-1)).setWrapText(true);
    ScrollPane scroll=new ScrollPane(content);scroll.setFitToWidth(true);scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);var area=FxDialogs.activeScreenBounds();scroll.setPrefViewportHeight(Math.min(660,Math.max(200,area.getHeight()-230)));dialog.getDialogPane().setPrefWidth(Math.min(area.getWidth()>=1600?870:760,area.getWidth()-64));dialog.getDialogPane().setContent(scroll);
    dialog.getDialogPane().lookupButton(save).addEventFilter(ActionEvent.ACTION,e->{issue.setText("");try{ClassChoice b=batch.getValue();Database.check(b!=null,"Select a class.");List<Shift> shifts=selected(days);TrainingValidation.shifts(shifts,b.first(),b.last());if(edit){Database.check(shifts.size()==1,"Select exactly one weekday for this edit.");Shift s=shifts.get(0);BatchService.updateWeekly(editId,s.weekday(),s.start().toString(),s.end().toString());}else BatchService.addWeeklyMany(b.id(),shifts);}catch(Exception ex){issue.setText(FxDialogs.message(ex));scroll.setVvalue(1);e.consume();}});
    refresh.run();dialog.setResultConverter(b->b==save);dialog.showAndWait();
  }
  private static List<Shift> selected(List<DayRow> days){List<Shift> shifts=new ArrayList<>();for(int i=0;i<days.size();i++){DayRow row=days.get(i);if(row.check().isSelected())shifts.add(new Shift(i+1,read(row.start()),read(row.end())));}return shifts;}
}
