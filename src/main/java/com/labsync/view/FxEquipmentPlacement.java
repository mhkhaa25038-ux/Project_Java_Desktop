package com.labsync.view;
import com.labsync.dao.Database;
import com.labsync.service.ComputerService;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.geometry.Insets;
import javafx.event.ActionEvent;
import java.util.*;
import java.text.Normalizer;

/** Searchable equipment placement with visible current room, capacity and lock reasons. */
final class FxEquipmentPlacement {
 private record Choice(long id,String label,String blocked,Long lab){public String toString(){return label+(blocked.isBlank()?"":" • Locked: "+blocked);}}
 private static String key(String s){return Normalizer.normalize(s.toLowerCase(Locale.ROOT),Normalizer.Form.NFD).replaceAll("\\p{M}+","").replace('đ','d');}
 private static Label label(String text){Label l=new Label(text);l.setWrapText(true);return l;}
 private static void filter(TextField q,ListView<Choice> list,List<Choice> all){list.getItems().setAll(all.stream().filter(x->key(x.toString()).contains(key(q.getText()))).toList());}
 static void show(Long fixed)throws Exception{
  List<Choice> machines=new ArrayList<>(),rooms=new ArrayList<>();
  try(var c=Database.open()){
   for(var r:Database.rows(c,"SELECT c.computer_id,c.computer_code,c.status,c.lab_id,l.lab_code,c.cpu_model,EXISTS(SELECT 1 FROM incident_tickets t WHERE t.computer_id=c.computer_id AND t.status NOT IN ('RESOLVED','CLOSED')) AS incident,EXISTS(SELECT 1 FROM lab_allocations a JOIN practical_sessions s ON s.session_id=a.session_id WHERE a.lab_id=c.lab_id AND a.released_at IS NULL AND s.status='SCHEDULED' AND s.start_at<=NOW() AND s.end_at>NOW()) AS live FROM computers c LEFT JOIN laboratories l ON l.lab_id=c.lab_id ORDER BY c.computer_code")){
    long id=Database.id(r,"computer_id");if(fixed!=null&&fixed!=id)continue;String room=Database.str(r,"lab_code");String block=com.labsync.service.AuthService.active(r.get("incident"))?"unresolved incident":com.labsync.service.AuthService.active(r.get("live"))?"live practical session":"";
    machines.add(new Choice(id,Database.str(r,"computer_code")+" • "+(room.isBlank()?"Unassigned":room)+" • "+Database.str(r,"status")+" • "+Database.str(r,"cpu_model"),block,r.get("lab_id")==null?null:Database.id(r,"lab_id")));
   }
   for(var r:Database.rows(c,"SELECT l.lab_id,l.lab_code,l.lab_name,l.status,l.capacity,(SELECT COUNT(*) FROM computers c WHERE c.lab_id=l.lab_id) AS installed,EXISTS(SELECT 1 FROM lab_allocations a JOIN practical_sessions s ON s.session_id=a.session_id WHERE a.lab_id=l.lab_id AND a.released_at IS NULL AND s.status='SCHEDULED' AND s.start_at<=NOW() AND s.end_at>NOW()) AS live FROM laboratories l ORDER BY l.lab_code")){
    long id=Database.id(r,"lab_id"),cap=Database.id(r,"capacity"),used=Database.id(r,"installed");String block=!"ACTIVE".equals(Database.str(r,"status"))?Database.str(r,"status"):used>=cap?"room full":com.labsync.service.AuthService.active(r.get("live"))?"live practical session":"";rooms.add(new Choice(id,Database.str(r,"lab_code")+" • "+Database.str(r,"lab_name")+" • "+used+" / "+cap+" installed • "+Math.max(0,cap-used)+" free positions",block,null));
   }
  }
  Dialog<Void> d=new Dialog<>();FxDialogs.style(d);d.setTitle("LabSync • Assign / Move Computer");d.setHeaderText("Select equipment and a destination. Existing movement history is preserved.");d.setResizable(true);
  ButtonType save=new ButtonType("Confirm Placement",ButtonBar.ButtonData.OK_DONE);d.getDialogPane().getButtonTypes().addAll(save,ButtonType.CANCEL);
  TextField pq=new TextField(),rq=new TextField();pq.setPromptText("Search computer code, room, CPU or status...");rq.setPromptText("Search room code, name or availability...");ListView<Choice> pcs=new ListView<>(),labs=new ListView<>();pcs.setPrefHeight(130);labs.setPrefHeight(130);pcs.setPlaceholder(label("No matching computers"));labs.setPlaceholder(label("No matching rooms"));TextField reason=new TextField();reason.setPromptText("Required: why is the computer being moved?");Label summary=label("Select a computer and destination."),error=label("");error.getStyleClass().add("form-error");
  var button=d.getDialogPane().lookupButton(save);Runnable update=()->{Choice p=pcs.getSelectionModel().getSelectedItem(),r=labs.getSelectionModel().getSelectedItem();String msg=p==null?"Select a computer.":!p.blocked().isBlank()?"Computer locked: "+p.blocked():r==null?"Select a destination room.":Objects.equals(p.lab(),r.id())?"Already in this room.":!r.blocked().isBlank()?"Destination locked: "+r.blocked():"Eligible destination. Current and future room readiness will be checked on save.";summary.setText(msg);button.setDisable(p==null||r==null||!p.blocked().isBlank()||!r.blocked().isBlank()||Objects.equals(p.lab(),r.id())||reason.getText().strip().length()<3);};
  pq.textProperty().addListener((o,a,b)->{filter(pq,pcs,machines);update.run();});rq.textProperty().addListener((o,a,b)->{filter(rq,labs,rooms);update.run();});pcs.getSelectionModel().selectedItemProperty().addListener((o,a,b)->update.run());labs.getSelectionModel().selectedItemProperty().addListener((o,a,b)->update.run());reason.textProperty().addListener((o,a,b)->update.run());filter(pq,pcs,machines);filter(rq,labs,rooms);if(fixed!=null){pcs.getSelectionModel().selectFirst();pcs.setDisable(true);pq.setDisable(true);}update.run();
  var screen=FxDialogs.activeScreenBounds();
  boolean wide=screen.getWidth()>=1500;
  VBox computerColumn=new VBox(8,label("1. Computer"),pq,pcs);
  VBox roomColumn=new VBox(8,label("2. Destination Lab"),rq,labs);
  VBox.setVgrow(pcs,Priority.ALWAYS);VBox.setVgrow(labs,Priority.ALWAYS);
  VBox.setVgrow(computerColumn,Priority.ALWAYS);VBox.setVgrow(roomColumn,Priority.ALWAYS);
  VBox body=new VBox(9);body.setPadding(new Insets(12));
  if(wide){
    HBox columns=new HBox(14,computerColumn,roomColumn);
    computerColumn.setMinWidth(0);roomColumn.setMinWidth(0);
    HBox.setHgrow(computerColumn,Priority.ALWAYS);HBox.setHgrow(roomColumn,Priority.ALWAYS);
    body.getChildren().add(columns);
    VBox.setVgrow(columns,Priority.ALWAYS);
  }else body.getChildren().addAll(computerColumn,roomColumn);
  body.getChildren().addAll(summary,label("3. Movement reason"),reason,error);
  ScrollPane scroll=new ScrollPane(body);scroll.setFitToWidth(true);
  scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
  scroll.setPrefViewportHeight(Math.min(wide?370:465,Math.max(200,screen.getHeight()-230)));
  d.getDialogPane().setPrefWidth(Math.min(wide?920:720,screen.getWidth()-60));d.getDialogPane().setContent(scroll);
  button.addEventFilter(ActionEvent.ACTION,e->{try{Choice p=pcs.getSelectionModel().getSelectedItem(),r=labs.getSelectionModel().getSelectedItem();Database.check(p!=null&&r!=null,"Select both records.");String result=ComputerService.moveComputer(p.id(),r.id(),reason.getText());FxDialogs.info(result);}catch(Exception ex){error.setText(FxDialogs.message(ex));scroll.setVvalue(1);e.consume();}});d.showAndWait();
 }
}
