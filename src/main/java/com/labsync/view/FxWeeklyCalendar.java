package com.labsync.view;

import com.labsync.service.OverviewService;
import com.labsync.service.OverviewService.Lesson;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.Node;
import javafx.scene.layout.*;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

/** Read-only weekly timetable. Session creation is handled by the Practical Sessions module. */
public final class FxWeeklyCalendar extends BorderPane {
  private static final DateTimeFormatter DATE=DateTimeFormatter.ofPattern("dd/MM/yyyy");
  private static final DateTimeFormatter HOUR=DateTimeFormatter.ofPattern("HH:mm");
  private static final DateTimeFormatter SHORT_DATE=DateTimeFormatter.ofPattern("dd/MM");
  private static final String[] DAYS={"MONDAY","TUESDAY","WEDNESDAY","THURSDAY","FRIDAY","SATURDAY","SUNDAY"};
  private final boolean canEdit;
  private java.util.function.LongConsumer onSelect;
  public void onSelect(java.util.function.LongConsumer callback){onSelect=callback;}
  public void searchFor(String query){search.setText(query==null?"":query);}
  private final Label weekLabel=new Label();
  private final Label countLabel=new Label();
  private final DatePicker picker=new DatePicker(LocalDate.now());
  private final ComboBox<String> states=new ComboBox<>();
  private final GridPane schedule=new GridPane();
  private final VBox scrollBody=new VBox(8);
  private final FlowPane controls;
  private final Button reload;
  private final ScrollPane sc;
  private Node embeddedToolbar;
  private int dayColumns=7;
  private LocalDate monday=LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
  private boolean updatingPicker;
  private LocalDate focusedDate;
  private final TextField search=new TextField();
  private List<Lesson> cachedEvents=List.of();
  private boolean loadFailed;

  public FxWeeklyCalendar(boolean canEdit, Runnable openSessions) {
    this.canEdit=canEdit;
    getStyleClass().add("calendar-page");
    setMinSize(0,0);
    Label title=new Label("Weekly Timetable");title.getStyleClass().add("page-heading");
    Label help=new Label("Select a session card for details. Scroll down to view all days and sessions.");
    help.setWrapText(true);help.getStyleClass().add("subtitle");
    Button previous=new Button("‹ Previous Week");previous.setOnAction(e->{monday=monday.minusWeeks(1);refresh();});
    Button next=new Button("Next Week ›");next.setOnAction(e->{monday=monday.plusWeeks(1);refresh();});
    Button today=new Button("This Week");today.setOnAction(e->{monday=LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));refresh();});
    picker.setPromptText("Select Date");picker.setOnAction(e->{if(!updatingPicker && picker.getValue()!=null){focusedDate=picker.getValue();monday=focusedDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));refresh();}});
    states.getItems().addAll("All (except cancelled)","Upcoming","Completed","Cancelled","All");
    states.getSelectionModel().selectFirst();states.setOnAction(e->refresh());
    reload=new Button("Refresh");reload.setOnAction(e->refresh());
    search.setPromptText("Search class / teacher / room");search.setPrefWidth(215);search.textProperty().addListener((o,a,b)->renderCached());
    controls=new FlowPane(Orientation.HORIZONTAL,8,8,previous,today,next,picker,states,search,reload);
    controls.setMinWidth(0);
    controls.setAlignment(Pos.CENTER_LEFT);
    if(canEdit){Button manage=new Button("Open Session Management");manage.getStyleClass().add("primary-button");manage.setOnAction(e->openSessions.run());controls.getChildren().add(manage);}
    weekLabel.getStyleClass().add("calendar-week-label");
    countLabel.getStyleClass().add("subtitle");countLabel.setWrapText(true);
    FlowPane legend=new FlowPane(8,5,legend("Scheduled","scheduled"),legend("Completed","completed"),legend("Cancelled","cancelled"));
    VBox header=new VBox(9,title,help,controls,weekLabel,legend,countLabel);
    header.setPadding(new Insets(10,14,4,14));header.setMinWidth(0);
    schedule.setHgap(6);schedule.setVgap(8);schedule.setPadding(new Insets(6,7,12,7));
    schedule.setMinWidth(0);schedule.setMaxWidth(Double.MAX_VALUE);
    // One vertical scrolling surface for both the toolbar and the whole calendar.
    // A fixed header previously consumed almost all of a laptop's viewport.
    scrollBody.getChildren().addAll(header,schedule);
    scrollBody.setFillWidth(true);scrollBody.setMinWidth(0);
    scrollBody.setMinHeight(Region.USE_PREF_SIZE);
    sc=new ScrollPane(scrollBody);sc.setFitToHeight(false);sc.setFitToWidth(true);
    sc.setMinSize(0,0);sc.setPannable(true);
    sc.getStyleClass().add("calendar-scroll");
    sc.setVbarPolicy(ScrollPane.ScrollBarPolicy.ALWAYS);
    sc.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
    sc.viewportBoundsProperty().addListener((o,oldBounds,bounds)->{
      double width=bounds.getWidth();if(width<=0)return;
      controls.setPrefWrapLength(Math.max(1,width-28));
      legend.setPrefWrapLength(Math.max(1,width-28));
      // Preserve the seven-day order; wrap into extra rows on narrower windows.
      int columns=Math.max(1,Math.min(7,(int)((width-14+6)/156)));
      if(columns!=dayColumns){dayColumns=columns;renderCached();}
    });
    setCenter(sc);
    refresh();
  }
  /** Embed the session module toolbar in the same scroll surface, not a second fixed header. */
  public void setEmbeddedToolbar(Node toolbar){
    if(embeddedToolbar==toolbar)return;
    if(embeddedToolbar!=null)scrollBody.getChildren().remove(embeddedToolbar);
    embeddedToolbar=toolbar;
    if(toolbar!=null)scrollBody.getChildren().add(0,toolbar);
    // The session module already has search and refresh; avoid duplicate controls.
    boolean standalone=toolbar==null;
    search.setManaged(standalone);search.setVisible(standalone);
    reload.setManaged(standalone);reload.setVisible(standalone);
    sc.setVvalue(0);
  }
  private boolean included(Lesson item){String query=search.getText().strip().toLowerCase(java.util.Locale.ROOT);if(!(item.batch()+" "+item.instructor()+" "+item.lab()).toLowerCase(java.util.Locale.ROOT).contains(query))return false;String filter=states.getValue();return switch(filter==null?"":filter){
    case "Upcoming" -> item.status().equals("SCHEDULED") && item.end().isAfter(java.time.LocalDateTime.now());
    case "Completed" -> item.status().equals("COMPLETED");
    case "Cancelled" -> item.status().equals("CANCELLED");
    case "All" -> true;
    default -> !item.status().equals("CANCELLED");
  };}
  public void focusDate(LocalDate date){focusedDate=date;monday=date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));search.clear();states.getSelectionModel().selectFirst();}
  public void refresh() {
    LocalDate pick=focusedDate!=null&&!focusedDate.isBefore(monday)&&!focusedDate.isAfter(monday.plusDays(6))?focusedDate:monday;
    if(!pick.equals(picker.getValue())){
      updatingPicker=true;
      try{picker.setValue(pick);}finally{updatingPicker=false;}
    } // avoid duplicate queries from programmatic DatePicker updates
    weekLabel.setText("Week: " + DATE.format(monday)+" – "+DATE.format(monday.plusDays(6)));
    try {cachedEvents=OverviewService.week(monday);loadFailed=false;renderCached();}
    catch(Exception ex){loadFailed=true;cachedEvents=List.of();schedule.getChildren().clear();Label error=new Label("Could not load timetable: "+FxDialogs.message(ex));error.setWrapText(true);schedule.add(error,0,0);countLabel.setText("Check the database connection and account permissions.");}
  }
  private void renderCached(){
    if(loadFailed)return;
    schedule.getChildren().clear();schedule.getColumnConstraints().clear();
    List<Lesson> events=cachedEvents;
    int shown=0;
      for(int i=0;i<dayColumns;i++){
        ColumnConstraints column=new ColumnConstraints();column.setPercentWidth(100.0/dayColumns);
        column.setMinWidth(0);column.setHgrow(Priority.ALWAYS);
        schedule.getColumnConstraints().add(column);
      }
      for(int day=0;day<7;day++){
        LocalDate date=monday.plusDays(day);
        VBox col=new VBox(6);col.getStyleClass().add("calendar-day");col.setPadding(new Insets(6));
        col.setMinHeight(120);col.setMinWidth(0);col.setMaxWidth(Double.MAX_VALUE);
        GridPane.setFillWidth(col,true);
        if(date.equals(LocalDate.now()))col.getStyleClass().add("calendar-today");
        if(date.equals(focusedDate))col.getStyleClass().add("calendar-focused-day");
        Label dayName=new Label(DAYS[day].substring(0,3));dayName.getStyleClass().add("calendar-day-name");dayName.setWrapText(true);dayName.setMinWidth(0);
        Label dayDate=new Label(date.format(SHORT_DATE)+(date.equals(LocalDate.now())?" • Today":""));dayDate.getStyleClass().add("calendar-day-date");
        col.getChildren().addAll(dayName,dayDate,new Separator());
        int count=0;
        for(Lesson event:events){
          if(!included(event)||!event.start().toLocalDate().equals(date))continue;
          col.getChildren().add(eventCard(event));count++;shown++;
        }
        if(count==0){Label empty=new Label("Empty");empty.getStyleClass().add("calendar-empty");empty.setWrapText(true);col.getChildren().add(empty);}
        schedule.add(col,day%dayColumns,day/dayColumns);
      }
      countLabel.setText("There are " + shown + " practical sessions matching the current filter • Select a session for details.");
  }
  private Button eventCard(Lesson e){
    Label time=cardLabel(HOUR.format(e.start())+" – "+HOUR.format(e.end()),"calendar-card-time"), code=cardLabel(e.batch(),"calendar-card-code"), room=cardLabel("Room: "+e.lab(),"calendar-card-room");
    Label teacher=cardLabel(e.instructor(),"calendar-card-room");
    String caption=status(e.status());if(e.status().equals("SCHEDULED")){var now=java.time.LocalDateTime.now();if(!e.end().isAfter(now))caption="Pending completion";else if(!e.start().isAfter(now))caption="In progress";}
    Label state=legend(caption,e.status().toLowerCase(java.util.Locale.ROOT));state.setWrapText(true);state.setMinWidth(0);
    VBox detail=new VBox(5,time,code,teacher,room,state);detail.setFillWidth(true);detail.setMaxWidth(Double.MAX_VALUE);
    Button card=new Button();card.setGraphic(detail);card.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);card.setAlignment(Pos.CENTER_LEFT);card.setMinWidth(0);card.setMaxWidth(Double.MAX_VALUE);card.setAccessibleText(e.batch()+" "+time.getText()+" "+e.lab()+" "+state.getText());
    card.getStyleClass().addAll("calendar-event", "calendar-"+e.status().toLowerCase(java.util.Locale.ROOT));
    card.setTooltip(new Tooltip(e.batch()+" • "+e.instructor()+" • "+e.lab()));
    card.setOnAction(a->{if(onSelect!=null){onSelect.accept(e.id());return;}FxDialogs.info("Session #"+e.id()+"\nClass: "+e.batch()+"\nInstructor: "+e.instructor()+
      "\nLab: "+e.lab()+"\nStart: "+e.start().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))+
      "\nEnd: "+e.end().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))+"\nStatus: "+status(e.status()));});
    return card;
  }
  private static Label cardLabel(String value,String style){Label label=new Label(value);label.getStyleClass().add(style);label.setWrapText(true);label.setMinWidth(0);label.setMaxWidth(Double.MAX_VALUE);return label;}
  private static Label legend(String value,String state){Label label=new Label(value);label.getStyleClass().addAll("calendar-state-chip","calendar-chip-"+state);return label;}
  private static String status(String v){return switch(v){case "SCHEDULED"->"Scheduled";case "COMPLETED"->"Completed";case "CANCELLED"->"Cancelled";default->v;};}
}
