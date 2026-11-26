package com.labsync.view;

import com.labsync.controller.SchedulingController;
import com.labsync.dao.Database;
import javafx.collections.FXCollections;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Screen;
import java.sql.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Searchable sessions and rooms; show every rejected room and the actual occupied intervals. */
public final class FxAllocationWizard {
  private FxAllocationWizard(){}
  private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"), TIME=DateTimeFormatter.ofPattern("HH:mm");
  private record Session(long id,String batch,Timestamp start,Timestamp end,long enrolled,String current,String blocked){
    public String toString(){return batch+" · "+start.toLocalDateTime().format(DATE)+"–"+end.toLocalDateTime().format(TIME)+" · "+enrolled+" students · "+(blocked.isEmpty()?(current.isEmpty()?"Unassigned":"Current: "+current):"Locked: "+blocked);}}
  private record Room(long id,String code,String name,String location,int capacity,String state,String reason,String bookings){boolean available(){return state.equals("AVAILABLE");}public String toString(){return code+" "+name+" "+location+" "+state+" "+reason;}}
  private static Label label(String t){Label l=new Label(t);l.setWrapText(true);l.setMaxWidth(Double.MAX_VALUE);return l;}
  private static boolean match(String value,String query){return normalize(value).contains(normalize(query));}
  private static String normalize(String s){return java.text.Normalizer.normalize(s.toLowerCase(Locale.ROOT).strip(),java.text.Normalizer.Form.NFD).replaceAll("\\p{M}+","").replace('đ','d');}
  public static void open()throws Exception{open(null);}
  public static void open(Long selectedSession)throws Exception{
    Database.requireRole("TRAINING_STAFF");List<Session> sessions=new ArrayList<>();
    try(Connection c=Database.open()){
      for(var r:Database.rows(c,"SELECT s.session_id,b.batch_code,s.start_at,s.end_at,s.status,(SELECT COUNT(*) FROM enrollments e WHERE e.batch_id=s.batch_id AND e.status='ACTIVE') AS enrolled,(SELECT COUNT(*) FROM attendance att WHERE att.session_id=s.session_id) AS attendance_count,COALESCE((SELECT l.lab_code FROM lab_allocations a JOIN laboratories l ON l.lab_id=a.lab_id WHERE a.session_id=s.session_id AND a.released_at IS NULL ORDER BY a.allocation_id DESC LIMIT 1),'') AS current_lab FROM practical_sessions s JOIN batches b ON b.batch_id=s.batch_id ORDER BY s.start_at DESC")){
        Timestamp st=(Timestamp)r.get("start_at"),en=(Timestamp)r.get("end_at");String blocked=!"SCHEDULED".equals(Database.str(r,"status"))?"Session closed":!st.toLocalDateTime().isAfter(LocalDateTime.now())?"Session already started":((Number)r.get("attendance_count")).longValue()>0?"Attendance exists":"";
        sessions.add(new Session(Database.id(r,"session_id"),Database.str(r,"batch_code"),st,en,((Number)r.get("enrolled")).longValue(),Database.str(r,"current_lab"),blocked));}}
    Dialog<ButtonType> dialog=new Dialog<>();FxDialogs.style(dialog);dialog.setTitle("LabSync • Room Availability & Assignment");dialog.setHeaderText("Select a session, compare available rooms and occupied time slots.");dialog.setResizable(true);dialog.getDialogPane().getStyleClass().add("modern-dialog");ButtonType save=new ButtonType("Confirm Room Assignment",ButtonBar.ButtonData.OK_DONE);dialog.getDialogPane().getButtonTypes().addAll(save,ButtonType.CANCEL);Button saveButton=(Button)dialog.getDialogPane().lookupButton(save);
    TextField sessionSearch=new TextField(),roomSearch=new TextField();sessionSearch.setPromptText("Search class code, date, room or status...");roomSearch.setPromptText("Search room code, name, location or status...");FilteredList<Session> sf=new FilteredList<>(FXCollections.observableArrayList(sessions));ComboBox<Session> session=new ComboBox<>(sf);session.setPromptText("Select practical session");session.setMaxWidth(Double.MAX_VALUE);session.setVisibleRowCount(10);
    var source=FXCollections.<Room>observableArrayList();
    FilteredList<Room> rf=new FilteredList<>(source);
    ListView<Room> rooms=new ListView<>(rf);
    rooms.getStyleClass().add("room-assignment-list");
    rooms.setMinHeight(150);
    rooms.setPrefHeight(260);
    rooms.setPlaceholder(label("Select a session to see rooms."));
    // These cells use low-contrast backgrounds and readable text even when selected.
    // An occupied/current room must never become an all-red card merely because it is selected.
    rooms.setCellFactory(v->new ListCell<>(){
      @Override protected void updateItem(Room r,boolean empty){
        super.updateItem(r,empty);
        setText(null);setGraphic(null);
        getStyleClass().removeAll("room-available","room-current","room-unavailable");
        if(empty||r==null)return;
        getStyleClass().add(r.available()?"room-available":r.state().equals("CURRENT")?"room-current":"room-unavailable");
        Label title=label(r.code()+"  ·  "+r.name()+"  ·  "+r.capacity()+" seats");
        title.getStyleClass().add("room-assignment-name");
        Label state=label(r.state()+" — "+r.reason());
        state.getStyleClass().addAll("room-assignment-state",r.available()?"room-state-available":r.state().equals("CURRENT")?"room-state-current":"room-state-unavailable");
        Label details=label(r.location()+"  |  "+r.bookings());
        details.getStyleClass().add("room-assignment-meta");
        VBox cellContent=new VBox(2,title,state,details);
        cellContent.getStyleClass().add("room-assignment-cell-content");
        cellContent.prefWidthProperty().bind(widthProperty().subtract(28));
        setGraphic(cellContent);
      }
    });
    Label info=label("Select a session."),summary=label(""),error=label("");
    info.getStyleClass().add("room-assignment-session-info");
    summary.getStyleClass().add("room-assignment-summary");
    error.getStyleClass().add("form-error");
    error.setWrapText(true);
    error.setVisible(false);error.setManaged(false);
    error.textProperty().addListener((o,a,b)->{boolean hasError=!b.isBlank();error.setVisible(hasError);error.setManaged(hasError);});
    CheckBox availableOnly=new CheckBox("Available only");
    TextArea note=new TextArea();
    note.setPromptText("Notes (optional, max 500 characters)");
    note.setPrefRowCount(2);note.setWrapText(true);
    note.setPrefHeight(64);note.setMaxHeight(82);
    Runnable validate=()->{Session s=session.getValue();Room r=rooms.getSelectionModel().getSelectedItem();saveButton.setDisable(s==null||!s.blocked().isEmpty()||r==null||!r.available()||note.getText().strip().length()>500);};
    Runnable filter=()->{rf.setPredicate(r->(!availableOnly.isSelected()||r.available())&&match(r.toString()+" "+r.bookings(),roomSearch.getText()));validate.run();};
    Runnable reload=()->{source.clear();rooms.getSelectionModel().clearSelection();error.setText("");Session s=session.getValue();if(s==null){info.setText("Select a session.");summary.setText("");validate.run();return;}info.setText(s.toString());try(Connection c=Database.open()){
      LocalDate d=s.start().toLocalDateTime().toLocalDate();for(var l:Database.rows(c,"SELECT lab_id,lab_code,lab_name,location,capacity,status FROM laboratories ORDER BY lab_code")){
        long id=Database.id(l,"lab_id");int cap=((Number)l.get("capacity")).intValue();String code=Database.str(l,"lab_code"),status=Database.str(l,"status");List<String> bookings=new ArrayList<>();boolean busy=false;
        for(var a:Database.rows(c,"SELECT p.session_id,p.start_at,p.end_at,b.batch_code FROM lab_allocations a JOIN practical_sessions p ON p.session_id=a.session_id JOIN batches b ON b.batch_id=p.batch_id WHERE a.lab_id=? AND a.released_at IS NULL AND p.status<>'CANCELLED' AND p.start_at<? AND p.end_at>? ORDER BY p.start_at",id,Timestamp.valueOf(d.plusDays(1).atStartOfDay()),Timestamp.valueOf(d.atStartOfDay()))){Timestamp st=(Timestamp)a.get("start_at"),en=(Timestamp)a.get("end_at");boolean overlap=st.before(s.end())&&en.after(s.start());if(Database.id(a,"session_id")!=s.id()&&overlap)busy=true;bookings.add(st.toLocalDateTime().format(TIME)+"–"+en.toLocalDateTime().format(TIME)+" "+Database.str(a,"batch_code")+(overlap?" (overlaps selected time)":""));}
        String state="AVAILABLE",why="Free for selected interval";if(!s.blocked().isEmpty()){state="LOCKED";why=s.blocked();}else if(code.equals(s.current())){state="CURRENT";why="Already assigned to this session";}else if(!status.equals("ACTIVE")){state=status;why="Room is not active";}else if(busy){state="BUSY";why="Overlapping reservation";}else if(cap<s.enrolled()){state="TOO SMALL";why="Requires "+s.enrolled()+" seats";}
        source.add(new Room(id,code,Database.str(l,"lab_name"),Database.str(l,"location"),cap,state,why,bookings.isEmpty()?"No reservations on "+d:"Bookings: "+String.join(" | ",bookings)));}
      // Fit the room list to its actual content: two rooms must not create a
      // giant empty panel, while long lists retain their own scrolling area.
      rooms.setPrefHeight(Math.min(390,Math.max(165,source.size()*94)));
      summary.setText(source.stream().filter(Room::available).count()+" / "+source.size()+" rooms available for the selected interval. All room bookings on that date are shown below.");filter.run();
      }catch(Exception ex){source.clear();summary.setText("");error.setText("Could not load rooms: "+FxDialogs.message(ex));}validate.run();};
    sessionSearch.textProperty().addListener((o,a,b)->{session.setValue(null);sf.setPredicate(x->match(x.toString(),b));if(sf.size()==1)session.setValue(sf.get(0));});session.valueProperty().addListener((o,a,b)->reload.run());roomSearch.textProperty().addListener((o,a,b)->filter.run());availableOnly.selectedProperty().addListener((o,a,b)->filter.run());rooms.getSelectionModel().selectedItemProperty().addListener((o,a,b)->validate.run());note.textProperty().addListener((o,a,b)->validate.run());
    Button refresh=new Button("Refresh rooms"),add=new Button("Add Computer Lab");refresh.setOnAction(e->reload.run());add.setOnAction(e->{FxDialogs.form("New laboratory",new String[]{"Laboratory code","Name","Location","Capacity","Status ACTIVE/MAINTENANCE/INACTIVE"},new String[]{"","","","20","ACTIVE"},a->new SchedulingController().saveLab(null,a[0],a[1],a[2],Integer.parseInt(a[3]),a[4]));reload.run();});
    // Keep the search and selection controls at the top, notes at the bottom,
    // and let ONLY the room list grow/scroll. No large blank area in a maximized window.
    FlowPane options=new FlowPane(9,6,availableOnly,refresh,add);
    options.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
    VBox top=new VBox(6,label("1. Find practical session"),sessionSearch,session,info,
      new Separator(),label("2. Compare rooms at the selected time"),roomSearch,options,summary);
    VBox bottom=new VBox(5,label("3. Notes"),note,error);
    BorderPane form=new BorderPane();
    form.getStyleClass().add("room-assignment-form");
    form.setTop(top);form.setCenter(rooms);form.setBottom(bottom);
    BorderPane.setMargin(rooms,new Insets(9,0,9,0));
    var bounds=FxDialogs.activeScreenBounds();
    dialog.getDialogPane().getStyleClass().add("room-assignment-dialog");
    dialog.getDialogPane().setPrefWidth(Math.min(bounds.getWidth()>=1600?980:900,bounds.getWidth()-72));
    // Use the computed form height, not a fixed 735px sheet with a large blank area.
    dialog.getDialogPane().setPrefHeight(Region.USE_COMPUTED_SIZE);
    if(bounds.getHeight()<900){
      // On short laptop displays preserve access to every input and the footer buttons.
      // On larger displays only the room list scrolls and fills available space.
      ScrollPane compactScroll=new ScrollPane(form);
      compactScroll.setFitToWidth(true);
      compactScroll.setFitToHeight(true);
      compactScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
      compactScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
      compactScroll.setPrefViewportHeight(Math.min(625,Math.max(350,bounds.getHeight()-260)));
      compactScroll.getStyleClass().add("room-assignment-scroll");
      dialog.getDialogPane().setContent(compactScroll);
    } else dialog.getDialogPane().setContent(form);
    Session initial=sessions.stream().filter(s->selectedSession!=null&&s.id()==selectedSession).findFirst().orElseGet(()->sessions.stream().filter(s->s.blocked().isEmpty()).findFirst().orElse(null));session.setValue(initial);reload.run();
    saveButton.addEventFilter(javafx.event.ActionEvent.ACTION,e->{try{Session s=session.getValue();Room r=rooms.getSelectionModel().getSelectedItem();if(s==null||r==null||!s.blocked().isEmpty()||!r.available())throw new IllegalArgumentException("Select an available room for an unlocked session.");new SchedulingController().allocateLab(s.id(),r.id(),note.getText().strip());}catch(Exception ex){reload.run();error.setText("Not saved: "+FxDialogs.message(ex));e.consume();}});dialog.showAndWait();
  }
}
