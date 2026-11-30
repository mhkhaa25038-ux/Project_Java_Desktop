package com.labsync.view;

import com.labsync.service.IncidentService;
import com.labsync.service.IncidentService.TeachingSession;
import com.labsync.service.IncidentService.RoomComputer;
import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.util.*;

/** Report a failed computer during a live session, without manually typing database IDs. */
public final class FxInstructorIncidentDialog {
  private FxInstructorIncidentDialog(){}

  public static boolean open() throws Exception {
    List<TeachingSession> sessions=IncidentService.ongoingTeachingSessions();
    if(sessions.isEmpty()){
      FxDialogs.info("There are no ONGOING practical sessions with a lab assignment for this instructor account.\n\n"+
        "To report a faulty computer, the session must be SCHEDULED, the current time must fall within the session time, " +
        "the instructor must be assigned, and a lab must be selected. Check these requirements and try again.");
      return false;
    }
    Dialog<ButtonType> dialog=new Dialog<>();
    dialog.setTitle("LabSync • Report Fault During Teaching");
    FxDialogs.style(dialog);
    dialog.setResizable(true);
    ButtonType submit=new ButtonType("Send to Technical Staff",ButtonBar.ButtonData.OK_DONE);
    dialog.getDialogPane().getButtonTypes().addAll(submit,new ButtonType("Close",ButtonBar.ButtonData.CANCEL_CLOSE));
    var bounds=FxDialogs.activeScreenBounds();
    dialog.getDialogPane().setPrefWidth(Math.min(bounds.getWidth()>=1600?785:660,bounds.getWidth()-64));
    Label heading=new Label("Report a Faulty Computer in the Lab");
    heading.getStyleClass().add("incident-report-heading");
    Label help=new Label("Only computers in the lab assigned to your current session can be selected. The ticket will appear in the technical staff notification center.");
    help.setWrapText(true); help.getStyleClass().add("subtitle");
    ComboBox<TeachingSession> session=new ComboBox<>();session.getItems().setAll(sessions);
    session.setMaxWidth(Double.MAX_VALUE);
    session.setTooltip(new Tooltip("Assigned session currently in progress with a lab reservation"));
    ComboBox<RoomComputer> machine=new ComboBox<>();machine.setMaxWidth(Double.MAX_VALUE);
    machine.setVisibleRowCount(12);
    machine.setPromptText("Loading computers...");
    machine.setCellFactory(view->new ListCell<>(){
      @Override protected void updateItem(RoomComputer item,boolean empty){
        super.updateItem(item,empty);setText(empty||item==null?null:item.toString());
      }
    });
    machine.setButtonCell(new ListCell<>(){
      @Override protected void updateItem(RoomComputer item,boolean empty){
        super.updateItem(item,empty);
        setText(item==null?machine.getPromptText():item.toString());
        setStyle("-fx-text-fill: #34252B; -fx-font-weight: bold;");
      }
    });
    machine.promptTextProperty().addListener((obs,oldPrompt,newPrompt)->{
      if(machine.getValue()==null && machine.getButtonCell()!=null)
        machine.getButtonCell().setText(newPrompt);
    });
    Label availability=new Label("Checking computers assigned to the session lab...");
    availability.getStyleClass().add("subtitle");availability.setWrapText(true);
    Button reloadMachines=new Button("Reload Computer List",FxIcon.of("refresh"));
    reloadMachines.getStyleClass().add("refresh-action");
    reloadMachines.setTooltip(new Tooltip("Use this after technical staff have assigned computers to the lab."));
    TextField title=new TextField();title.setPromptText("Example: Computer does not power on");title.setMaxWidth(Double.MAX_VALUE);
    TextArea description=new TextArea();description.setPromptText("Describe the fault, its impact on the lesson, and the computer's location...");
    description.setPrefRowCount(3);description.setWrapText(true);
    ComboBox<String> severity=new ComboBox<>();severity.getItems().addAll("LOW","MEDIUM","HIGH","CRITICAL");
    severity.setConverter(new javafx.util.StringConverter<>(){
      @Override public String toString(String code){return switch(code==null?"":code){
        case "LOW"->"Low";case "MEDIUM"->"Medium";case "HIGH"->"High – Disrupts Class";
        case "CRITICAL"->"Critical";default->code==null?"":code;};}
      @Override public String fromString(String text){return text;}
    });
    severity.getSelectionModel().select("HIGH");severity.setMaxWidth(Double.MAX_VALUE);
    Label error=new Label();error.setWrapText(true);error.getStyleClass().add("form-error");
    FxIncidentImage image=new FxIncidentImage(null);
    VBox content=new VBox(8,heading,help,new Label("1. Ongoing Practical Session"),session,
      new Label("2. Affected Computer"),machine,availability,reloadMachines,new Label("3. Severity"),severity,
      new Label("4. Incident Title"),title,new Label("5. Detailed Description"),description,image,error);
    description.setMaxHeight(Double.MAX_VALUE);VBox.setVgrow(description,Priority.ALWAYS);
    content.setPadding(new Insets(18));content.getStyleClass().add("teacher-incident-form");
    for(int i: new int[]{2,4,8,10,12})content.getChildren().get(i).getStyleClass().add("form-label");
    ScrollPane scroll=new ScrollPane(content);scroll.setFitToWidth(true);
    scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
    scroll.setPrefViewportHeight(Math.min(600,Math.max(285,bounds.getHeight()-275)));
    dialog.getDialogPane().setContent(scroll);
    // Do not rely on ComboBox.onAction for the initial, programmatic selection.
    // JavaFX may not deliver an ActionEvent for selectFirst(), leaving an empty dropdown.
    Runnable loadMachines=()->{
      machine.getSelectionModel().clearSelection();
      machine.setValue(null);
      machine.getItems().clear();
      machine.setDisable(true);
      error.setText("");
      TeachingSession item=session.getValue();
      if(item==null){
        machine.setPromptText("Select a practical session first");
        availability.getStyleClass().remove("form-error");
        availability.setText("No practical session selected.");
        return;
      }
      try{
        List<RoomComputer> computers=IncidentService.sessionComputers(item.id());
        machine.getItems().setAll(computers);
        boolean empty=computers.isEmpty();
        machine.setDisable(empty);
        machine.setPromptText(empty?"Lab "+item.lab()+" has no available computers":"Select a computer from lab "+item.lab()+"...");
        availability.getStyleClass().remove("form-error");
        if(empty){
          availability.getStyleClass().add("form-error");
          availability.setText("No computers are assigned to lab "+item.lab()+" for this session. " +
            "Sign in as Technical Staff: Computers → Computer Placement → Assign / Move Computer " +
            "to lab "+item.lab()+". Then reopen this dialog or select Reload Computer List. " +
            "Cannot submit a ticket without identifying a computer.");
        }else{
          availability.setText("Lab "+item.lab()+" has "+computers.size()+" registered computers. " +
            "Select the faulty computer by its asset code.");
        }
      }catch(Exception ex){
        machine.setPromptText("Failed to Load Computer List");
        if(!availability.getStyleClass().contains("form-error"))availability.getStyleClass().add("form-error");
        availability.setText("Could not load computers for lab "+item.lab()+". Check the database connection and reload.");
        error.setText("Computer list loading error: "+FxDialogs.message(ex));
      }
    };
    session.getSelectionModel().selectedItemProperty().addListener((obs,previous,current)->loadMachines.run());
    reloadMachines.setOnAction(e->loadMachines.run());
    // Always load explicitly at startup instead of waiting for the user to reselect a session.
    session.getSelectionModel().selectFirst();
    if(machine.getItems().isEmpty() && availability.getText().startsWith("Checking"))loadMachines.run();
    final boolean[] sent={false};
    // No machine -> no report. A blank selection must never create an invalid incident.
    dialog.getDialogPane().lookupButton(submit).disableProperty().bind(machine.valueProperty().isNull());
    dialog.getDialogPane().lookupButton(submit).addEventFilter(ActionEvent.ACTION,event->{
      if(session.getValue()==null||machine.getValue()==null||severity.getValue()==null||
          title.getText().isBlank()||description.getText().isBlank()){
        error.setText("Select a session, computer, and severity, and complete the incident title and description.");event.consume();return;
      }
      try{
        String code=IncidentService.reportTeachingIncident(session.getValue().id(),machine.getValue().id(),
          title.getText().trim(),description.getText().trim(),severity.getValue(),image.bytes());
        sent[0]=true;
        FxDialogs.info("Ticket "+code+" has been sent to Technical Staff.\n"+
          "The computer is now marked FAULTY. Follow the ticket in the incident list and notification center.");
      }catch(Exception ex){error.setText(FxDialogs.message(ex));event.consume();}
    });
    dialog.showAndWait();
    return sent[0];
  }
}
