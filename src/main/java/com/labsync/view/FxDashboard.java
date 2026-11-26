package com.labsync.view;

import com.labsync.common.StatusPalette;

import com.labsync.service.OverviewService;
import com.labsync.service.OverviewService.Lesson;
import com.labsync.service.OverviewService.Metric;
import com.labsync.service.OverviewService.Snapshot;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.chart.*;
import javafx.collections.FXCollections;
import javafx.concurrent.Task;
import javafx.scene.layout.*;
import java.time.format.DateTimeFormatter;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.util.Locale;
import java.util.List;

/** Pastel overview following the approved LabSync reference, with real role-scoped DB data. */
public final class FxDashboard extends BorderPane {
  private static final DateTimeFormatter DAY=DateTimeFormatter.ofPattern("dd/MM/yyyy · HH:mm");
  private final GridPane counters=new GridPane();
  private final java.util.List<Metric> visibleMetrics=new java.util.ArrayList<>();
  private double availableMetricsWidth=900;
  private double lastLaidOutWidth=-1;
  private int lastColumnCount=-1;
  private int lastCardCount=-1;
  private volatile boolean loading;
  private volatile long lastLoadedAt;
  private final VBox nextLessons=new VBox(0);
  private final VBox alerts=new VBox(13);
  private final GridPane analytics=new GridPane();
  private final GridPane lower=new GridPane();
  private int lastPanelColumns=-1;
  private final Label refreshed=new Label();
  private final String role;
  private final Runnable openCalendar;
  private final Runnable openIssues;
  private final VBox body=new VBox(15);

  public FxDashboard(String role,String userName,Runnable openCalendar,Runnable openGuide,Runnable openIssues){
    this.role=role;this.openCalendar=openCalendar;this.openIssues=openIssues;
    getStyleClass().add("dashboard-page");
    // Reference-inspired welcome card. The signed-in person's name and the date are real, not demo data.
    LocalDateTime now=LocalDateTime.now();
    String greeting=now.getHour()<11?"Good morning":now.getHour()<17?"Good afternoon":"Good evening";
    String displayName=cleanDisplayName(userName);
    String[] words=displayName.split("\\s+");
    if(words.length>0)displayName=words[words.length-1];
    Label eyebrow=new Label(now.format(DateTimeFormatter.ofPattern("EEEE, dd/MM/yyyy",Locale.ENGLISH)).toUpperCase(Locale.ENGLISH));
    eyebrow.getStyleClass().add("welcome-eyebrow");
    Label title=new Label(greeting+", "+displayName);title.getStyleClass().add("welcome-title");
    title.setWrapText(true);
    Label subtitle=new Label("Computer lab operations and schedules available to your account.");
    subtitle.getStyleClass().add("welcome-subtitle");subtitle.setWrapText(true);
    refreshed.getStyleClass().add("dashboard-update");
    Button guide=new Button("Guide",FxIcon.of("book"));guide.getStyleClass().add("welcome-guide-button");guide.setOnAction(e->openGuide.run());
    Button reload=new Button("Refresh",FxIcon.of("refresh"));reload.getStyleClass().add("welcome-refresh-button");reload.setOnAction(e->refresh());
    Button week=new Button("View Timetable",FxIcon.of("calendar"));week.getStyleClass().add("welcome-calendar-button");week.setOnAction(e->openCalendar.run());
    FlowPane actions=new FlowPane(9,9,guide,reload,week);actions.setAlignment(Pos.CENTER_RIGHT);
    HBox introMeta=new HBox(12,eyebrow,refreshed);introMeta.setAlignment(Pos.CENTER_LEFT);
    VBox introText=new VBox(6,introMeta,title,subtitle);introText.setMinWidth(225);introText.setPrefWidth(390);
    actions.setPrefWrapLength(375);
    FlowPane intro=new FlowPane(16,10,introText,actions);intro.setAlignment(Pos.CENTER_LEFT);
    intro.getStyleClass().add("dashboard-welcome");

    counters.getStyleClass().add("kpi-grid");
    counters.setAlignment(Pos.TOP_LEFT);
    counters.setHgap(12);counters.setVgap(12);
    Label lessonHeading=new Label("Upcoming Practical Sessions");lessonHeading.getStyleClass().add("dashboard-panel-title");
    StackPane lessonIcon=new StackPane(FxIcon.of("calendar"));lessonIcon.getStyleClass().add("panel-heading-icon");
    Label lessonNote=new Label("Scheduled sessions to monitor");lessonNote.getStyleClass().add("panel-heading-subtitle");
    VBox lessonText=new VBox(2,lessonHeading,lessonNote);
    HBox lessonTitle=new HBox(10,lessonIcon,lessonText);lessonTitle.setAlignment(Pos.CENTER_LEFT);
    Button viewAll=new Button("View Schedule",FxIcon.of("eye"));viewAll.getStyleClass().add("panel-view-button");viewAll.setOnAction(e->openCalendar.run());
    Region fill=new Region();HBox.setHgrow(fill,Priority.ALWAYS);
    HBox lessonHeader=new HBox(8,lessonTitle,fill,viewAll);lessonHeader.setAlignment(Pos.CENTER_LEFT);
    lessonHeader.getStyleClass().add("panel-headline-row");
    GridPane columns=lessonGrid(
      tableLabel("CLASS"),tableLabel("LAB"),tableLabel("TIME"),tableLabel("STATUS"));
    columns.getStyleClass().add("dashboard-table-heading");
    VBox upcomingBox=new VBox(0,lessonHeader,columns,nextLessons);
    upcomingBox.getStyleClass().add("dashboard-panel");
    upcomingBox.setMinWidth(0);
    Label alertHeading=new Label("Needs Attention");alertHeading.getStyleClass().add("dashboard-panel-title");
    StackPane alertIcon=new StackPane(FxIcon.of("warning"));alertIcon.getStyleClass().addAll("panel-heading-icon","panel-heading-danger");
    HBox alertTitle=new HBox(10,alertIcon,alertHeading);alertTitle.setAlignment(Pos.CENTER_LEFT);
    alertTitle.getStyleClass().add("panel-headline-row");
    VBox alertBox=new VBox(12,alertTitle,alerts);alertBox.getStyleClass().add("dashboard-panel");
    alertBox.setMinWidth(0);alertBox.setMaxWidth(Double.MAX_VALUE);
    lower.setHgap(16);lower.setVgap(16);lower.getStyleClass().add("dashboard-lower");
    lower.getChildren().addAll(upcomingBox,alertBox);
    analytics.setHgap(16);analytics.setVgap(16);
    analytics.getStyleClass().add("dashboard-analytics");
    body.getChildren().addAll(intro,counters,analytics,lower);
    body.setPadding(new Insets(18,20,22,20));
    body.getStyleClass().add("dashboard-body");
    // Recompute layout from the actual viewport; fixed min-width cards caused clipping.
    ScrollPane scroll=new ScrollPane(body);scroll.setFitToWidth(true);
    scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
    scroll.getStyleClass().add("dashboard-scroll");
    // Single stable viewport signal. Do not react to both viewport and outer scroll width:
    // repeated grid rebuilds could trigger scrollbars and create visible layout oscillation.
    scroll.viewportBoundsProperty().addListener((obs,oldBounds,bounds)->{
      if(bounds.getWidth()>0)layoutMetrics(bounds.getWidth()-40);
    });
    setCenter(scroll);
    refresh();
  }

  private static String cleanDisplayName(String raw){
    String value=raw==null||raw.isBlank()?"you":raw.trim();
    value=value.replaceAll("\\s*\\((?i:demo)\\)\\s*$","").trim();
    return value.isBlank()?"you":value;
  }
  /** Database reads happen off the JavaFX application thread to avoid visible UI freezes. */
  public void refresh(){
    if(loading)return;
    loading=true;
    refreshed.setText("· Updating data…");
    Task<Snapshot> job=new Task<>(){
      @Override protected Snapshot call() throws Exception{return OverviewService.dashboard();}
    };
    job.setOnSucceeded(event->{
      loading=false;
      lastLoadedAt=System.nanoTime();
      renderSnapshot(job.getValue());
    });
    job.setOnFailed(event->{
      loading=false;
      String message=FxDialogs.message(job.getException());
      refreshed.setText("· Data could not be updated");
      if(visibleMetrics.isEmpty()){
        nextLessons.getChildren().setAll(new Label("Failed to load metrics: "+message));
      }
    });
    Thread worker=new Thread(job,"labsync-dashboard-readonly");
    worker.setDaemon(true);worker.start();
  }

  /** Opening the home page again should not rebuild charts or query MySQL every click. */
  public void refreshIfStale(){
    if(!loading && (lastLoadedAt==0 || System.nanoTime()-lastLoadedAt>30_000_000_000L))refresh();
  }

  private void renderSnapshot(Snapshot snapshot){
    visibleMetrics.clear();nextLessons.getChildren().clear();alerts.getChildren().clear();
    visibleMetrics.addAll(snapshot.metrics());
    buildAnalytics(snapshot);
    lastColumnCount=-1;  // Force a single card regeneration after the data actually changes.
    layoutMetrics(availableMetricsWidth);
      List<Lesson> lessons=snapshot.upcoming();
      if(lessons.isEmpty()){
        Label empty=new Label("No upcoming practical sessions.");empty.getStyleClass().add("empty-state");
        nextLessons.getChildren().add(empty);
      } else for(Lesson lesson:lessons)nextLessons.getChildren().add(lessonRow(lesson));
      long bad=0;
      for(Metric metric:snapshot.metrics())if(metric.label().toLowerCase().contains("faulty computers"))bad=metric.value();
      if(bad>0){
        Label warning=new Label(bad+" faulty computers reported");warning.getStyleClass().add("alert-title");
        Label detail=new Label("Inspect and assign a technician to avoid disrupting practical sessions.");
        detail.setWrapText(true);detail.getStyleClass().add("alert-description");
        StackPane warningIcon=new StackPane(FxIcon.of("warning"));warningIcon.getStyleClass().add("alert-warning-icon");
        VBox warningBody=new VBox(5,warning,detail);warningBody.setMinWidth(0);
        HBox note=new HBox(12,warningIcon,warningBody);note.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(warningBody,Priority.ALWAYS);
        note.getStyleClass().add("dashboard-alert");
        alerts.getChildren().add(note);
        if("TRAINING_STAFF".equals(role)){
          Label info=new Label("Information from equipment records; technical staff are responsible for resolution.");
          info.setWrapText(true);info.getStyleClass().add("alert-guidance");
          info.setGraphic(FxIcon.of("shield"));info.setGraphicTextGap(8);
          alerts.getChildren().add(info);
        }
        if("TECHNICAL_STAFF".equals(role)||"ADMINISTRATOR".equals(role)){
          Button see=new Button("View Faulty Computers",FxIcon.of("warning"));see.getStyleClass().add("primary-button");
          see.setMaxWidth(Double.MAX_VALUE);see.setOnAction(e->openIssues.run());alerts.getChildren().add(see);
        }
      } else {
        Label okay=new Label("No faulty computers in the current data scope.");
        okay.getStyleClass().add("dashboard-ok");okay.setWrapText(true);
        okay.setGraphic(FxIcon.of("check"));okay.setGraphicTextGap(8);alerts.getChildren().add(okay);
      }
      Button rooms=new Button("Open Lab Schedule",FxIcon.of("calendar"));rooms.setMaxWidth(Double.MAX_VALUE);
      rooms.getStyleClass().add("alert-calendar-button");
      rooms.setOnAction(e->openCalendar.run());alerts.getChildren().add(rooms);
      refreshed.setText("· Updated " + java.time.LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")));
  }

  /** Responsive KPI layout; only rebuild when breakpoint or actual metrics change. */
  private void layoutMetrics(double viewportWidth){
    if(viewportWidth<200)return;
    availableMetricsWidth=Math.max(300,viewportWidth);
    int n=visibleMetrics.size();
    // On ordinary laptop widths, six metrics display in a balanced 3 x 2 layout.
    int cols=availableMetricsWidth>=740?Math.min(3,n):availableMetricsWidth>=460?Math.min(2,n):1;
    cols=Math.max(1,cols);
    boolean rebuild=cols!=lastColumnCount||n!=lastCardCount;
    // Ignore tiny scrollbar/viewport measurement noise to avoid re-entrant layout changes.
    if(!rebuild && Math.abs(lastLaidOutWidth-availableMetricsWidth)<10)return;
    lastLaidOutWidth=availableMetricsWidth;
    if(rebuild){
      lastColumnCount=cols;lastCardCount=n;
      counters.getChildren().clear();counters.getColumnConstraints().clear();
      for(int c=0;c<cols;c++){
        ColumnConstraints constraint=new ColumnConstraints();
        constraint.setPercentWidth(100.0/cols);constraint.setMinWidth(0);
        constraint.setHgrow(Priority.ALWAYS);counters.getColumnConstraints().add(constraint);
      }
      int i=0;
      for(Metric metric:visibleMetrics){
        VBox card=metricCard(metric,i);
        GridPane.setHgrow(card,Priority.ALWAYS);GridPane.setFillWidth(card,true);
        counters.add(card,i%cols,i/cols);i++;
      }
    }
    // Explicit responsive grid constraints: panels always fill the whole workspace.
    // The previous FlowPane's manual preferred widths could wrap the second panel
    // and strand a large blank region on the right side of the screen.
    boolean twoColumns=availableMetricsWidth>=760;
    int columns=twoColumns?2:1;
    if(columns!=lastPanelColumns){
      lastPanelColumns=columns;
      configurePanelGrid(analytics,twoColumns,61,39);
      configurePanelGrid(lower,twoColumns,61,39);
    }
  }

  private static void configurePanelGrid(GridPane grid,boolean twoColumns,double mainPercent,double sidePercent){
    grid.getColumnConstraints().clear();
    if(twoColumns){
      ColumnConstraints main=new ColumnConstraints();main.setPercentWidth(mainPercent);main.setHgrow(Priority.ALWAYS);
      ColumnConstraints side=new ColumnConstraints();side.setPercentWidth(sidePercent);side.setHgrow(Priority.ALWAYS);
      grid.getColumnConstraints().addAll(main,side);
    }else{
      ColumnConstraints full=new ColumnConstraints();full.setPercentWidth(100);full.setHgrow(Priority.ALWAYS);
      grid.getColumnConstraints().add(full);
    }
    for(int i=0;i<grid.getChildren().size();i++){
      javafx.scene.Node panel=grid.getChildren().get(i);
      GridPane.setConstraints(panel,twoColumns?i:0,twoColumns?0:i);
      GridPane.setHgrow(panel,Priority.ALWAYS);
      GridPane.setVgrow(panel,Priority.NEVER);
      GridPane.setFillWidth(panel,true);
      if(panel instanceof Region region){region.setMinWidth(0);region.setMaxWidth(Double.MAX_VALUE);}
    }
  }

/** Read-only visualizations. All numbers originate in OverviewService, not sample values. */
private void buildAnalytics(Snapshot snapshot){
  analytics.getChildren().clear();
  if(snapshot.metrics().isEmpty())return;

  CategoryAxis categories=new CategoryAxis();
  categories.setLabel(null);
  categories.setTickLabelRotation(0);
  NumberAxis quantities=new NumberAxis();
  quantities.setLabel("Count");
  quantities.setForceZeroInRange(true);
  BarChart<String,Number> bars=new BarChart<>(categories,quantities);
  bars.setTitle(null);bars.setLegendVisible(false);bars.setAnimated(false);
  bars.setCategoryGap(12);bars.setBarGap(5);bars.setPrefHeight(270);
  bars.setMinWidth(0);
  XYChart.Series<String,Number> series=new XYChart.Series<>();
  for(Metric m:snapshot.metrics()){
    XYChart.Data<String,Number> entry=new XYChart.Data<>(shortMetricLabel(m.label()),m.value());
    entry.nodeProperty().addListener((obs,previous,node)->{
      if(node!=null){
        node.setStyle("-fx-bar-fill: "+StatusPalette.chartColor(m.label())+";");
        Tooltip.install(node,new Tooltip(m.label()+": "+m.value()+" — "+m.meaning()));
      }
    });
    series.getData().add(entry);
  }
  bars.getData().add(series);
  VBox left=new VBox(7,chartHeading("Operational Statistics"),
    chartNote("Counts by indicator, loaded directly from the system."),bars);
  left.getStyleClass().add("chart-panel");left.setMinWidth(0);
  VBox.setVgrow(bars,Priority.ALWAYS);

  long working=snapshot.workingComputers(),total=snapshot.totalComputers();
  VBox right=new VBox(7);right.getStyleClass().add("chart-panel");right.setMinWidth(0);
  if(total>0){
    right.getChildren().addAll(chartHeading("Computer Status"),
      chartNote("Working computers compared with all computers in the system."));
    PieChart pie=new PieChart(FXCollections.observableArrayList(
      new PieChart.Data("Working",working),
      new PieChart.Data("Other",Math.max(0,total-working))));
    pie.setAnimated(false);pie.setLegendVisible(true);pie.setLabelsVisible(false);
    pie.setStartAngle(90);pie.setPrefHeight(275);pie.setMinWidth(0);
    right.getChildren().add(pie);
    long percent=Math.round(100.0*working/total);
    Label summary=new Label(working+" / "+total+" working computers ("+percent+"%)");
    summary.getStyleClass().add("chart-summary");summary.setWrapText(true);
    right.getChildren().add(summary);
    for(PieChart.Data piece:pie.getData()){
      piece.nodeProperty().addListener((o,old,node)->{
        if(node!=null){
          node.setStyle("-fx-pie-color: "+(piece.getName().equals("Working")?"#16824B":"#B8AEB4")+";");
          Tooltip.install(node,new Tooltip(piece.getName()+": "+(long)piece.getPieValue()+" computers"));
        }
      });
    }
  }else if("INSTRUCTOR".equals(role) && snapshot.metrics().size()>=3){
    Metric upcoming=snapshot.metrics().get(1),completed=snapshot.metrics().get(2);
    right.getChildren().addAll(chartHeading("Instructor Sessions"),
      chartNote("Compares upcoming and completed sessions; cancelled sessions are excluded."));
    if(upcoming.value()+completed.value()>0){
      PieChart pie=new PieChart(FXCollections.observableArrayList(
        new PieChart.Data("Upcoming",upcoming.value()),
        new PieChart.Data("Completed",completed.value())));
      pie.setLegendVisible(true);pie.setLabelsVisible(false);
      pie.setAnimated(false);pie.setPrefHeight(275);pie.setMinWidth(0);
      right.getChildren().add(pie);
      for(PieChart.Data piece:pie.getData()){
        piece.nodeProperty().addListener((o,old,node)->{
          if(node!=null)node.setStyle("-fx-pie-color: "+(piece.getName().equals("Completed")?"#16824B":"#B77918")+";");
        });
      }
    }else right.getChildren().add(chartNote("No sessions in either status."));
  }else{
    right.getChildren().addAll(chartHeading("Computer Status"),
      chartNote("No computer data available for the status chart."));
  }
  analytics.getChildren().setAll(left,right);
  // Re-establish responsive constraints for new chart panels after a snapshot refresh.
  configurePanelGrid(analytics,lastPanelColumns==2,61,39);
}
private static String shortMetricLabel(String label){
  return switch(label){
    case "Students" -> "Students";
    case "Active Classes" -> "Classes";
    case "Active Enrollments", "Active Students" -> "Enrolled";
    case "Active Labs" -> "Labs";
    case "Upcoming Sessions", "Upcoming Teaching Sessions" -> "Upcoming";
    case "Completed Sessions" -> "Completed";
    case "Assigned Classes" -> "Assigned";
    case "Faulty Computers" -> "Faulty Computers";
    case "Working Computers" -> "Working";
    case "Unclosed Incidents" -> "Incidents";
    default -> label.length()>14?label.substring(0,13)+"…":label;
  };
}
private static Label chartHeading(String text){
  Label label=new Label(text);label.getStyleClass().add("chart-title");return label;
}
private static Label chartNote(String text){
  Label label=new Label(text);label.getStyleClass().add("chart-subtitle");label.setWrapText(true);return label;
}

  private VBox metricCard(Metric m,int index){
    String iconName=switch(index%6){case 0->"people";case 1->"book";case 2->"shield";
      case 3->"monitor";case 4->"calendar";default->"warning";};
    StackPane graphic=new StackPane(FxIcon.of(iconName));graphic.getStyleClass().add("kpi-icon");
    Label number=new Label(Long.toString(m.value()));number.getStyleClass().add("dashboard-kpi-value");
    Label heading=new Label(m.label());heading.getStyleClass().add("dashboard-kpi-label");heading.setWrapText(true);
    Label detail=new Label(m.meaning());detail.getStyleClass().add("kpi-description");detail.setWrapText(true);
    Region spacer=new Region();HBox.setHgrow(spacer,Priority.ALWAYS);
    HBox top=new HBox(12,graphic,spacer,number);top.setAlignment(Pos.CENTER_LEFT);
    VBox card=new VBox(5,top,heading,detail);
    card.getStyleClass().addAll("dashboard-kpi","dashboard-kpi-"+(index%6));
    String indicator=StatusPalette.chartColor(m.label());
    if(!"#776D73".equals(indicator))card.getStyleClass().add(
      "#16824B".equals(indicator)?"dashboard-kpi-success":
      "#B42335".equals(indicator)?"dashboard-kpi-danger":"dashboard-kpi-warning");
    card.setMinWidth(0);card.setMaxWidth(Double.MAX_VALUE);
    card.setMinHeight(118);card.setPrefHeight(128);card.setMaxHeight(165);
    return card;
  }
  private static Label tableLabel(String text){
    Label label=new Label(text);label.setWrapText(true);label.setMaxWidth(Double.MAX_VALUE);
    return label;
  }
  private static GridPane lessonGrid(Label batch,Label lab,Label when,Label state){
    GridPane grid=new GridPane();grid.setHgap(8);grid.setVgap(2);
    double[] widths={33,18,31,18};
    for(double size:widths){
      ColumnConstraints c=new ColumnConstraints();c.setPercentWidth(size);c.setMinWidth(0);
      c.setHgrow(Priority.ALWAYS);grid.getColumnConstraints().add(c);
    }
    grid.add(batch,0,0);grid.add(lab,1,0);grid.add(when,2,0);grid.add(state,3,0);
    return grid;
  }
  private GridPane lessonRow(Lesson lesson){
    Label batch=tableLabel(lesson.batch());batch.setGraphic(FxIcon.of("book"));batch.setGraphicTextGap(7);
    Label lab=tableLabel(lesson.lab());lab.setGraphic(FxIcon.of("monitor"));lab.setGraphicTextGap(7);
    Label at=tableLabel(lesson.start().format(DAY));
    Label state=tableLabel(lesson.status().equals("SCHEDULED")?"Upcoming":lesson.status());
    state.getStyleClass().addAll("lesson-status",StatusPalette.cssClass("Dashboard","session_status",lesson.status()));
    GridPane row=lessonGrid(batch,lab,at,state);
    row.getStyleClass().add("dashboard-session-row");return row;
  }
}
