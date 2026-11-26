package com.labsync.view;

import com.labsync.common.StatusPalette;

import com.labsync.service.AttendanceReviewService;
import com.labsync.service.AttendanceReviewService.Session;
import com.labsync.service.AttendanceReviewService.Mark;
import com.labsync.service.AuthService;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.util.List;

/** Attendance dashboard for authorized readers; deliberately exposes no Save/Edit/Delete control. */
public final class FxAttendanceReview extends BorderPane {
  private final ComboBox<Session> sessionChoice=new ComboBox<>();
  private final TableView<Mark> roster=new TableView<>();
  private final Label headline=new Label("Select a practical session to view attendance.");
  private final FlowPane statusTiles=new FlowPane(9,9);
  private final VBox sessionPanel=new VBox(12);
  private final Label errors=new Label();
  private final boolean teacher;
  private boolean loadingSessions;

  public FxAttendanceReview(){this(()->{});}
  public FxAttendanceReview(Runnable onIncidentReported){
    teacher="INSTRUCTOR".equals(AuthService.role());
    getStyleClass().add("attendance-review-page");
    Label title=new Label(teacher?"My Attendance":"Attendance Review");
    title.getStyleClass().add("page-heading");
    Label summary=new Label(teacher
      ?"Only your assigned sessions are shown. Select Take Class Attendance to mark all students and save once."
      :"READ-ONLY MODE · View each session's attendance results. You cannot record, edit, or delete attendance.");
    summary.setWrapText(true);summary.getStyleClass().add("subtitle");
    sessionChoice.setPromptText("Select Class and Practical Session");
    sessionChoice.setPrefWidth(425);sessionChoice.setMaxWidth(630);
    Button reload=new Button("Refresh",FxIcon.of("refresh"));reload.getStyleClass().add("refresh-action");reload.setOnAction(e->refresh());
    FlowPane filter=new FlowPane(10,8,sessionChoice,reload);
    filter.setAlignment(Pos.CENTER_LEFT);filter.setMinWidth(0);
    if(teacher){
      Button mark=new Button("Take Class Attendance",FxIcon.of("check"));
      mark.getStyleClass().add("primary-button");
      mark.setOnAction(e->{
        try { FxAttendanceSheet.open(); refresh(); }
        catch(Exception ex){FxDialogs.error("Could Not Open Attendance",ex);}
      });
      filter.getChildren().add(mark);
      Button incident=new Button("Report Faulty Computer",FxIcon.of("warning"));
      incident.getStyleClass().add("incident-report-action");
      incident.setTooltip(new Tooltip("Report a faulty computer during an ongoing assigned session"));
      incident.setOnAction(e->{
        try{if(FxInstructorIncidentDialog.open())onIncidentReported.run();}
        catch(Exception ex){FxDialogs.error("Could Not Report Computer Fault",ex);}
      });
      filter.getChildren().add(incident);
    }
    headline.getStyleClass().add("attendance-session-title");headline.setWrapText(true);
    StackPane headingIcon=new StackPane(FxIcon.of("calendar"));
    headingIcon.getStyleClass().add("attendance-session-icon");
    VBox sessionText=new VBox(3,new Label("SELECTED PRACTICAL SESSION"),headline);
    sessionText.getChildren().get(0).getStyleClass().add("attendance-session-eyebrow");
    HBox sessionHeading=new HBox(12,headingIcon,sessionText);sessionHeading.setAlignment(Pos.CENTER_LEFT);
    HBox.setHgrow(sessionText,Priority.ALWAYS);
    statusTiles.setAlignment(Pos.CENTER_LEFT);
    statusTiles.getStyleClass().add("attendance-stat-grid");
    sessionPanel.getChildren().addAll(sessionHeading,statusTiles);
    sessionPanel.getStyleClass().add("attendance-session-card");
    sessionPanel.visibleProperty().bind(headline.textProperty().isNotEmpty());
    sessionPanel.managedProperty().bind(sessionPanel.visibleProperty());
    errors.getStyleClass().add("form-error");errors.setWrapText(true);
    errors.visibleProperty().bind(errors.textProperty().isNotEmpty());
    errors.managedProperty().bind(errors.visibleProperty());
    VBox top=new VBox(11,title,summary,filter,sessionPanel,errors);
    top.setPadding(new Insets(17,18,14,18));
    top.widthProperty().addListener((obs,oldWidth,newWidth)->
      filter.setPrefWrapLength(Math.max(1,newWidth.doubleValue()-36)));
    setTop(top);

    TableColumn<Mark,String> code=column("Student Code",Mark::studentCode);
    TableColumn<Mark,String> name=column("Full Name",Mark::name);
    TableColumn<Mark,String> state=column("Attendance Result",m->status(m.state()));
    code.setMinWidth(150);name.setMinWidth(260);state.setMinWidth(180);
    code.setPrefWidth(170);name.setPrefWidth(340);state.setPrefWidth(200);
    state.setCellFactory(c->new TableCell<>(){
      private final Label pill=new Label();
      @Override protected void updateItem(String value,boolean empty){
        super.updateItem(value,empty);setText(null);setGraphic(null);
        if(empty||value==null)return;
        String style=StatusPalette.cssClass("Attendance / Overview","attendance_status",value);
        pill.setText(value);pill.getStyleClass().setAll("status-chip",style);setGraphic(pill);
      }
    });
    roster.getColumns().addAll(code,name,state);
    roster.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
    roster.setPlaceholder(new Label("No students found or no session selected."));
    BorderPane.setMargin(roster,new Insets(0,18,16,18));setCenter(roster);
    sessionChoice.setOnAction(e->{if(!loadingSessions)loadRoster();});
  }

  private static TableColumn<Mark,String> column(String title,
      java.util.function.Function<Mark,String> extractor) {
    TableColumn<Mark,String> col=new TableColumn<>(title);
    col.setCellValueFactory(cell->new ReadOnlyStringWrapper(extractor.apply(cell.getValue())));
    col.setCellFactory(c->new TableCell<>(){
      @Override protected void updateItem(String value,boolean empty){
        super.updateItem(value,empty);setText(empty?null:value);
        setTooltip(empty||value==null?null:new Tooltip(value));
      }
    });
    return col;
  }
  private static String status(String value) {
    return switch(value==null?"":value) {
      case "PRESENT" -> "Present";
      case "ABSENT" -> "Absent";
      case "LATE" -> "Late";
      case "EXCUSED" -> "Excused";
      default -> "Not Recorded";
    };
  }

  /** Reload from MySQL whenever the reader opens the page; never creates duplicate rows. */
  public void refresh() {
    Long keep=sessionChoice.getValue()==null?null:sessionChoice.getValue().id();
    try {
      List<Session> sessions=AttendanceReviewService.sessions();
      loadingSessions=true;
      sessionChoice.getItems().setAll(sessions);
      Session current=null;
      if(keep!=null)for(Session s:sessions)if(s.id()==keep){current=s;break;}
      if(current==null&&!sessions.isEmpty())current=sessions.get(0);
      sessionChoice.setValue(current);
      loadingSessions=false;
      errors.setText("");
      if(current==null){roster.getItems().clear();headline.setText("");statusTiles.getChildren().clear();}
      else loadRoster();
    }catch(Exception ex){
      loadingSessions=false;
      roster.getItems().clear();headline.setText("");statusTiles.getChildren().clear();
      errors.setText("Could not load attendance list: "+FxDialogs.message(ex));
    }
  }
  private void loadRoster() {
    Session selected=sessionChoice.getValue();
    if(selected==null)return;
    try {
      List<Mark> marks=AttendanceReviewService.roster(selected.id());
      roster.setItems(FXCollections.observableArrayList(marks));
      long present=marks.stream().filter(m->"PRESENT".equals(m.state())).count();
      long absent=marks.stream().filter(m->"ABSENT".equals(m.state())).count();
      long late=marks.stream().filter(m->"LATE".equals(m.state())).count();
      long excused=marks.stream().filter(m->"EXCUSED".equals(m.state())).count();
      long remaining=marks.size()-present-absent-late-excused;
      headline.setText(selected.batch()+"  ·  "+selected.instructor()+"  ·  Session #"+selected.id());
      statusTiles.getChildren().setAll(
        statistic("Total Students",marks.size(),"people","attendance-stat-total"),
        statistic("Present",present,"check","attendance-stat-present"),
        statistic("Absent",absent,"warning","attendance-stat-absent"),
        statistic("Late",late,"calendar","attendance-stat-late"),
        statistic("Excused",excused,"shield","attendance-stat-excused"),
        statistic("Not Recorded",remaining,"user","attendance-stat-pending")
      );
      errors.setText("");
    }catch(Exception ex){roster.getItems().clear();statusTiles.getChildren().clear();errors.setText(FxDialogs.message(ex));}
  }
  private static HBox statistic(String label,long count,String icon,String appearance){
    StackPane glyph=new StackPane(FxIcon.of(icon));glyph.getStyleClass().add("attendance-tile-icon");
    Label number=new Label(Long.toString(count));number.getStyleClass().add("attendance-tile-value");
    Label caption=new Label(label);caption.getStyleClass().add("attendance-tile-caption");
    VBox values=new VBox(2,caption,number);
    HBox tile=new HBox(9,glyph,values);tile.setAlignment(Pos.CENTER_LEFT);
    tile.getStyleClass().addAll("attendance-stat-tile",appearance);
    return tile;
  }
}
