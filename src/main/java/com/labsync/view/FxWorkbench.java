package com.labsync.view;

import com.labsync.controller.AuthController;
import com.labsync.service.AuthService;
import com.labsync.dao.TableQueries;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.shape.SVGPath;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import javafx.fxml.FXMLLoader;
import java.util.*;
import java.text.Normalizer;

/** Responsive JavaFX workspace. Access is enforced in services; navigation follows the signed-in role. */
public final class FxWorkbench extends BorderPane {
  private final AuthController auth = new AuthController();
  private final Runnable onLogout;
  private final Stage stage;
  private final VBox navigation = new VBox(5);
  private final ScrollPane navigationScroll = new ScrollPane(navigation);
  private final VBox sidebar = new VBox(8);
  // A centered, bounded workspace keeps data tables readable on wide projectors
  // without shrinking or cropping pages on ordinary laptop displays.
  private final StackPane workspaceViewport = new StackPane();
  private final List<FxModule> pages = new ArrayList<>();
  // Sidebar navigation is organized by work area, not by SQL tables or author names.
  private TextField menuSearch;
  private final Map<FxModule, Button> pageButtons = new IdentityHashMap<>();
  private final Map<String, TabPane> moduleTabs = new LinkedHashMap<>();
  private final Map<String, Button> moduleButtons = new LinkedHashMap<>();
  private final Map<FxModule, Tab> tabsByPage = new IdentityHashMap<>();
  private final Map<FxModule, String> moduleByPage = new IdentityHashMap<>();
  private final Label status = new Label("Ready. Select a workspace from the left menu.");
  private Label locationLabel;
  private final String role;
  private final String userName;
  private FxModule firstPage;
  private FxDashboard dashboard;
  private FxWeeklyCalendar calendar;
  private FxAttendanceReview attendanceReview;
  private Button dashboardNav;
  private Button calendarNav;
  private Button activeButton;
  private FxIncidentNotificationCenter incidentNotifications;
  private FxTopbarController notificationHeader;

  public FxWorkbench(Stage stage, Runnable logout) {
    this.stage = stage;
    this.onLogout = logout;
    this.role = auth.role();
    this.userName = auth.currentUser().name();
    getStyleClass().add("workbench");


    // The reference layout uses a simple, permanently visible sidebar, not accordion cards.
    Label brandName=new Label("LabSync");brandName.getStyleClass().add("sidebar-brand");
    Label brandCaption=new Label("Computer Lab Management");brandCaption.getStyleClass().add("sidebar-description");
    VBox brandText=new VBox(3,brandName,brandCaption);
    brandText.setAlignment(Pos.CENTER_LEFT);
    StackPane brandIcon=new StackPane(FxIcon.of("cube"));brandIcon.getStyleClass().add("sidebar-logo");
    brandIcon.setMinSize(46,46);brandIcon.setPrefSize(46,46);brandIcon.setMaxSize(46,46);
    HBox brand=new HBox(12,brandIcon,brandText);
    brand.setAlignment(Pos.CENTER_LEFT);
    brand.setMinHeight(70);brand.setPrefHeight(70);brand.setMaxHeight(70);
    brand.getStyleClass().add("sidebar-brand-row");
    Label homeHeading=new Label("OVERVIEW");homeHeading.getStyleClass().add("nav-heading");
    Button home=navButton("Overview","home");dashboardNav=home;
    home.setOnAction(e->showHome());
    Button calendarLink=navButton("Weekly Calendar","calendar");calendarNav=calendarLink;
    calendarLink.setOnAction(e->showCalendar());
    VBox sidebarHead=new VBox(9,homeHeading,home,calendarLink);
    sidebarHead.getStyleClass().add("sidebar-header");
    navigation.getStyleClass().add("navigation");
    navigation.setPadding(new Insets(9,12,12,12));
    navigationScroll.setFitToWidth(true);
    navigationScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
    navigationScroll.getStyleClass().add("nav-scroll");
    VBox.setVgrow(navigationScroll, Priority.ALWAYS);
    Label sidebarHint = new Label("LabSync  ·  Role-based access\nCtrl + K: Search  ·  F11: Full screen");
    sidebarHint.setWrapText(true); sidebarHint.getStyleClass().add("sidebar-hint");
    VBox footer=new VBox(sidebarHint);footer.getStyleClass().add("sidebar-footer");
    sidebar.getChildren().addAll(sidebarHead,navigationScroll,footer);
    sidebar.getStyleClass().add("sidebar");
    sidebar.setPrefWidth(254);sidebar.setMinWidth(254);sidebar.setMaxWidth(254);
    setLeft(sidebar);

    // FXML controls the header layout; this class only supplies app-level actions.
    try {
      FXMLLoader loader=new FXMLLoader(getClass().getResource("/com/labsync/TopBar.fxml"));
      HBox topRow=loader.load();
      FxTopbarController header=loader.getController();
      notificationHeader=header;
      locationLabel=header.locationLabel();
      menuSearch=header.searchField();
      header.setAccount(roleName(role));
      header.bind(()->{
        FxProfilePage profilePage=new FxProfilePage(stage,()->{
          header.setAccount(roleName(role));
          header.refreshProfile();
        });
        setActive(null);showContent(profilePage);
        locationLabel.setText("My Profile");
        status.setText("Edit your profile, photo, and password.");
      },this::logout,this::globalSearch);
      // Reference layout: brand occupies the TOP-LEFT cell, next to (not under) the topbar.
      // Keeping the 254px dimensions aligned prevents the header/sidebar offset seen in v18.
      StackPane brandSlot=new StackPane(brand);
      brandSlot.getStyleClass().add("sidebar-top-brand");
      brandSlot.setMinWidth(254);brandSlot.setPrefWidth(254);brandSlot.setMaxWidth(254);
      brand.setMaxWidth(Double.MAX_VALUE);
      StackPane.setAlignment(brand,Pos.CENTER);
      HBox headerRow=new HBox(brandSlot,topRow);
      headerRow.getStyleClass().add("shell-header-row");
      HBox.setHgrow(topRow,Priority.ALWAYS);
      topRow.setMaxWidth(Double.MAX_VALUE);
      setTop(headerRow);
      // Keep the header brand and the navigation the same width at every resolution.
      widthProperty().addListener((obs,oldWidth,newWidth)->{
      double navWidth=newWidth.doubleValue()>=1800?280:254;
      sidebar.setMinWidth(navWidth);sidebar.setPrefWidth(navWidth);sidebar.setMaxWidth(navWidth);
      brandSlot.setMinWidth(navWidth);brandSlot.setPrefWidth(navWidth);brandSlot.setMaxWidth(navWidth);
      boolean wide=newWidth.doubleValue()>=1800;
      if(wide&&!getStyleClass().contains("display-wide"))getStyleClass().add("display-wide");
      if(!wide)getStyleClass().remove("display-wide");
    });
    } catch(Exception e){
      throw new IllegalStateException("Could not load TopBar.fxml",e);
    }
    status.setMaxWidth(Double.MAX_VALUE);status.setPadding(new Insets(9,15,9,15));status.getStyleClass().add("status-bar");setBottom(status);
    workspaceViewport.getStyleClass().add("workspace-viewport");
    workspaceViewport.setAlignment(Pos.TOP_CENTER);
    workspaceViewport.setMinSize(0,0);
    workspaceViewport.widthProperty().addListener((obs,oldWidth,newWidth)->fitWorkspacePage());
    setCenter(workspaceViewport);


    switch(role){
      case "TRAINING_STAFF" -> {FxScreens.training(this);registerAttendanceReview();FxScreens.scheduling(this);}
      case "INSTRUCTOR" -> {registerAttendanceReview();FxScreens.instructor(this);}
      case "TECHNICAL_STAFF" -> {FxScreens.equipment(this);FxScreens.incidents(this);FxScreens.technicalReferences(this);}
      case "ADMINISTRATOR" -> {FxScreens.accounts(this);FxScreens.reports(this);}
      default -> status.setText("Unauthorized role: "+role);
    }
    setOnKeyPressed(e->{
      if(e.isControlDown() && (e.getCode()==javafx.scene.input.KeyCode.K || e.getCode()==javafx.scene.input.KeyCode.F)){menuSearch.requestFocus();e.consume();}
    });
    buildNavigation();
    dashboard=new FxDashboard(role,userName,this::showCalendar,this::showGuide,()->{
      if("TECHNICAL_STAFF".equals(role))openPage("Computers / OP7");
      else if("ADMINISTRATOR".equals(role))openPage("Report: Lab Equipment");
      else showCalendar();
    });
    // Bell is backed by the persisted incident tickets; only teacher/technician can see it.
    // Construct after the authorized workflow pages have been registered.
    incidentNotifications=new FxIncidentNotificationCenter(notificationHeader,role,()->{
      if("TECHNICAL_STAFF".equals(role))openPage("Incidents / OP9");
      else if("INSTRUCTOR".equals(role))openPage("Report Equipment Incident");
    });
    calendar=new FxWeeklyCalendar("TRAINING_STAFF".equals(role),
      ()->openPage("Practical Sessions / OP4"));
    if("TRAINING_STAFF".equals(role))calendar.onSelect(id->{for(FxModule page:pages)if(page.getSourceTitle().equals("Practical Sessions / OP4")){page.selectSession(id);calendar.refresh();return;}});
    showHome();
  }
  /** Replace only the center view, preserving the existing navigation and tab state. */
  private void showContent(Node page){
    if(page==null)return;
    if(workspaceViewport.getChildren().size()!=1 || workspaceViewport.getChildren().get(0)!=page)
      workspaceViewport.getChildren().setAll(page);
    if(page instanceof Region region){
      region.setMinWidth(0);
      region.setMaxHeight(Double.MAX_VALUE);
    }
    fitWorkspacePage();
  }
  private Node currentContent(){
    return workspaceViewport.getChildren().isEmpty()?null:workspaceViewport.getChildren().get(0);
  }
  private void fitWorkspacePage(){
    Node page=currentContent();
    if(!(page instanceof Region region))return;
    double width=workspaceViewport.getWidth();
    if(width<=0)return;
    // The central workspace should fill the available desktop width.
    region.setMaxWidth(Double.MAX_VALUE);
  }
  public void logout(){if(incidentNotifications!=null)incidentNotifications.close();onLogout.run();}
  private static Button navButton(String text,String iconName){
    Button button=new Button(text,FxIcon.of(iconName));
    button.getStyleClass().add("nav-button");
    button.setContentDisplay(ContentDisplay.LEFT);
    button.setGraphicTextGap(12);
    button.setAlignment(Pos.CENTER_LEFT);
    button.setMaxWidth(Double.MAX_VALUE);
    button.setMinWidth(0);
    button.setTooltip(new Tooltip(text));
    return button;
  }
  private static String categoryHeading(String category){
    return switch(category){
      case "Training" -> "TRAINING";
      case "Labs & Schedules" -> "LABS";
      case "Teaching" -> "TEACHING";
      case "Computers", "Incidents & Maintenance" -> "EQUIPMENT";
      case "System" -> "SYSTEM";
      case "Account Administration" -> "ACCESS MANAGEMENT";
      case "Reports" -> "ANALYTICS & REPORTS";
      default -> "FUNCTIONS";
    };
  }
  private static String moduleIcon(String name){
    if(name.contains("Attendance") || name.contains("attendance"))return "people";
    if(name.startsWith("01 ")) return "people";
    if(name.startsWith("02 ")) return "book";
    if(name.startsWith("03 ")) return "user";
    if(name.startsWith("04 ")) return "monitor";
    if(name.startsWith("05 ")) return "calendar";
    if(name.startsWith("06 ")) return "calendar";
    if(name.startsWith("07 ")) return "monitor";
    if(name.startsWith("08 ")) return "warning";
    if(name.startsWith("10 ")) return "chart";
    return "shield";
  }
  /** A flat grouped navigation inspired by the user's dashboard reference: no truncating accordion. */
  private void buildNavigation(){
    navigation.getChildren().clear();
    String previous="";
    for(Map.Entry<String,Button> entry:moduleButtons.entrySet()){
      String module=entry.getKey(),category=categoryHeading(menuCategory(module));
      if(!previous.equals(category)){
        Label heading=new Label(category);heading.getStyleClass().add("nav-heading");
        navigation.getChildren().add(heading);previous=category;
      }
      Button button=entry.getValue();
      button.setText(menuLabel(module));
      button.setGraphic(FxIcon.of(moduleIcon(module)));
      button.setGraphicTextGap(12);
      button.setContentDisplay(ContentDisplay.LEFT);
      button.setWrapText(false);
      button.getStyleClass().add("nav-child-button");
      button.setTooltip(new Tooltip(menuLabel(module)));
      navigation.getChildren().add(button);
    }
  }

  private String menuCategory(String module){
    if(module.contains("Attendance Review"))return "TRAINING_STAFF".equals(role)?"Training":"System";
    if(module.startsWith("01 ") || module.startsWith("02 ") ||
       (module.startsWith("03 ") && "TRAINING_STAFF".equals(role)))return "Training";
    if(module.startsWith("04 ") || module.startsWith("05 ") || module.startsWith("06 "))return "Labs & Schedules";
    if(module.startsWith("03 "))return "Teaching";
    if(module.startsWith("07 "))return "Computers";
    if(module.startsWith("08 "))return "Incidents & Maintenance";
    if(module.startsWith("09 "))return "Account Administration";
    if(module.startsWith("10 "))return "Reports";
    return "Other Tasks";
  }
  private static String menuLabel(String module){
    if(module.contains("Attendance Review"))return "Attendance Review";
    if(module.startsWith("01 "))return "Students";
    if(module.startsWith("02 "))return "Classes";
    if(module.startsWith("03 "))return module.contains("Attendance") ? "Attendance" : "Instructors";
    if(module.startsWith("04 "))return "Labs";
    if(module.startsWith("05 "))return "Timetable";
    if(module.startsWith("06 "))return "Room Assignments";
    if(module.startsWith("07 "))return "Computers";
    if(module.startsWith("08 "))return "Incidents & Maintenance";
    if(module.startsWith("09 "))return "Accounts & Permissions";
    if(module.startsWith("10 "))return "Management Reports";
    return module;
  }
  private static String normalized(String text){
    return Normalizer.normalize(text.toLowerCase(Locale.ROOT),Normalizer.Form.NFD)
      .replaceAll("\\p{M}+", "").replace('\u0111','d');
  }
  /** Nine grouped workflows: keep sub-actions as tabs, not dozens of sidebar entries. */
  private static String workflow(String title){return switch(title){
    case "Students / OP1","Enrollments / OP1" -> "01 · Students & Enrollment";
    case "Technologies","Batches / OP2","Batch Weekly Shifts" -> "02 · Classes & Technologies";
    case "Instructors / OP3","Instructor Skills","Instructor Assignments" -> "03 · Instructors & Assignments";
    case "My Practical Sessions","My Attendance","My Class Roster","Attendance Audit" -> "03 · Attendance";
    case "Laboratories / OP6" -> "04 · Computer Labs";
    case "Practical Sessions / OP4","Schedule Change History" -> "05 · Timetable";
    case "Lab Allocations / OP5" -> "06 · Room Assignments";
    case "Computers / OP7","Computer Placement / OP8","Configuration History","Computer Movement History" -> "07 · Computers & Placement";
    case "Incidents / OP9","Incident Status History","Maintenance Records","Report Equipment Incident","Reference: Computer IDs" -> "08 · Incidents & Maintenance";
    case "User Accounts / OP10" -> "09 · Accounts & Permissions";
    case "Report: Enrollment","Report: Lab Equipment","Report: Room Usage History",
      "Report: Session Usage","Report: Incidents","Report: Attendance" -> "10 · Management Reports";
    default -> title;
    };}
  public FxModule mod(String group,String title){return mod(group,title,TableQueries.get(title));}
  public FxModule mod(String group,String title,String sql){FxModule page=new FxModule(this,title,sql);add(group,title,page);return page;}
  private void add(String group,String title,FxModule page){
    pages.add(page);if(firstPage==null)firstPage=page;
    String module=workflow(title);
    TabPane pane=moduleTabs.get(module);
    if(pane==null){
      pane=new TabPane();pane.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
      // Load each tab when the user actually opens it; tabs are otherwise initially empty.
      pane.getSelectionModel().selectedItemProperty().addListener((obs,previous,current)->{
        if(current!=null && current.getContent() instanceof FxModule selectedPage) selectedPage.refresh();
        if(current!=null && current.getContent() instanceof FxAttendanceReview review) review.refresh();
      });
      moduleTabs.put(module,pane);
      Button button=navButton(menuLabel(module),moduleIcon(module));
      button.setUserData(module);
      final TabPane destination=pane;
      button.setOnAction(e->showWorkflow(module,destination));
      moduleButtons.put(module,button);
    }
    Tab tab=new Tab(shortTab(title),page);tab.setClosable(false);tab.setTooltip(new Tooltip(pageTitle(title)));
    pane.getTabs().add(tab);tabsByPage.put(page,tab);moduleByPage.put(page,module);
    pageButtons.put(page,moduleButtons.get(module));
  }
  /** Role-based attendance navigation; all reads are also authorized inside AttendanceReviewService. */
  private void registerAttendanceReview(){
    // Operational attendance review remains available only to training staff and instructors.
    String module = "TRAINING_STAFF".equals(role)?"03 · Attendance Review":"03 · Attendance";
    TabPane pane=moduleTabs.get(module);
    if(pane==null){
      pane=new TabPane();pane.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
      pane.getSelectionModel().selectedItemProperty().addListener((obs,oldTab,newTab)->{
        if(newTab!=null && newTab.getContent() instanceof FxAttendanceReview review)review.refresh();
      });
      moduleTabs.put(module,pane);
      final TabPane target=pane;
      Button nav=navButton(menuLabel(module),"people");
      nav.setOnAction(e->showWorkflow(module,target));
      moduleButtons.put(module,nav);
    }
    attendanceReview=new FxAttendanceReview(()->{if(incidentNotifications!=null)incidentNotifications.refreshNow();});
    Tab tab=new Tab("INSTRUCTOR".equals(role)?"Class Roster & Attendance":"View Results · Read Only",attendanceReview);
    tab.setClosable(false);
    pane.getTabs().add(0,tab);
    if(!"INSTRUCTOR".equals(role))pane.getSelectionModel().select(tab);
  }
  private void showWorkflow(String module,TabPane pane){
    showContent(pane);setActive(moduleButtons.get(module));
    locationLabel.setText(menuCategory(module) + " / " + menuLabel(module));
    Tab active=pane.getSelectionModel().getSelectedItem();
    if(active!=null && active.getContent() instanceof FxModule p)p.refresh();
    if(active!=null && active.getContent() instanceof FxAttendanceReview review)review.refresh();
    status.setText("Viewing: " + module + ". Select a workflow tab above the table.");
  }
  public void select(FxModule page){
    String module=moduleByPage.get(page);
    // Keep global search text; navigation does not reset the user query.
    TabPane pane=moduleTabs.get(module);
    pane.getSelectionModel().select(tabsByPage.get(page));
    showWorkflow(module,pane);
  }
  private void setActive(Button button){
    if(activeButton==button)return;
    if(activeButton!=null)activeButton.getStyleClass().remove("nav-button-active");
    activeButton=button;
    if(button!=null){
      button.getStyleClass().add("nav-button-active");
    }
  }
  /** Search an accessible module by name; otherwise filter records in the active data table. */
  private void globalSearch(String query){
    if(query==null || query.isBlank()){
      Node current=currentContent();
      FxModule p=current instanceof FxModule f?f:current instanceof TabPane tabs &&
        tabs.getSelectionModel().getSelectedItem()!=null &&
        tabs.getSelectionModel().getSelectedItem().getContent() instanceof FxModule selected?selected:null;
      if(p!=null)p.searchFor("");
      status.setText("Enter a keyword and press Enter to search this table or navigate to a feature.");
      return;
    }
    String q=normalized(query.trim());
    for(Map.Entry<String,TabPane> entry:moduleTabs.entrySet()){
      if(normalized(menuLabel(entry.getKey())).contains(q)){
        showWorkflow(entry.getKey(),entry.getValue());
        status.setText("Opened " + menuLabel(entry.getKey()));
        return;
      }
    }
    for(FxModule module:pages){
      if(normalized(pageTitle(module.getSourceTitle())).contains(q)){
        select(module);
        status.setText("Opened " + pageTitle(module.getSourceTitle()));
        return;
      }
    }
    Node center=currentContent();
    FxModule current=center instanceof FxModule f?f:center instanceof TabPane tabs &&
      tabs.getSelectionModel().getSelectedItem()!=null &&
      tabs.getSelectionModel().getSelectedItem().getContent() instanceof FxModule p?p:null;
    if(current!=null){current.searchFor(query);status.setText("Filtering data by: " + query);return;}
    if(!pages.isEmpty()){
      select(pages.get(0));pages.get(0).searchFor(query);
      status.setText("Searching within " + pageTitle(pages.get(0).getSourceTitle())+ ". Use the menu to search another section.");
    }else status.setText("No matching feature is available for your role.");
  }
  private void showHome(){
    setActive(dashboardNav);
    // Reuse the same center node without reattaching it on repeated clicks.
    if(currentContent()!=dashboard)showContent(dashboard);
    dashboard.refreshIfStale();
    locationLabel.setText("Home / Overview");
    status.setText("Dashboard · Role-based overview " + roleName(role));
  }
  void showCalendarOn(java.time.LocalDate date){calendar.focusDate(date);showCalendar();}
  private void showCalendar(){
    setActive(calendarNav);calendar.refresh();showContent(calendar);
    locationLabel.setText("Home / Weekly Calendar");
    status.setText("Weekly timetable · Current sessions from MySQL.");
  }
  private void showGuide(){
    setActive(null);showContent(homePage());
    locationLabel.setText("Help / Guide");
    status.setText("Role-based testing guide.");
  }
  private void openPage(String title){
    if("Attendance / Overview".equals(title)){
      // Administrator views attendance RESULTS through the read-only management report.
      // Only training/instructor roles have the operational attendance screen.
      if("ADMINISTRATOR".equals(role)){openPage("Report: Attendance");return;}
      if(attendanceReview!=null){
        String module="TRAINING_STAFF".equals(role)?"03 · Attendance Review":"03 · Attendance";
        showWorkflow(module,moduleTabs.get(module));return;
      }
    }
    for(FxModule page:pages)if(title.equals(page.getSourceTitle())){select(page);return;}
    FxDialogs.info("You do not have permission to edit the timetable.");
  }
  private ScrollPane homePage(){
    VBox content=new VBox(16);content.setPadding(new Insets(24));
    Label title=new Label("Getting Started with LabSync");title.getStyleClass().add("page-heading");
    Label desc=new Label("Features depend on the signed-in role, not on developer names.");
    desc.setWrapText(true);desc.getStyleClass().add("subtitle");
    content.getChildren().addAll(title,desc);
    if("ADMINISTRATOR".equals(role)){
      homeCard(content,"1 · ADMINISTRATOR — Administration", "Manage accounts, permissions, and read-only reports, including attendance results.",
        "Create three test accounts: TRAINING_STAFF, INSTRUCTOR, and TECHNICAL_STAFF. Then select Log Out (top right) and sign in to each role to check its workflows.", "User Accounts / OP10", "Open Account Management");
      homeCard(content,"2 · TEST BY ROLE", "Sign in as TRAINING_STAFF to manage training, INSTRUCTOR to record attendance, and TECHNICAL_STAFF to manage equipment and incidents.",
        "Main workflow: students → classes → instructors → labs → timetable → room assignments → computers. Finish with attendance and reports.", null,null);
      homeCard(content,"3 · VERIFY REPORTS", "Administrators can view and export six Excel reports, including attendance results. Only instructors record or amend attendance.",
        "A new database may be empty. Sign in with the operational roles to create sample records first.", "Report: Enrollment", "Open Student Reports");
    } else if("TRAINING_STAFF".equals(role)){
      homeCard(content,"TRAINING — Students and Courses", "Create technology → class → weekly shifts → instructor and qualifications → teaching assignment → student → enrollment.",
        "Each functional group has tabs arranged in workflow order, so you do not need multiple separate menus.","Students / OP1","Start with Students");
      homeCard(content,"SCHEDULING — Labs and Timetable", "Check available labs → create session → select an available lab → confirm room assignment.",
        "Sessions can only be scheduled after classes and suitable weekly shifts exist. Avoid overlapping instructors or labs.","Laboratories / OP6","Start with Labs");
      homeCard(content,"TECHNICAL — Test Coordination", "Computers, placements, hardware faults, and maintenance require the TECHNICAL_STAFF role.",
        "You can use Attendance Review to see session results; only instructors may record or edit attendance.",null,null);
    } else if("INSTRUCTOR".equals(role)){
      homeCard(content,"INSTRUCTOR — Session Attendance", "Open Attendance, select a session, and record present/absent/late statuses for the whole class.",
        "If the list is empty, use TRAINING_STAFF to create classes, assign instructors, and link the instructor user account.","Attendance / Overview","Open Attendance");
      homeCard(content,"INSTRUCTOR — Report Incidents", "Instructors can report computer faults during a practical session; technical staff will receive them.",
        "Use Report Equipment Incident to submit a fault ticket.","Report Equipment Incident","Report Computer Fault");
    } else if("TECHNICAL_STAFF".equals(role)){
      homeCard(content,"TECHNICAL — Equipment Management", "Create computers → assign computers to labs → check the number of working computers for a session.",
        "Training staff manage labs and schedules. Technical staff monitor computers and handle incidents.","Computers / OP7","Open Computer Management");
      homeCard(content,"TECHNICAL — Incidents & Maintenance", "Create ticket → Assigned → In Progress → Resolved → Closed. Record repair details at each step.",
        "Maintenance logs and status history appear in the corresponding tabs.","Incidents / OP9","Open Incident Management");
    }
    Label note=new Label("Tip: F11 toggles full screen • Ctrl + F searches features • My Profile lets you change your password.");
    note.setWrapText(true);note.getStyleClass().add("home-footnote");content.getChildren().add(note);
    ScrollPane scroll=new ScrollPane(content);scroll.setFitToWidth(true);scroll.getStyleClass().add("home-scroll");return scroll;
  }
  private void homeCard(VBox destination,String title,String explanation,String detail,String target,String label){
    Label h=new Label(title);h.getStyleClass().add("home-card-title");
    Label a=new Label(explanation);a.setWrapText(true);
    Label b=new Label(detail);b.setWrapText(true);b.getStyleClass().add("subtitle");
    VBox card=new VBox(9,h,a,b);card.setPadding(new Insets(17));card.getStyleClass().add("home-card");
    if(target!=null){
      Button go=new Button(label);go.getStyleClass().add("primary-button");
      go.setOnAction(e->{for(FxModule p:pages)if(target.equals(p.getSourceTitle())){select(p);break;}});
      card.getChildren().add(go);
    }
    destination.getChildren().add(card);
  }
  public void refreshAll(){
    for(FxModule p:pages)p.refresh();
    if(dashboard!=null)dashboard.refresh();
    if(calendar!=null)calendar.refresh();
    status.setText("Updated role-specific data for "+roleName(role));
  }
  public void safe(FxModule.Checked operation){try{operation.run();if(incidentNotifications!=null)incidentNotifications.refreshNow();Node center=currentContent();if(center instanceof FxModule p)p.refresh();else if(center instanceof TabPane pane){Tab tab=pane.getSelectionModel().getSelectedItem();if(tab!=null && tab.getContent() instanceof FxModule page)page.refresh();}status.setText("List refreshed. If you clicked Cancel, no data was changed.");}
    catch(Exception ex){status.setText("Action failed: "+FxDialogs.message(ex));FxDialogs.error("Unable to complete action",ex);}}

  public static String roleName(String value){return switch(value){
    case "ADMINISTRATOR"->"Administrator";case "TRAINING_STAFF"->"Training Staff";
    case "INSTRUCTOR"->"Instructor";case "TECHNICAL_STAFF"->"Technical Staff";default->value;};}
  private static String groupTitle(String group){
    if(group.startsWith("Training / Students"))return "TRAINING • Administration";
    if(group.startsWith("Instructor / Attendance"))return "INSTRUCTOR • Attendance";
    if(group.startsWith("Scheduling /"))return "SCHEDULING • Rooms";
    if(group.startsWith("Technical / Computers"))return "TECHNICAL • Computers";
    if(group.startsWith("Technical / Software"))return "TECHNICAL • Software & Readiness";
    if(group.startsWith("Technical / Incidents"))return "TECHNICAL • Incidents & Maintenance";
    if(group.startsWith("Instructor / Equipment"))return "INSTRUCTOR • Report Incidents";
    if(group.startsWith("Admin / System"))return "ADMIN • Accounts";
    if(group.startsWith("Admin / Reports"))return "ADMIN • Reports";
    if(group.startsWith("Shared /"))return "Reference Data";
    return group;
  }
  private static String shortTab(String key){return switch(key){
    case "Students / OP1" -> "Students";case "Enrollments / OP1" -> "Enrollments";
    case "Technologies" -> "Technologies";case "Batches / OP2" -> "Classes";
    case "Batch Weekly Shifts" -> "Weekly Shifts";case "Instructors / OP3" -> "Instructors";
    case "Instructor Skills" -> "Qualifications";case "Instructor Assignments" -> "Assignments";
    case "Practical Sessions / OP4" -> "Practical Sessions";
    case "Laboratories / OP6" -> "Labs";case "Lab Allocations / OP5" -> "Room Assignments";
    case "Computers / OP7" -> "Computers";case "Computer Placement / OP8" -> "Computer Locations";
    case "Incidents / OP9" -> "Incidents";case "User Accounts / OP10" -> "Accounts";
    case "Report: Enrollment" -> "Enrollments";case "Report: Lab Equipment" -> "Equipment";
    case "Report: Room Usage History" -> "Room Assignment History";
    case "Report: Session Usage" -> "Sessions";case "Report: Incidents" -> "Incidents";
    case "Report: Attendance" -> "Attendance Results";
    default -> pageTitle(key);
  };}
  public static String pageTitle(String key){
    String title=TITLES.getOrDefault(key,key);
    return title.replaceAll("\\s*(?:[·/]\\s*)?(?:OP|NV)\\d+\\b", "").trim();
  }
  private static final Map<String,String> TITLES=Map.ofEntries(
    Map.entry("Students / OP1","Student Management"), Map.entry("Enrollments / OP1","Class Enrollment"),
    Map.entry("Technologies","Training Technologies"),Map.entry("Batches / OP2","Class Management"),
    Map.entry("Batch Weekly Shifts","Weekly Class Schedule"),Map.entry("Instructors / OP3","Instructor Management"),
    Map.entry("Instructor Skills","Instructor Qualifications"),Map.entry("Instructor Assignments","Instructor Assignments"),
    Map.entry("Practical Sessions / OP4","Practical Sessions"),Map.entry("Schedule Change History","Timetable Change History"),
    Map.entry("Laboratories / OP6","Computer Labs"),Map.entry("Lab Allocations / OP5","Room Assignments"),
    Map.entry("My Practical Sessions","My Teaching Sessions"),Map.entry("My Attendance","Student Attendance"),
    Map.entry("My Class Roster","Class Roster"),Map.entry("Attendance Audit","Attendance Change History"),
    Map.entry("Report Equipment Incident","Report Computer Incidents"),Map.entry("Reference: Computer IDs","Find Computer IDs"),
    Map.entry("Computers / OP7","Computer Management"),Map.entry("Configuration History","Specification Change History"),
    Map.entry("Computer Placement / OP8","Computer Placement"),Map.entry("Computer Movement History","Computer Movement History"),
    Map.entry("Incidents / OP9","Incident & Maintenance Management"),Map.entry("Incident Status History","Incident Status History"),
    Map.entry("Maintenance Records","Maintenance Log"),Map.entry("Reference: Practical Sessions","Find Practical Sessions"),
    Map.entry("Reference: Laboratories","Find Computer Labs"),Map.entry("Reference: Technical Accounts","Find Technical Staff"),
    Map.entry("User Accounts / OP10","Accounts & Permissions"),
    Map.entry("Report: Enrollment","Class Enrollment Report"),Map.entry("Report: Lab Equipment","Computer / Lab Report"),
    Map.entry("Report: Session Usage","Practical Session Report"),Map.entry("Report: Incidents","Incident Report"),
    Map.entry("Report: Room Usage History","Room Assignment History Report"),
    Map.entry("Report: Attendance","Attendance Results · Read Only")
  );
  public static String actionLabel(String input){return ACTIONS.getOrDefault(input,input);}
  private static final Map<String,String> ACTIONS=Map.ofEntries(
    Map.entry("Add Student","Add Student"),Map.entry("Edit selected","Edit Selected Row"),
    Map.entry("Delete selected","Delete Selected Record"),
    Map.entry("Enroll student","Enroll Student in Class"),Map.entry("Cancel selected","Cancel Selected Enrollment"),
    Map.entry("Add technology","Add Technology"),Map.entry("Add weekly shift","Add Weekly Shift"),
    Map.entry("Edit qualification","Edit Selected Qualification"),
    Map.entry("Edit instructor assignment","Edit Instructor Assignment"),
    Map.entry("End instructor assignment","End Selected Assignment"),
    Map.entry("Edit room allocation","Edit Selected Room Assignment"),
    Map.entry("Edit computer placement","Edit Selected Computer Placement"),
    Map.entry("Detach computer","Remove Computer from Lab"),
    Map.entry("Edit enrollment","Edit / Transfer Enrollment"),
    Map.entry("Edit incident","Edit Unassigned Incident Ticket"),
    Map.entry("Edit own teaching incident","Edit My Reported Incident"),
    Map.entry("Delete mistaken incident","Delete Incorrect Technical Ticket"),
    Map.entry("Toggle account active","Lock / Unlock Account"),
    Map.entry("Create batch","Create Class"),Map.entry("Remove selected","Delete Selected Row"),
    Map.entry("Add instructor","Add Instructor"),Map.entry("Add qualification","Add Qualification"),
    Map.entry("Assign / replace","Assign / Replace Instructor"),
    Map.entry("Create session","Create Practical Session"),Map.entry("Complete selected session","Complete Selected Session"),Map.entry("Reschedule","Reschedule Selected Session"),
    Map.entry("Cancel session","Cancel Selected Session"),Map.entry("Add lab","Add Lab"),
    Map.entry("Find available labs","Find Available Labs"),Map.entry("Allocate / change","Assign / Change Lab"),
    Map.entry("Release lab","Cancel Room Assignment"),Map.entry("Record / correct attendance","Record / Correct Attendance"),
    Map.entry("Report incident","Report Computer Fault"),Map.entry("Add computer","Add Computer"),
    Map.entry("Move / allocate","Assign / Move Computer"),
    Map.entry("Check readiness","Check Readiness"),Map.entry("Next state / repair","Process Selected Ticket"),
    Map.entry("Create account","Create Account"),Map.entry("Update selected","Edit Selected Account"),
    Map.entry("Reset selected password","Reset Selected Password"),Map.entry("Filter / dates","Filter Data"),
    Map.entry("Clear filter","Clear Filter"),Map.entry("Export CSV","Export CSV (UTF-8)"),Map.entry("Export Excel","Export Excel (.xlsx)")
  );
}
