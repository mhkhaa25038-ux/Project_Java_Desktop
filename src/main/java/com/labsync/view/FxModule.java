package com.labsync.view;

import com.labsync.common.StatusPalette;

import com.labsync.dao.TableDao;
import com.labsync.report.ReportInsights;
import java.time.LocalDate;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.*;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.util.*;

/** Compact workflow: a short list, contextual actions, and full details in a popup. */
public final class FxModule extends BorderPane {
  @FunctionalInterface public interface Checked {void run() throws Exception;}
  private final FxWorkbench workbench;
  private final String sql;
  private final String sourceTitle;
  private final TableDao dao = new TableDao();
  private final TableView<Map<String,Object>> table = new TableView<>();
  private final ObservableList<Map<String,Object>> source = FXCollections.observableArrayList();
  private final FilteredList<Map<String,Object>> filtered = new FilteredList<>(source,p->true);
  private final FlowPane commandBar = new FlowPane(8,8);
  private final HBox utilityBar = new HBox(10);
  private final TextField search = new TextField();
  private final Label rowCount = new Label();
  private final Label selectedHint = new Label("Select a row · Double-click to view details.");
  private final Button details = new Button("Details");
  private final List<String> allColumns = new ArrayList<>();
  // Every user-facing action is a real button. No overflow/dropdown is ever created.
  private int actionCount = 0;
  private Button editAction;
  private final ContextMenu rowMenu = new ContextMenu();
  private boolean reportMode;
  private FxWeeklyCalendar sessionCalendar;
  private boolean calendarMode;
  private Button calendarToggle;
  private VBox sessionToolbar;
  private ComboBox<FilterChoice> reportStatus;
  private DatePicker dateFrom, dateTo;
  private Label reportValidation;
  private Button resetReportFilters, exportReport;
  private record FilterChoice(String code,String caption){
    @Override public String toString(){return caption;}
  }


  public FxModule(FxWorkbench owner,String title,String query){
    workbench=owner;sql=query;sourceTitle=title;
    Label heading=new Label(FxWorkbench.pageTitle(title));heading.getStyleClass().add("page-heading");
    Label note=new Label("Compact list for easier browsing. Select Details to view all information.");
    if(title.equals("Technologies")) note.setText("Technologies used by classes or instructor qualifications are locked for editing and deletion.");
    if(title.equals("Batches / OP2")) note.setText("Classes with related records are locked for editing and deletion. Use Change Status for permitted lifecycle transitions.");
    if(title.equals("Batch Weekly Shifts")) note.setText("Existing shifts with enrollment, assignment or practical session history are locked. New shifts cannot be added after practical sessions exist.");
    if(title.equals("Computers / OP7")) note.setText("Code: PM-NNN-NN. Linked equipment profiles cannot be edited or deleted. Use Computer Locations or Incidents for audited operations.");
    if(title.equals("Computer Placement / OP8")) note.setText("Assign / Move = new placement; Edit = move selected computer; Check = room readiness; Remove = return to unassigned. Live sessions and unresolved incidents lock placement.");
    if(title.equals("Incidents / OP9")) note.setText("Report → Accept → Start Repair → Resolve → Close. Only untouched technical tickets can be deleted; repair history is retained.");
    if(title.equals("Lab Allocations / OP5")) note.setText("Search sessions and compare room availability. Started, closed or attendance-linked reservations are locked; history is retained.");
    if(title.equals("Laboratories / OP6")) note.setText("Lab code: PM-001 to PM-999. Rooms with computer or reservation history cannot be edited or deleted.");
    if(title.equals("Enrollments / OP1")) note.setText("Enrollment adds a student to a class. Instructors record attendance separately during practical sessions.");
    if(title.equals("Instructors / OP3")) note.setText("Instructor profiles with qualifications or teaching history cannot be edited or deleted.");
    if(title.equals("Instructor Skills")) note.setText("Add multiple qualifications to an active instructor. Qualifications used for teaching cannot be changed or removed.");
    if(title.equals("Instructor Assignments")) note.setText("Assign qualified instructors before teaching starts. Replacement and ending are locked after the class starts or practical sessions exist.");
    if(title.equals("Practical Sessions / OP4")) note.setText("Create sessions from weekly shifts. Edit Permission shows why a session is locked. Sessions with room or attendance history cannot be rescheduled or cancelled.");
    if(title.equals("My Attendance")) note.setText("Select Take Attendance: choose your assigned session, mark each student, and save once. To correct saved attendance, enter a reason.");
    if(title.equals("User Accounts / OP10")) note.setText("If any user forgets their password, select their account and click Generate Recovery Code. LS-... codes expire after 30 minutes and can be used only once.");
    note.getStyleClass().add("subtitle");note.setWrapText(true);
    VBox headingBox=new VBox(5,heading,note);

    search.setPromptText("Search by code, name, status...");search.setPrefWidth(235);
    search.textProperty().addListener((obs,oldVal,newVal)->{applyFilter();if(sessionCalendar!=null)sessionCalendar.searchFor(newVal);});
    Button refresh=new Button("Refresh",FxIcon.of("refresh"));refresh.getStyleClass().add("refresh-action");refresh.setOnAction(e->refresh());
    details.setGraphic(FxIcon.of("eye"));details.getStyleClass().add("details-action");details.setOnAction(e->showDetails());
    details.disableProperty().bind(table.getSelectionModel().selectedItemProperty().isNull());
    // Two predictable rows: actions may wrap, while search/refresh retain their own
    // full-width row. Adding Delete never pushes the search field off the window.
    commandBar.setAlignment(Pos.CENTER_LEFT);
    commandBar.getStyleClass().add("command-bar");
    commandBar.setPrefWrapLength(620);
    utilityBar.setAlignment(Pos.CENTER_LEFT);
    // A search box should not span 2000px on a projector.
    search.setMaxWidth(620);
    search.setPrefWidth(320);
    HBox.setHgrow(search,Priority.ALWAYS);
    utilityBar.getChildren().addAll(search,refresh,details);

    rowCount.getStyleClass().add("data-count");
    selectedHint.getStyleClass().add("subtitle");selectedHint.setWrapText(true);
    HBox hints=new HBox(12,rowCount,selectedHint);hints.setAlignment(Pos.CENTER_LEFT);
    VBox top=new VBox(9,headingBox,commandBar,utilityBar,hints);
    top.widthProperty().addListener((o,oldWidth,newWidth)->
      commandBar.setPrefWrapLength(Math.max(280,newWidth.doubleValue()-40)));
    top.setPadding(new Insets(15,18,10,18));
    top.getStyleClass().add("data-toolbar");
    setTop(top);

    // A horizontally scrollable table preserves full names, class codes and date strings.
    // The previous constrained policy squeezed every column and replaced values with "...".
    table.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
    table.setItems(filtered);
    table.getSelectionModel().setSelectionMode(SelectionMode.SINGLE);
    table.setPlaceholder(new Label("No data. Select Add/Create or check your filters."));
    table.setRowFactory(tv->{
      TableRow<Map<String,Object>> row=new TableRow<>();
      row.setOnMouseClicked(e->{if(e.getClickCount()==2&&!row.isEmpty())showDetails();});
      row.setOnContextMenuRequested(event->{
        if(row.isEmpty())return;
        table.getSelectionModel().select(row.getItem());
        rowMenu.show(row,event.getScreenX(),event.getScreenY());
        event.consume();
      });
      return row;
    });
    table.getSelectionModel().selectedItemProperty().addListener((obs,oldVal,newVal)->{
      selectedHint.setText(newVal==null?"Select a row · Double-click to view details.":newVal.containsKey("edit_state")&&!"Editable".equals(String.valueOf(newVal.get("edit_state")))?String.valueOf(newVal.get("edit_state"))+" — view details for more information.":"Row selected · Double-click or right-click for actions.");
    });
    MenuItem viewItem=new MenuItem("View Details");viewItem.setOnAction(e->showDetails());
    rowMenu.getItems().add(viewItem);
    table.setOnKeyPressed(e->{
      if(e.getCode()==javafx.scene.input.KeyCode.ENTER && !table.getSelectionModel().isEmpty())showDetails();
    });
    search.setOnKeyPressed(e->{if(e.getCode()==javafx.scene.input.KeyCode.ESCAPE)search.clear();});
    selectedHint.setText("Select a row · Double-click to view details.");
    BorderPane.setMargin(table,new Insets(0,18,16,18));
    setCenter(table);
    if(sourceTitle.equals("Practical Sessions / OP4")){
      Button view=new Button("List View");calendarToggle=view;view.getStyleClass().add("secondary-action");
      sessionCalendar=new FxWeeklyCalendar(false,()->{});
      sessionCalendar.onSelect(this::selectSession);
      sessionToolbar=top;
      sessionToolbar.setMinWidth(0);
      // Let the search/action row wrap rather than force a desktop-width toolbar.
      utilityBar.getChildren().clear();
      search.setMinWidth(100);search.setPrefWidth(235);
      FlowPane sessionUtilities=new FlowPane(8,8,search,refresh,details,view);
      sessionUtilities.setAlignment(Pos.CENTER_LEFT);sessionUtilities.setMinWidth(0);
      top.getChildren().set(2,sessionUtilities);
      top.widthProperty().addListener((o,a,b)->sessionUtilities.setPrefWrapLength(Math.max(1,b.doubleValue()-36)));
      view.setOnAction(e->{setSessionCalendarMode(!calendarMode);if(calendarMode)sessionCalendar.refresh();});
      setSessionCalendarMode(true);
    }
  }
  public void selectSession(long id){refresh();search.clear();for(var row:source)if(String.valueOf(row.get("session_id")).equals(String.valueOf(id))){table.getSelectionModel().select(row);selectedHint.setText("Selected: "+row.get("batch_code")+" · "+row.get("completion_state"));showDetails();return;}FxDialogs.info("Session not found. Refresh the list.");}
  private void setSessionCalendarMode(boolean enabled){
    calendarMode=enabled;
    if(enabled){
      setTop(null); // detach the toolbar before giving it to the calendar VBox
      sessionCalendar.setEmbeddedToolbar(sessionToolbar);
      setCenter(sessionCalendar);
    }else{
      sessionCalendar.setEmbeddedToolbar(null);
      setTop(sessionToolbar);setCenter(table);
    }
    calendarToggle.setText(enabled?"List View":"Calendar View");
  }
  public void showSessionWeek(LocalDate date){if(sessionCalendar!=null){setSessionCalendarMode(true);sessionCalendar.focusDate(date);sessionCalendar.refresh();}}

  public String getSourceTitle(){return sourceTitle;}
  public void searchFor(String query){search.setText(query==null?"":query);applyFilter();search.requestFocus();}

  /** All authorized operations are visible as standalone buttons on every module page. */
  public FxModule action(String label,Checked job){
    if(label==null || label.isBlank())
      throw new IllegalArgumentException("Action name cannot be blank on page " + sourceTitle);
    String buttonText=shortAction(label);
    if(buttonText==null || buttonText.isBlank())
      throw new IllegalStateException("Missing action label: " + sourceTitle + " / " + label);
    boolean selected=requiresSelection(label);
    var selection=table.getSelectionModel().selectedItemProperty();
    // A selected record always has clickable actions. A business lock is reported
    // through the same Error dialog as service validation, before any form opens.
    Checked guardedJob=()->{
      if(selected)FxActionGuard.requireAllowed(sourceTitle,label,selection.get());
      job.run();
    };
    if(selected){
      // Retain the right-click shortcut, but never hide an operation in a menu.
      MenuItem contextual=new MenuItem(FxWorkbench.actionLabel(label));
      contextual.disableProperty().bind(selection.isNull());
      contextual.setOnAction(e->workbench.safe(guardedJob));
      rowMenu.getItems().add(contextual);
    }
    boolean destructive=isRemoveAction(label);
    Button button=new Button(buttonText, destructive?
      FxIcon.of(label.equals("Delete selected")||label.equals("Remove selected")||label.equals("Delete mistaken incident")?"trash":"x"):
      actionIcon(label));
    button.setTooltip(new Tooltip(FxWorkbench.actionLabel(label)));
    button.setContentDisplay(ContentDisplay.LEFT);
    button.setGraphicTextGap(7);
    button.setMinWidth(Region.USE_PREF_SIZE);
    button.getStyleClass().add("compact-action");
    if(destructive)button.getStyleClass().add(
      label.equals("Delete selected")||label.equals("Remove selected")||label.equals("Delete mistaken incident")?"delete-action":"cancel-action");
    else if(label.startsWith("Edit")||label.equals("Update selected")||label.equals("Toggle account active"))
      button.getStyleClass().add("edit-action");
    else if(actionCount==0)button.getStyleClass().add("primary-button");
    else button.getStyleClass().add("secondary-action");
    if(label.equals("Next state / repair")){
      java.util.function.Consumer<Map<String,Object>> update=r->button.setText(r==null?"Process Incident":switch(String.valueOf(r.get("status"))){case "OPEN"->"Accept Incident";case "ASSIGNED"->"Start Repair";case "IN_PROGRESS"->"Resolve / Test Repair";case "RESOLVED"->"Close Ticket";default->"Ticket Closed";});
      selection.addListener((o,a,b)->update.accept(b));update.accept(selection.get());
    }
    button.setOnAction(e->workbench.safe(guardedJob));
    if(selected)button.disableProperty().bind(selection.isNull());

    // Every operation appears here, including the fourth and later actions.
    // Destructive operations are placed last, and FlowPane wraps as needed.
    int insertion=commandBar.getChildren().size();
    if(!destructive){
      for(int i=0;i<commandBar.getChildren().size();i++){
        if(commandBar.getChildren().get(i).getStyleClass().contains("delete-action")
            ||commandBar.getChildren().get(i).getStyleClass().contains("cancel-action")){
          insertion=i;break;
        }
      }
    }
    commandBar.getChildren().add(insertion,button);
    actionCount++;
    if(label.equals("Edit selected")||label.equals("Update selected"))editAction=button;
    return this;
  }
  private static boolean isRemoveAction(String label){
    return Set.of("Delete selected","Remove selected","Cancel selected","Cancel session",
      "Release lab","End instructor assignment","Detach computer","Delete mistaken incident",
      "Unassign selected").contains(label);
  }
  private static javafx.scene.Node actionIcon(String action){
    if(action.equals("View incident image"))return FxIcon.of("eye");
    if(action.equals("Generate Recovery Code"))return FxIcon.of("shield");
    if(action.contains("Export"))return FxIcon.of("download");
    if(action.contains("Filter")||action.contains("Clear filter"))return FxIcon.of("filter");
    if(action.contains("Suggest")||action.contains("Find"))return FxIcon.of("search");
    if(action.contains("Assign")||action.contains("Allocate")||action.contains("Move"))return FxIcon.of("people");
    if(action.contains("Approve")||action.contains("Complete")||action.contains("Check readiness"))return FxIcon.of("check");
    if(action.equals("Change Class Status")||action.contains("Edit")||action.contains("Update")||action.contains("Reschedule")||action.contains("Toggle"))return FxIcon.of("edit");
    if(action.contains("Attendance")||action.contains("Attendance"))return FxIcon.of("check");
    if(action.contains("Find"))return FxIcon.of("search");
    if(action.contains("Next state")||action.contains("repair"))return FxIcon.of("wrench");
    return FxIcon.of("plus");
  }
  private boolean isDangerous(String label){
    return label.equals("Delete selected")||label.equals("Remove selected")||label.equals("Cancel selected")||label.equals("Cancel session")
      ||label.equals("Release lab")||label.equals("Reset selected password")||label.equals("Complete selected session")
      ||label.equals("End instructor assignment")||label.equals("Detach computer")
      ||label.equals("Delete mistaken incident")||label.equals("Unassign selected");
  }
  private String shortAction(String label){return switch(label){
    case "Add Student","Add instructor","Add technology","Add lab","Add computer","Create account"->"Add New";
    case "Create batch"->"Create Class";case "Create session"->"Create Session";
    case "Enroll student"->"Enroll Student";case "Edit selected","Update selected"->"Edit";
    case "Record / correct attendance","Take Class Attendance"->"Take Class Attendance";case "Add weekly shift"->"Add Weekly Shifts";
    case "Add qualification"->"Add Qualification";
    case "Reschedule"->"Reschedule Session";case "Allocate / change"->"Assign / Change Lab";
    case "Find available labs"->"Find Lab";case "Move / allocate"->"Assign / Move Computer";
    case "Report incident"->"Report Fault";case "Next state / repair"->"Process Incident";
    case "Edit qualification"->"Edit Qualification";
    case "Edit instructor assignment"->"Edit Assignment";
    case "Edit room allocation"->"Edit Room Assignment";
    case "Edit computer placement"->"Edit Computer Placement";
    case "Edit incident"->"Edit Ticket";
    case "View incident image"->"View Image";
    case "Edit enrollment"->"Edit / Transfer Enrollment";
    case "Edit own teaching incident"->"Edit Incident";
    case "End instructor assignment"->"End Assignment";
    case "Detach computer"->"Remove from Lab";
    case "Delete mistaken incident"->"Delete Incorrect Ticket";
    case "Toggle account active"->"Lock / Unlock Account";
    case "Delete selected","Remove selected"->"Delete";
    case "Cancel selected"->"Cancel Enrollment";
    case "Cancel session"->"Cancel Session";
    case "Release lab"->"Cancel Room Assignment";
    case "Assign / replace"->"Assign / Replace Instructor";
    case "Complete selected session"->"Complete Session";
    case "Check readiness"->"Check Computer";
    case "Filter / dates"->"Filter Data";
    case "Clear filter"->"Clear Filter";
    case "Reset selected password"->"Reset Password";
    case "Generate Recovery Code"->"Generate Recovery Code";
    case "Export Excel"->"Export Excel";default->FxWorkbench.actionLabel(label);
  };}
  private boolean requiresSelection(String label){return label.equals("View incident image")||label.equals("End instructor assignment")
      ||label.equals("Detach computer")||label.equals("Delete mistaken incident")
      ||label.equals("Edit incident")||label.equals("Edit enrollment")
      ||label.equals("Edit own teaching incident")||label.equals("Toggle account active")
      ||label.equals("Release lab")||label.equals("Generate Recovery Code")
      ||label.equals("Delete selected")||label.equals("Edit selected")||label.equals("Edit qualification")||
      label.equals("Edit instructor assignment")||label.equals("Edit room allocation")||
      label.equals("Edit computer placement")||label.equals("Cancel selected")
      ||label.equals("Remove selected")||label.equals("Reschedule")||label.equals("Cancel session")
      ||label.equals("Uninstall selected")||label.equals("Update selected")
      ||label.equals("Reset selected password")||label.equals("Next state / repair")
      ||label.equals("Complete selected session")||label.equals("Change Class Status");}

  public Map<String,Object> selectedRow(){Map<String,Object> row=table.getSelectionModel().getSelectedItem();
    if(row==null)throw new IllegalArgumentException("Select a row in the table first.");return row;}
  public String get(String column){Object o=null;for(Map.Entry<String,Object> entry:selectedRow().entrySet())
    if(entry.getKey().equalsIgnoreCase(column)){o=entry.getValue();break;}return o==null?"":o.toString();}
  public long selected(){Object first=selectedRow().values().iterator().next();return Long.parseLong(String.valueOf(first));}
  /** One coherent toolbar for all administrator reports: search + status + optional calendar range. */
  public void configureReport(Checked export){
    if(!sourceTitle.startsWith("Report: "))
      throw new IllegalStateException("Report filters may only be configured on report pages.");
    reportMode=true;
    // These controls were initially assembled by the generic module constructor.
    // Detach before placing them into the report-specific toolbar (one JavaFX parent per Node).
    utilityBar.getChildren().removeAll(search,details);
    Label heading=new Label(FxWorkbench.pageTitle(sourceTitle));
    heading.getStyleClass().add("page-heading");
    Label intro=new Label(ReportInsights.description(sourceTitle));
    intro.setWrapText(true);intro.getStyleClass().add("report-description");
    VBox header=new VBox(5,heading,intro);

    search.setPromptText(ReportInsights.searchHint(sourceTitle));
    search.setPrefWidth(295);search.setMaxWidth(390);
    VBox keyword=filterField("Search Report",search);

    reportStatus=new ComboBox<>();
    reportStatus.setPrefWidth(198);reportStatus.setMinWidth(170);
    reportStatus.getItems().setAll(new FilterChoice("","All Statuses"));
    reportStatus.getSelectionModel().selectFirst();
    reportStatus.valueProperty().addListener((o,oldChoice,newChoice)->applyFilter());
    VBox status=filterField("Status",reportStatus);
    FlowPane fields=new FlowPane(12,9,keyword,status);
    fields.getStyleClass().add("report-filter-fields");

    String dateField=ReportInsights.dateField(sourceTitle);
    if(ReportInsights.showDateControls(sourceTitle)){
      dateFrom=new DatePicker();dateTo=new DatePicker();
      dateFrom.setEditable(false);dateTo.setEditable(false);
      dateFrom.setPromptText(dateField.isBlank()?"Not Applicable":"Select Start Date");
      dateTo.setPromptText(dateField.isBlank()?"Not Applicable":"Select End Date");
      dateFrom.setPrefWidth(160);dateTo.setPrefWidth(160);
      if(dateField.isBlank()){
        dateFrom.setDisable(true);dateTo.setDisable(true);
      }else{
        dateFrom.valueProperty().addListener((o,a,b)->applyFilter());
        dateTo.valueProperty().addListener((o,a,b)->applyFilter());
      }
      fields.getChildren().addAll(filterField("From Date",dateFrom),filterField("To Date",dateTo));
      String dateHint=dateField.isBlank()
          ?"This report shows current status and cannot be filtered by date."
          :"Filter by " + ReportInsights.dateMeaning(sourceTitle) + ".";
      dateFrom.setTooltip(new Tooltip(dateHint));
      dateTo.setTooltip(new Tooltip(dateHint));
    }

    resetReportFilters=new Button("Clear Filters",FxIcon.of("x"));
    resetReportFilters.getStyleClass().add("report-reset-button");
    resetReportFilters.setOnAction(e->clearFilters());
    Button reload=new Button("Refresh",FxIcon.of("refresh"));
    reload.getStyleClass().add("secondary-action");reload.setOnAction(e->refresh());
    exportReport=new Button("Export Excel",FxIcon.of("download"));
    exportReport.getStyleClass().addAll("compact-action","primary-button","report-export-button");
    exportReport.setTooltip(new Tooltip("Export the filtered records; summary statistics are still included in the Excel file."));
    exportReport.setOnAction(e->workbench.safe(export));
    details.setText("Details");
    FlowPane commands=new FlowPane(10,9,resetReportFilters,reload,details,exportReport);
    commands.getStyleClass().add("report-actions");
    reportValidation=new Label();reportValidation.getStyleClass().add("report-validation");
    reportValidation.setWrapText(true);
    // Invalid date warning occupies space only while it contains a message.
    reportValidation.visibleProperty().bind(reportValidation.textProperty().isNotEmpty());
    reportValidation.managedProperty().bind(reportValidation.visibleProperty());
    Label reportCount=new Label();
    reportCount.textProperty().bind(rowCount.textProperty());
    reportCount.getStyleClass().add("data-count");
    // Shared compact report header: filters, actions, then the data table.
    // No KPI cards or decorative section headings on any of the six report tabs.
    VBox top=new VBox(9,header,fields,reportValidation,commands,reportCount);
    top.setPadding(new Insets(12,18,9,18));
    top.getStyleClass().addAll("data-toolbar","report-toolbar");
    top.widthProperty().addListener((o,a,b)->{
      double wrap=Math.max(270,b.doubleValue()-42);
      fields.setPrefWrapLength(wrap);commands.setPrefWrapLength(wrap);
    });
    // Keep the data grid usable on smaller Windows laptop resolutions.
    ScrollPane reportHeaderScroll=new ScrollPane(top);
    reportHeaderScroll.setFitToWidth(true);
    reportHeaderScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
    reportHeaderScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
    reportHeaderScroll.setMaxHeight(385);
    reportHeaderScroll.getStyleClass().add("report-header-scroll");
    setTop(reportHeaderScroll);
    table.setPlaceholder(new Label("No records found. Check the source data or change the filters."));
  }
  private static VBox filterField(String label,javafx.scene.Node control){
    Label caption=new Label(label);caption.getStyleClass().add("report-field-label");
    VBox box=new VBox(5,caption,control);
    box.getStyleClass().add("report-filter-field");return box;
  }
  private void updateStatusChoices(){
    if(!reportMode || reportStatus==null)return;
    String field=ReportInsights.statusField(sourceTitle);
    String old=reportStatus.getValue()==null?"":reportStatus.getValue().code();
    TreeSet<String> values=new TreeSet<>();
    for(Map<String,Object> row:source){
      Object raw=row.get(field);
      if(raw!=null&&!raw.toString().isBlank())values.add(raw.toString());
    }
    ArrayList<FilterChoice> choices=new ArrayList<>();
    choices.add(new FilterChoice("","All Statuses"));
    for(String raw:values)choices.add(new FilterChoice(raw,FxTablePresentation.displayForScreen(sourceTitle,field,raw)));
    reportStatus.getItems().setAll(choices);
    reportStatus.getSelectionModel().select(choices.stream()
      .filter(c->c.code().equals(old)).findFirst().orElse(choices.get(0)));
  }
  public void clearFilters(){
    search.clear();
    if(reportStatus!=null)reportStatus.getSelectionModel().selectFirst();
    if(dateFrom!=null)dateFrom.setValue(null);
    if(dateTo!=null)dateTo.setValue(null);
    applyFilter();
  }
  private void applyFilter(){
    String needle=search.getText().trim().toLowerCase(Locale.ROOT);
    String status=(reportMode && reportStatus!=null && reportStatus.getValue()!=null)
        ?reportStatus.getValue().code():"";
    LocalDate from=dateFrom==null?null:dateFrom.getValue();
    LocalDate to=dateTo==null?null:dateTo.getValue();
    boolean invalid=reportMode && from!=null && to!=null && from.isAfter(to);
    if(reportValidation!=null)reportValidation.setText(invalid
        ?"Start date cannot be later than end date. Select another date range.":"");
    String statusField=reportMode?ReportInsights.statusField(sourceTitle):"";
    String dateField=reportMode?ReportInsights.dateField(sourceTitle):"";
    filtered.setPredicate(row->{
      if(invalid || !contains(row,needle))return false;
      if(!status.isBlank()&&!status.equalsIgnoreCase(String.valueOf(row.get(statusField))))return false;
      if(from==null && to==null)return true;
      Object value=row.get(dateField);
      if(value==null)return false;
      String text=value.toString();
      if(text.length()<10)return false;
      try {
        LocalDate day=LocalDate.parse(text.substring(0,10));
        return (from==null||!day.isBefore(from))&&(to==null||!day.isAfter(to));
      } catch(java.time.format.DateTimeParseException ignored){return false;}
    });
    rowCount.setText("Showing " + filtered.size() + " / " + source.size() + " records");
    if(resetReportFilters!=null)resetReportFilters.setDisable(needle.isBlank()&&status.isBlank()&&from==null&&to==null);
    if(exportReport!=null)exportReport.setDisable(invalid || filtered.isEmpty() || allColumns.isEmpty());
  }
  private boolean contains(Map<String,Object> row,String term){if(term.isEmpty())return true;
    for(Object val:row.values())if(val!=null&&val.toString().toLowerCase(Locale.ROOT).contains(term))return true;return false;}
  public String filterSummary(){List<String> parts=new ArrayList<>();
    if(!search.getText().isBlank())parts.add("Keyword: "+search.getText().trim());
    if(reportStatus!=null&&reportStatus.getValue()!=null&&!reportStatus.getValue().code().isBlank())
      parts.add("Status: "+reportStatus.getValue().caption());
    if(dateFrom!=null&&dateFrom.getValue()!=null)parts.add("From Date ("+ReportInsights.dateMeaning(sourceTitle)+"): "+dateFrom.getValue());
    if(dateTo!=null&&dateTo.getValue()!=null)parts.add("To Date ("+ReportInsights.dateMeaning(sourceTitle)+"): "+dateTo.getValue());
    return parts.isEmpty()?"No restrictions – all available records":String.join("  |  ",parts);}
  public List<ReportInsights.Metric> reportMetrics(){return ReportInsights.metrics(sourceTitle,List.copyOf(filtered));}
  public String reportDescription(){return ReportInsights.description(sourceTitle);}
  public List<Map<String,Object>> visibleRows(){return List.copyOf(filtered);}
  /** Export all SQL columns, even those hidden in the concise table. */
  public List<String> columns(){return List.copyOf(allColumns);}

  private void showDetails(){
    Map<String,Object> row=table.getSelectionModel().getSelectedItem();if(row==null)return;
    Dialog<Void> dialog=new Dialog<>();FxDialogs.style(dialog);dialog.setTitle("Details · " + FxWorkbench.pageTitle(sourceTitle));
    dialog.setHeaderText("Full details of the selected record");
    dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
    GridPane fields=new GridPane();fields.setPadding(new Insets(14));fields.setHgap(20);fields.setVgap(12);
    ColumnConstraints a=new ColumnConstraints(170);ColumnConstraints b=new ColumnConstraints(340);b.setHgrow(Priority.ALWAYS);
    fields.getColumnConstraints().addAll(a,b);
    int i=0;
    for(String col:allColumns){
      Label key=new Label(FxTablePresentation.title(col));key.getStyleClass().add("detail-key");
      Label val=new Label(FxTablePresentation.displayForScreen(sourceTitle,col,row.get(col)));val.setWrapText(true);
      val.setMaxWidth(Double.MAX_VALUE);
      fields.add(key,0,i);fields.add(val,1,i);i++;
    }
    ScrollPane scroll=new ScrollPane(fields);scroll.setFitToWidth(true);scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
    scroll.setPrefViewportHeight(Math.min(500,Math.max(170,50+i*34)));
    dialog.getDialogPane().setContent(scroll);dialog.getDialogPane().setPrefWidth(590);
    if(sourceTitle.equals("Practical Sessions / OP4")){
      ButtonType complete=new ButtonType("Complete Session",ButtonBar.ButtonData.OK_DONE);
      dialog.getDialogPane().getButtonTypes().add(complete);
      var button=dialog.getDialogPane().lookupButton(complete);
      String reason=String.valueOf(row.get("completion_state"));
      dialog.setHeaderText("Attendance: "+row.get("attendance_recorded")+" / "+row.get("active_students")+" • "+reason);
      button.addEventFilter(javafx.event.ActionEvent.ACTION,e->{try{FxActionGuard.requireAllowed(sourceTitle,"Complete selected session",row);if(!FxDialogs.confirm("Confirm this session is finished and attendance is complete?")){e.consume();return;}com.labsync.service.SchedulingService.completeSession(Long.parseLong(String.valueOf(row.get("session_id"))));}catch(Exception ex){FxDialogs.error("Cannot complete session",ex);e.consume();}});
      dialog.showAndWait();refresh();return;
    }
    dialog.showAndWait();
  }
  private static boolean isStatusColumn(String name){
    return name.equals("status")||name.equals("attendance_status")||name.equals("allocation_status")
      ||name.equals("session_status")||name.equals("computer_status")||name.equals("severity")
      ||name.equals("is_active")||name.equals("assignment_state");
  }
  private static double minimumWidth(String name){
    if(name.equals("full_name")||name.equals("technology_name")||name.equals("title"))return 188;
    if(name.equals("batch_code")||name.equals("cpu_model")||name.equals("email"))return 185;
    if(name.contains("_at")||name.contains("date"))return 155;
    if(name.equals("status")||name.equals("allocation_status")||name.equals("attendance_status"))return 140;
    return 115;
  }
  public void refresh(){
    try {
      var rows=dao.findAll(sourceTitle,sql);
      var columns=rows.isEmpty()?dao.columns(sourceTitle,sql):new ArrayList<>(rows.get(0).keySet());
      allColumns.clear();allColumns.addAll(columns);
      table.getColumns().clear();
      for(String name:FxTablePresentation.visibleColumns(sourceTitle,columns)){
        TableColumn<Map<String,Object>,String> col=new TableColumn<>(FxTablePresentation.title(name));
        col.setCellValueFactory(c->new ReadOnlyStringWrapper(FxTablePresentation.displayForScreen(sourceTitle,name,c.getValue().get(name))));
        col.setCellFactory(c->new TableCell<>(){
          private final Label badge=new Label();
          @Override protected void updateItem(String value,boolean empty){
            super.updateItem(value,empty);
            setText(null);setGraphic(null);setTooltip(null);
            if(empty||value==null)return;
            setTooltip(new Tooltip(value));
            if(isStatusColumn(name)){
              badge.setText(value);
              badge.getStyleClass().setAll("status-chip",StatusPalette.cssClass(sourceTitle,name,value));
              setGraphic(badge);
            }else setText(value);
          }
        });
        // Preferred widths are based on actual displayed values and can be resized manually.
        // Do not truncate identifiers and dates merely to fit the remaining viewport width.
        int longest=FxTablePresentation.title(name).length();
        for(Map<String,Object> row:rows){
          String shown=FxTablePresentation.displayForScreen(sourceTitle,name,row.get(name));
          longest=Math.max(longest,Math.min(44,shown.length()));
        }
        double width=Math.min(350,Math.max(minimumWidth(name),longest*7.4+32));
        col.setMinWidth(minimumWidth(name));col.setPrefWidth(width);
        table.getColumns().add(col);
      }
      source.setAll(rows);
      if(reportMode)updateStatusChoices();
      applyFilter();
      if(sessionCalendar!=null&&calendarMode)sessionCalendar.refresh();
    }catch(Exception e){table.getColumns().clear();allColumns.clear();source.clear();applyFilter();
      table.setPlaceholder(new Label("Failed to load data: "+FxDialogs.message(e)));}
  }
}
