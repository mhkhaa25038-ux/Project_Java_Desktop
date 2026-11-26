package com.labsync.view;

import com.labsync.common.StatusPalette;

import com.labsync.service.AttendanceSheetService;
import com.labsync.service.AttendanceSheetService.StudentMark;
import com.labsync.service.AttendanceSheetService.Session;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.util.*;

/** Teacher-friendly full-class attendance; no manual student IDs. */
public final class FxAttendanceSheet {
  private FxAttendanceSheet(){}
  private static final LinkedHashMap<String,String> OPTIONS=new LinkedHashMap<>();
  static {OPTIONS.put("","Not Recorded");OPTIONS.put("PRESENT","Present");
    OPTIONS.put("ABSENT","Absent");OPTIONS.put("LATE","Late");OPTIONS.put("EXCUSED","Excused");}
  public static void open() throws Exception {
    List<Session> sessions=AttendanceSheetService.mySessions();
    if(sessions.isEmpty()){FxDialogs.info("This instructor account has no assigned practical sessions.");return;}
    Dialog<ButtonType> dialog=new Dialog<>();dialog.setTitle("LabSync • Class Attendance");FxDialogs.style(dialog);
    var available=FxDialogs.activeScreenBounds();
    dialog.getDialogPane().setPrefWidth(Math.min(available.getWidth()>=1600?900:800,available.getWidth()-64));
    ButtonType save=new ButtonType("Save Class Attendance",ButtonBar.ButtonData.OK_DONE);
    dialog.getDialogPane().getButtonTypes().addAll(save,ButtonType.CANCEL);
    ComboBox<Session> sessionPicker=new ComboBox<>();sessionPicker.getItems().addAll(sessions);
    sessionPicker.setMaxWidth(Double.MAX_VALUE);
    Label explanation=new Label("Select a practical session, mark each student, and save once. Student codes are not required.");
    explanation.setWrapText(true);
    Label count=new Label();count.getStyleClass().add("data-count");
    VBox students=new VBox(8);students.setPadding(new Insets(9));
    ScrollPane rosterScroll=new ScrollPane(students);rosterScroll.setFitToWidth(true);
    rosterScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
    rosterScroll.setPrefViewportHeight(Math.min(445,Math.max(185,available.getHeight()-390)));
    Label problem=new Label();problem.getStyleClass().add("form-error");problem.setWrapText(true);
    TextField correction=new TextField();correction.setPromptText("Reason for Correcting Saved Attendance (if applicable)");
    Button allPresent=new Button("Mark All Present");
    List<StudentMark> loaded=new ArrayList<>();Map<Long,ComboBox<String>> controls=new LinkedHashMap<>();
    Runnable updateCount=()->{
      long marked=controls.values().stream().filter(b->!b.getValue().isBlank()).count();
      count.setText("Marked "+marked+" / "+controls.size()+" students");
    };
    Runnable load=()->{
      students.getChildren().clear();controls.clear();loaded.clear();problem.setText("");
      Session selected=sessionPicker.getValue();if(selected==null)return;
      try{
        loaded.addAll(AttendanceSheetService.roster(selected.id()));
        for(StudentMark student:loaded){
          Label name=new Label(student.name()+"   •   "+student.code());name.getStyleClass().add("attendance-student-name");
          HBox.setHgrow(name,Priority.ALWAYS);name.setMaxWidth(Double.MAX_VALUE);
          ComboBox<String> choice=new ComboBox<>();choice.getItems().addAll(OPTIONS.keySet());
          choice.setConverter(new javafx.util.StringConverter<>(){
            @Override public String toString(String code){return OPTIONS.getOrDefault(code,code);}
            @Override public String fromString(String text){return OPTIONS.entrySet().stream().filter(e->e.getValue().equals(text)).map(Map.Entry::getKey).findFirst().orElse("");}
          });
          choice.setValue(student.status());choice.setPrefWidth(174);
          choice.getStyleClass().add("attendance-state-select");
          Runnable recolor=()->{
            choice.getStyleClass().removeAll("status-success","status-warning","status-danger","status-neutral");
            choice.getStyleClass().add(StatusPalette.cssClass("Attendance / Overview","attendance_status",choice.getValue()));
          };
          choice.valueProperty().addListener((o,oldValue,newValue)->{recolor.run();updateCount.run();});
          recolor.run();
          HBox line=new HBox(15,name,choice);line.setAlignment(Pos.CENTER_LEFT);line.setPadding(new Insets(10));
          line.getStyleClass().add("attendance-student-row");students.getChildren().add(line);controls.put(student.studentId(),choice);
        }
        if(loaded.isEmpty())students.getChildren().add(new Label("This class has no actively enrolled students."));
        updateCount.run();
        problem.setText(selected.started()?"":"The session has not started. You can view the list but cannot save attendance yet.");
      }catch(Exception ex){problem.setText(FxDialogs.message(ex));}
    };
    sessionPicker.setOnAction(e->load.run());sessionPicker.getSelectionModel().selectFirst();load.run();
    allPresent.setOnAction(e->{
      if(FxDialogs.confirm("Mark all students Present? Review any absent or late students before saving.")){
        controls.values().forEach(b->b.setValue("PRESENT"));updateCount.run();
      }
    });
    Label help=new Label("When correcting saved attendance, enter a reason. All changes are logged.");help.setWrapText(true);
    VBox wrapper=new VBox(9,new Label("Practical Session"),sessionPicker,explanation,
      new HBox(15,allPresent,count),rosterScroll,correction,problem,help);
    rosterScroll.setMinHeight(100);
    rosterScroll.setMaxHeight(Double.MAX_VALUE);
    VBox.setVgrow(rosterScroll,Priority.ALWAYS);
    wrapper.setPadding(new Insets(12));dialog.getDialogPane().setContent(wrapper);
    dialog.getDialogPane().lookupButton(save).addEventFilter(javafx.event.ActionEvent.ACTION,event->{
      Session selected=sessionPicker.getValue();
      if(selected==null||!selected.started()){problem.setText("Select a session that has already started to record attendance.");event.consume();return;}
      if(controls.isEmpty()||controls.values().stream().anyMatch(c->c.getValue()==null||c.getValue().isBlank())){
        problem.setText("Mark every student before saving.");event.consume();return;
      }
      try{
        List<AttendanceSheetService.Change> changes=new ArrayList<>();
        for(var item:controls.entrySet())changes.add(new AttendanceSheetService.Change(item.getKey(),item.getValue().getValue()));
        int changed=AttendanceSheetService.save(selected.id(),changes,correction.getText().trim());
        FxDialogs.info("Saved attendance for "+controls.size()+" students. "+changed+" entries were created or updated.");
      }catch(Exception ex){problem.setText(FxDialogs.message(ex));event.consume();}
    });
    dialog.showAndWait();
  }
}
