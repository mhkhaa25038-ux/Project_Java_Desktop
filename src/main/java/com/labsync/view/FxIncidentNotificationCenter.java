package com.labsync.view;

import com.labsync.service.IncidentNotificationService;
import javafx.application.Platform;
import javafx.geometry.Side;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** Equipment incident notifications only. Visible to instructors and technical staff. */
public final class FxIncidentNotificationCenter implements AutoCloseable {
  private final FxTopbarController topbar;
  private final Runnable openIncidents;
  private final ScheduledExecutorService background;
  private final boolean tech,teacher;
  private final AtomicBoolean closed=new AtomicBoolean();
  private volatile IncidentNotificationService.Feed incidents=new IncidentNotificationService.Feed(0,java.util.List.of());
  private volatile String error="";
  private final ContextMenu popup=new ContextMenu();

  public FxIncidentNotificationCenter(FxTopbarController header,String role,Runnable onOpenIncidents){
    topbar=header;openIncidents=onOpenIncidents;
    tech="TECHNICAL_STAFF".equals(role);teacher="INSTRUCTOR".equals(role);
    boolean permitted=tech||teacher;
    topbar.setNotificationsVisible(permitted);
    if(!permitted){background=null;return;}
    topbar.notificationButton().setOnAction(e->{
      display();
      if(popup.isShowing())popup.hide();
      else popup.show(topbar.notificationButton(),Side.BOTTOM,-295,8);
      refreshNow();
    });
    background=Executors.newSingleThreadScheduledExecutor(task->{
      Thread thread=new Thread(task,"labsync-incidents");thread.setDaemon(true);return thread;
    });
    background.scheduleWithFixedDelay(this::load,0,10,TimeUnit.SECONDS);
  }
  public void refreshNow(){if(background!=null&&!closed.get())background.execute(this::load);}
  private void load(){
    if(closed.get())return;
    try{
      IncidentNotificationService.Feed result=IncidentNotificationService.read();
      if(closed.get())return;
      incidents=result;error="";
      Platform.runLater(()->{
        if(closed.get())return;
        topbar.setNotificationCount(result.unread());
        topbar.notificationButton().setTooltip(new Tooltip(
          tech?"Unassigned instructor reports: "+result.unread():
          "Your unresolved incidents: "+result.unread()));
        if(popup.isShowing())display();
      });
    }catch(Exception ex){
      error=FxDialogs.message(ex);
      Platform.runLater(()->{if(!closed.get()&&popup.isShowing())display();});
    }
  }
  private void display(){
    popup.getItems().clear();popup.getStyleClass().add("incident-notification-menu");
    Label heading=new Label(tech?"INSTRUCTOR INCIDENT REPORTS":"EQUIPMENT INCIDENT NOTIFICATIONS");
    heading.getStyleClass().add("notification-popup-heading");
    VBox header=new VBox(3,heading,new Label("Updates every 10 seconds · Select a notification to open"));
    header.getStyleClass().add("notification-popup-head");
    popup.getItems().add(new CustomMenuItem(header,false));
    if(!error.isBlank()){
      MenuItem unavailable=new MenuItem("Could not load notifications: "+error);
      unavailable.setDisable(true);popup.getItems().add(unavailable);
    }else{
      for(IncidentNotificationService.Notice incident:incidents.items()){
        Label title=new Label(incident.computer()+" · "+incident.title());
        title.setWrapText(true);title.setMaxWidth(320);title.getStyleClass().add("notification-item-title");
        Label meta=new Label(incident.code()+" · "+incidentState(incident.status()));
        meta.getStyleClass().add("notification-item-meta");
        VBox details=new VBox(3,title,meta);details.getStyleClass().add("notification-item-box");
        CustomMenuItem item=new CustomMenuItem(details);
        item.setOnAction(e->{openIncidents.run();refreshNow();});popup.getItems().add(item);
      }
      if(incidents.items().isEmpty()){
        MenuItem empty=new MenuItem("No notifications.");
        empty.setDisable(true);popup.getItems().add(empty);
      }
    }
    popup.getItems().add(new SeparatorMenuItem());
    MenuItem view=new MenuItem(tech?"Open Incident Ticket":"View Computer Fault Report",FxIcon.of("eye"));
    view.setOnAction(e->openIncidents.run());popup.getItems().add(view);
  }
  private static String incidentState(String code){return switch(code){
    case "OPEN"->"New Report";case "ASSIGNED"->"Accepted";case "IN_PROGRESS"->"In Progress";
    case "RESOLVED"->"Resolved";case "CLOSED"->"Closed";default->code;};}
  @Override public void close(){
    if(closed.compareAndSet(false,true)){popup.hide();if(background!=null)background.shutdownNow();}
  }
}
