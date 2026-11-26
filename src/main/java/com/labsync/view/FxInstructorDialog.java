package com.labsync.view;

import com.labsync.dao.Database;
import com.labsync.service.InstructorService;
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

/** Searchable, typed-ID selection for qualifications and teaching assignments. */
final class FxInstructorDialog {
  private record Choice(long id,String label,String search){@Override public String toString(){return label;}}
  private record ClassInfo(long technology,Long assignment,Long currentInstructor,String currentName,String blocked){}
  private static String key(String s){return Normalizer.normalize(s.toLowerCase(Locale.ROOT),Normalizer.Form.NFD).replaceAll("\\p{M}+","").replace('đ','d').strip();}
  private static final class Picker extends VBox {
    final ListView<Choice> list=new ListView<>();
    final TextField search=new TextField();final Label count=new Label();
    final javafx.collections.ObservableList<Choice> all=FXCollections.observableArrayList();
    final FilteredList<Choice> filtered=new FilteredList<>(all,x->true);
    Picker(String title,String prompt){super(5);Label label=new Label(title);label.getStyleClass().add("form-label");search.setPromptText(prompt);list.setItems(filtered);list.setPrefHeight(150);list.setMinHeight(95);list.setPlaceholder(new Label("No matching records"));count.getStyleClass().add("subtitle");search.textProperty().addListener((o,a,b)->{list.getSelectionModel().clearSelection();filter();});getChildren().addAll(label,search,count,list);VBox.setVgrow(list,Priority.ALWAYS);filter();}
    void filter(){String query=key(search.getText());filtered.setPredicate(x->key(x.search()).contains(query));count.setText(filtered.size()+" / "+all.size()+" records");}
    void choices(List<Choice> items){list.getSelectionModel().clearSelection();all.setAll(items);filter();}
    Choice selected(){return list.getSelectionModel().getSelectedItem();}
  }
  private static List<Choice> instructors(Connection c)throws Exception{
    List<Choice> choices=new ArrayList<>();for(var r:Database.rows(c,"SELECT instructor_id,instructor_code,full_name,email,phone FROM instructors WHERE status='ACTIVE' ORDER BY instructor_code")){
      String display=Database.str(r,"instructor_code")+" — "+Database.str(r,"full_name");choices.add(new Choice(Database.id(r,"instructor_id"),display,display+" "+Database.str(r,"email")+" "+Database.str(r,"phone")));}return choices;
  }
  private static Map<Long,Set<Long>> skills(Connection c)throws Exception{
    Map<Long,Set<Long>> result=new HashMap<>();for(var r:Database.rows(c,"SELECT instructor_id,technology_id FROM instructor_skills"))result.computeIfAbsent(Database.id(r,"instructor_id"),k->new HashSet<>()).add(Database.id(r,"technology_id"));return result;
  }
  private static final class Form {
    final Dialog<Boolean> dialog=new Dialog<>();final ButtonType save;final VBox content=new VBox(12);final ScrollPane scroll=new ScrollPane(content);final Label issue=new Label();
    Form(String title,String header,String button){FxDialogs.style(dialog);dialog.setTitle("LabSync • "+title);dialog.setHeaderText(header);dialog.setResizable(true);save=new ButtonType(button,ButtonBar.ButtonData.OK_DONE);dialog.getDialogPane().getButtonTypes().addAll(save,ButtonType.CANCEL);dialog.getDialogPane().getStyleClass().add("modern-dialog");content.setPadding(new Insets(10));issue.getStyleClass().add("form-error");issue.setWrapText(true);scroll.setFitToWidth(true);scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);var desktop=FxDialogs.activeScreenBounds();scroll.setPrefViewportHeight(Math.min(desktop.getWidth()>=1500?365:465,Math.max(180,desktop.getHeight()-235)));dialog.getDialogPane().setPrefWidth(Math.min(desktop.getWidth()>=1500?875:660,desktop.getWidth()-64));dialog.getDialogPane().setContent(scroll);}
    void fail(Exception ex){issue.setText(FxDialogs.message(ex));scroll.setVvalue(1);}
    void show(Commit commit){
      for(var child:content.getChildren())if(child instanceof Picker || child instanceof HBox)VBox.setVgrow(child,Priority.ALWAYS);
      content.getChildren().add(issue);
      // Size from the fields actually present, not from a fixed tall viewport.
      double natural=content.prefHeight(Math.max(320,dialog.getDialogPane().getPrefWidth()-30));
      if(natural>0)scroll.setPrefViewportHeight(Math.min(scroll.getPrefViewportHeight(),Math.max(215,natural+22)));
      dialog.getDialogPane().lookupButton(save).addEventFilter(ActionEvent.ACTION,e->{issue.setText("");try{if(!commit.run())e.consume();}catch(Exception ex){fail(ex);e.consume();}});dialog.setResultConverter(b->b==save);dialog.showAndWait();}
  }
  @FunctionalInterface private interface Commit{boolean run()throws Exception;}
  private static Label note(String text){Label l=new Label(text);l.setWrapText(true);l.getStyleClass().add("form-label");return l;}
  /** Side-by-side pickers only when a large external monitor offers enough width. */
  private static HBox pickerColumns(Picker left,Picker right){
    HBox row=new HBox(14,left,right);
    left.setMinWidth(0);right.setMinWidth(0);
    HBox.setHgrow(left,Priority.ALWAYS);HBox.setHgrow(right,Priority.ALWAYS);
    return row;
  }
  static void qualification(Long fixedInstructor,Long oldTech)throws Exception{
    List<Choice> ins,tech=new ArrayList<>();Map<Long,Set<Long>> known;String fixedLabel="";
    try(Connection c=Database.open()){
      ins=instructors(c);known=skills(c);for(var r:Database.rows(c,"SELECT technology_id,technology_code,technology_name FROM training_technologies WHERE is_active=1 ORDER BY technology_code")){String label=Database.str(r,"technology_code")+" — "+Database.str(r,"technology_name");tech.add(new Choice(Database.id(r,"technology_id"),label,label));}
      if(fixedInstructor!=null){var r=Database.one(c,"SELECT i.instructor_code,i.full_name,t.technology_name FROM instructors i CROSS JOIN training_technologies t WHERE i.instructor_id=? AND t.technology_id=?",fixedInstructor,oldTech);Database.check(r!=null,"Qualification not found.");fixedLabel=Database.str(r,"instructor_code")+" — "+Database.str(r,"full_name")+"\nCurrent qualification: "+Database.str(r,"technology_name");}
    }
    Form f=new Form(fixedInstructor==null?"Add Instructor Qualification":"Edit Instructor Qualification","Select an active instructor and an unused active technology","Save");
    Picker people=new Picker("Instructor","Search code, name, email or phone..."),technologies=new Picker("Technology","Search technology code or name...");people.choices(ins);
    Label summary=note("");Runnable update=()->{Long selected=fixedInstructor!=null?fixedInstructor:people.selected()==null?null:Long.valueOf(people.selected().id());Set<Long> used=selected==null?Set.of():known.getOrDefault(selected,Set.of());technologies.choices(selected==null?List.of():tech.stream().filter(t->!used.contains(t.id())).toList());summary.setText(selected==null?"Select an instructor first.":used.size()+" existing qualification(s). Already linked technologies are excluded.");};
    people.list.getSelectionModel().selectedItemProperty().addListener((o,a,b)->update.run());
    if(fixedInstructor!=null){
      f.content.getChildren().addAll(note(fixedLabel),technologies,summary);
      f.dialog.getDialogPane().setPrefWidth(Math.min(650,FxDialogs.activeScreenBounds().getWidth()-64));
    }
    else if(FxDialogs.activeScreenBounds().getWidth()>=1500)f.content.getChildren().addAll(pickerColumns(people,technologies),summary);
    else f.content.getChildren().addAll(people,technologies,summary);
    update.run();
    f.show(()->{Long selected=fixedInstructor!=null?fixedInstructor:people.selected()==null?null:Long.valueOf(people.selected().id());Choice t=technologies.selected();Database.check(selected!=null&&t!=null,"Select an instructor and technology.");if(oldTech==null)InstructorService.addSkill(selected,t.id());else InstructorService.replaceSkill(selected,oldTech,t.id());return true;});
  }
  private static String assignmentBlock(Map<String,Object> r){
    if(!Set.of("PLANNED","OPEN").contains(Database.str(r,"status")))return "Class is in progress or closed";
    if(com.labsync.service.AuthService.active(r.get("has_sessions")))return "Practical session history exists";
    if(!com.labsync.service.AuthService.active(r.get("is_active")))return "Technology inactive";
    if(!com.labsync.service.AuthService.active(r.get("has_shifts")))return "No weekly shifts";
    return "";
  }
  static void assignment(Long editAssignment)throws Exception{
    List<Choice> ins,classes=new ArrayList<>();Map<Long,Set<Long>> known;Map<Long,ClassInfo> info=new HashMap<>();
    try(Connection c=Database.open()){
      ins=instructors(c);known=skills(c);String sql="SELECT b.batch_id,b.batch_code,b.technology_id,t.technology_name,b.status,b.start_date,b.end_date,a.assignment_id,a.instructor_id,i.full_name,t.is_active,EXISTS(SELECT 1 FROM batch_weekly_schedules w WHERE w.batch_id=b.batch_id) AS has_shifts,EXISTS(SELECT 1 FROM practical_sessions s WHERE s.batch_id=b.batch_id) AS has_sessions FROM batches b JOIN training_technologies t ON t.technology_id=b.technology_id LEFT JOIN instructor_assignments a ON a.batch_id=b.batch_id AND a.ended_at IS NULL LEFT JOIN instructors i ON i.instructor_id=a.instructor_id WHERE 1=1"+(editAssignment==null?"":" AND a.assignment_id=?")+" ORDER BY b.batch_code";
      for(var r:Database.rows(c,sql,editAssignment==null?new Object[0]:new Object[]{editAssignment})){
        long id=Database.id(r,"batch_id");String label=Database.str(r,"batch_code")+" — "+Database.str(r,"technology_name")+" ("+Database.str(r,"status")+")";
        String blocked=assignmentBlock(r);label+=(blocked.isEmpty()?" • Available":" • Locked: "+blocked);
        classes.add(new Choice(id,label,label+" "+Database.str(r,"start_date")+" "+Database.str(r,"end_date")+" "+Database.str(r,"full_name")));info.put(id,new ClassInfo(Database.id(r,"technology_id"),r.get("assignment_id")==null?null:Database.id(r,"assignment_id"),r.get("instructor_id")==null?null:Database.id(r,"instructor_id"),Database.str(r,"full_name"),blocked));
      }
    }
    Form f=new Form(editAssignment==null?"Assign / Replace Instructor":"Edit Instructor Assignment","Search classes and qualified instructors. Locked classes remain visible with their reasons.","Save Assignment");
    Picker batches=new Picker("Class","Search class code, technology, date or instructor..."),people=new Picker("Qualified Instructor","Search code, name, email or phone...");batches.choices(classes);Label summary=note("");
    Button saveButton=(Button)f.dialog.getDialogPane().lookupButton(f.save);
    Runnable canSave=()->{Choice b=batches.selected();saveButton.setDisable(b==null||!info.get(b.id()).blocked().isEmpty()||people.selected()==null);};
    Runnable update=()->{Choice b=batches.selected();ClassInfo details=b==null?null:info.get(b.id());
      people.choices(details==null||!details.blocked().isEmpty()?List.of():ins.stream().filter(i->known.getOrDefault(i.id(),Set.of()).contains(details.technology())&&!Objects.equals(i.id(),details.currentInstructor())).toList());
      summary.setText(details==null?(classes.isEmpty()?"No classes exist. Create a class first.":"Select a class to see its eligibility."):!details.blocked().isEmpty()?"Locked: "+details.blocked()+(details.currentName().isBlank()?"":"\nCurrent instructor: "+details.currentName()): (details.assignment()==null?"No current instructor.":"Current instructor: "+details.currentName()+" (replacement retains history).")+"\nOnly active, qualified instructors are shown. Schedule conflicts are checked when saving.");
      people.setDisable(details==null||!details.blocked().isEmpty());people.list.setPlaceholder(note(details==null?"Select a class first.":!details.blocked().isEmpty()?"Class locked — assignment cannot change.":"No matching qualified instructors."));canSave.run();};
    people.list.getSelectionModel().selectedItemProperty().addListener((o,a,b)->canSave.run());
    batches.list.getSelectionModel().selectedItemProperty().addListener((o,a,b)->update.run());
    if(FxDialogs.activeScreenBounds().getWidth()>=1500)f.content.getChildren().addAll(pickerColumns(batches,people),summary);
    else f.content.getChildren().addAll(batches,summary,people);
    if(editAssignment!=null){Database.check(classes.size()==1,"Assignment not found or ended.");batches.list.getSelectionModel().selectFirst();batches.setDisable(true);}update.run();
    f.show(()->{Choice b=batches.selected(),i=people.selected();Database.check(b!=null&&i!=null,"Select a class and a qualified instructor.");ClassInfo details=info.get(b.id());Database.check(details.blocked().isEmpty(),details.blocked());if(details.assignment()!=null&&!FxDialogs.confirm("Replace "+details.currentName()+" with "+i.label()+"? The old assignment will remain in history."))return false;InstructorService.assignInstructor(b.id(),i.id(),details.assignment());return true;});
  }
}
