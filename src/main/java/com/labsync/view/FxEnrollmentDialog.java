package com.labsync.view;

import com.labsync.dao.Database;
import com.labsync.service.StudentService;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Screen;
import java.sql.Connection;
import java.text.Normalizer;
import java.util.*;

/** Searchable student/class pickers. IDs are preserved, even when names match. */
final class FxEnrollmentDialog {
  private record Choice(long id,String label,String search){@Override public String toString(){return label;}}
  private static String key(String text){return Normalizer.normalize(text.toLowerCase(Locale.ROOT),Normalizer.Form.NFD).replaceAll("\\p{M}+","").replace('đ','d').trim();}
  private static final class Picker extends VBox {
    final ListView<Choice> list=new ListView<>();
    Picker(String title,String placeholder,List<Choice> choices){
      super(6);Label label=new Label(title);label.getStyleClass().add("form-label");
      TextField search=new TextField();search.setPromptText(placeholder);
      FilteredList<Choice> filtered=new FilteredList<>(FXCollections.observableArrayList(choices),x->true);
      list.setItems(filtered);list.setPrefHeight(160);list.setMinHeight(100);list.setPlaceholder(new Label("No matching records"));
      Label count=new Label();count.getStyleClass().add("subtitle");count.setText(choices.size()+" records");
      search.textProperty().addListener((o,a,b)->{list.getSelectionModel().clearSelection();String q=key(b);filtered.setPredicate(x->key(x.search()).contains(q));count.setText(filtered.size()+" / "+choices.size()+" records");});
      getChildren().addAll(label,search,count,list);setFillWidth(true);VBox.setVgrow(list,Priority.ALWAYS);
    }
    Choice selected(){return list.getSelectionModel().getSelectedItem();}
  }
  static void show(Long enrollment)throws Exception{
    boolean transfer=enrollment!=null;
    List<Choice> students=new ArrayList<>(),classes=new ArrayList<>();
    Map<Long,List<String>> history=new HashMap<>();long studentId=0,oldBatch=0;String fixedStudent="",oldClass="";
    try(Connection c=Database.open()){
      if(transfer){
        Map<String,Object> r=Database.one(c,"SELECT e.student_id,e.batch_id,s.student_code,s.full_name,b.batch_code FROM enrollments e JOIN students s ON s.student_id=e.student_id JOIN batches b ON b.batch_id=e.batch_id WHERE e.enrollment_id=?",enrollment);
        Database.check(r!=null,"Enrollment not found.");studentId=Database.id(r,"student_id");oldBatch=Database.id(r,"batch_id");fixedStudent=Database.str(r,"student_code")+" — "+Database.str(r,"full_name");oldClass=Database.str(r,"batch_code");
      }else for(var r:Database.rows(c,"SELECT student_id,student_code,full_name,email,phone FROM students ORDER BY student_code")){
        String display=Database.str(r,"student_code")+" — "+Database.str(r,"full_name");students.add(new Choice(Database.id(r,"student_id"),display,display+" "+Database.str(r,"email")+" "+Database.str(r,"phone")));
      }
      for(var r:Database.rows(c,"SELECT b.batch_id,b.batch_code,t.technology_name,b.start_date,b.end_date,b.max_students, (SELECT COUNT(*) FROM enrollments e WHERE e.batch_id=b.batch_id AND e.status='ACTIVE') AS enrolled FROM batches b JOIN training_technologies t ON t.technology_id=b.technology_id WHERE b.status='OPEN' ORDER BY b.batch_code")){
        long id=Database.id(r,"batch_id");if(id==oldBatch)continue;
        String display=Database.str(r,"batch_code")+" — "+Database.str(r,"technology_name")+" ("+r.get("enrolled")+"/"+r.get("max_students")+")";
        classes.add(new Choice(id,display,display+" "+r.get("start_date")+" "+r.get("end_date")));
      }
      for(var r:Database.rows(c,"SELECT e.student_id,b.batch_code,e.status FROM enrollments e JOIN batches b ON b.batch_id=e.batch_id ORDER BY b.batch_code"))history.computeIfAbsent(Database.id(r,"student_id"),k->new ArrayList<>()).add(Database.str(r,"batch_code")+" ("+Database.str(r,"status")+")");
    }
    final long fixedId=studentId;
    Dialog<Boolean> dialog=new Dialog<>();FxDialogs.style(dialog);dialog.setTitle(transfer?"LabSync • Transfer Enrollment":"LabSync • Enroll Student in Class");dialog.setHeaderText(transfer?"Transfer an unused enrollment":"Search and select a student and an open class");dialog.setResizable(true);
    ButtonType save=new ButtonType(transfer?"Transfer":"Save",ButtonBar.ButtonData.OK_DONE);dialog.getDialogPane().getButtonTypes().addAll(save,ButtonType.CANCEL);dialog.getDialogPane().getStyleClass().add("modern-dialog");
    Picker student=new Picker("Student","Search code, name, email or phone...",students),batch=new Picker("Open Class","Search class code or technology...",classes);
    Label existing=new Label();existing.setWrapText(true);existing.getStyleClass().add("form-label");
    Runnable preview=()->{long id=transfer?fixedId:student.selected()==null?0:student.selected().id();List<String> h=history.getOrDefault(id,List.of());existing.setText(id==0?"Select a student to see enrollment history.":h.isEmpty()?"No previous enrollments.":"Enrollment history ("+h.size()+"): "+String.join(", ",h));};
    student.list.getSelectionModel().selectedItemProperty().addListener((o,a,b)->preview.run());preview.run();
    Label issue=new Label();issue.getStyleClass().add("form-error");issue.setWrapText(true);
    VBox content=new VBox(12);content.setPadding(new Insets(10));
    boolean wide=FxDialogs.activeScreenBounds().getWidth()>=1500;
    if(transfer){Label fixed=new Label("Student: "+fixedStudent+"\nCurrent class: "+oldClass);fixed.setWrapText(true);content.getChildren().addAll(fixed,batch);}
    else if(wide){
      HBox columns=new HBox(14,student,batch);
      student.setMinWidth(0);batch.setMinWidth(0);
      HBox.setHgrow(student,Priority.ALWAYS);HBox.setHgrow(batch,Priority.ALWAYS);
      content.getChildren().add(columns);
      VBox.setVgrow(columns,Priority.ALWAYS);
    }else content.getChildren().addAll(student,batch);
    VBox.setVgrow(student,Priority.ALWAYS);VBox.setVgrow(batch,Priority.ALWAYS);
    content.getChildren().addAll(existing,issue);
    ScrollPane scroll=new ScrollPane(content);scroll.setFitToWidth(true);scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);var screen=FxDialogs.activeScreenBounds();scroll.setPrefViewportHeight(Math.min(transfer?340:wide?325:520,Math.max(190,screen.getHeight()-220)));dialog.getDialogPane().setPrefWidth(Math.min(wide&&!transfer?890:700,screen.getWidth()-64));dialog.getDialogPane().setContent(scroll);
    dialog.getDialogPane().lookupButton(save).addEventFilter(ActionEvent.ACTION,event->{
      issue.setText("");Choice target=batch.selected(),selected=student.selected();
      if(target==null||(!transfer&&selected==null)){issue.setText("Select the student and target class before saving.");scroll.setVvalue(1);event.consume();return;}
      try{if(transfer){if(!FxDialogs.confirm("Transfer to "+target.label()+"? The original enrollment will be retained as cancelled.")){event.consume();return;}StudentService.transferEnrollment(enrollment,target.id());}else StudentService.enroll(selected.id(),target.id());}
      catch(Exception ex){issue.setText(FxDialogs.message(ex));scroll.setVvalue(1);event.consume();}
    });
    dialog.setResultConverter(b->b==save);dialog.showAndWait();
  }
}
