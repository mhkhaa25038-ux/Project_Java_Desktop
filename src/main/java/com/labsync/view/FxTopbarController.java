package com.labsync.view;

import com.labsync.service.AccountProfileService;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.image.*;
import javafx.scene.shape.Circle;
import javafx.geometry.Insets;
import javafx.scene.layout.StackPane;
import java.io.ByteArrayInputStream;
import java.util.function.Consumer;

/** Header actions and persisted user avatar. No duplicate application menus. */
public final class FxTopbarController {
  @FXML private Label locationText, accountText, profileName, avatarInitial;
  @FXML private ImageView avatarImage;
  @FXML private TextField globalSearch;
  @FXML private StackPane notificationBox;
  @FXML private Label notificationBadge;
  @FXML private Button notificationButton;
  @FXML private Button profileButton, logoutButton, searchButton;

  public Label locationLabel(){ return locationText; }
  public TextField searchField(){ return globalSearch; }
  public void setAccount(String value){ accountText.setText(value); refreshProfile(); }
  public void refreshProfile(){
    try {
      AccountProfileService.Profile p=AccountProfileService.load();
      String displayName=cleanDisplayName(p.fullName());
      profileName.setText(displayName);
      avatarInitial.setText(displayName.isBlank()?"U":displayName.substring(0,1).toUpperCase());
      byte[] photo=p.photo();
      if(photo!=null && photo.length>0){
        Image image=new Image(new ByteArrayInputStream(photo),40,40,false,true);
        if(image.isError())throw new IllegalArgumentException("Invalid profile image");
        avatarImage.setImage(image);
        avatarImage.setClip(new Circle(20,20,20));
        avatarInitial.setVisible(false);
      } else {avatarImage.setImage(null);avatarInitial.setVisible(true);}
    } catch (Exception e) {
      avatarImage.setImage(null);avatarInitial.setVisible(true);
      profileName.setText("My Profile");
    }
  }

  private static String cleanDisplayName(String raw){
    String value=raw==null?"":raw.trim();
    value=value.replaceAll("\\s*\\((?i:demo)\\)\\s*$","").trim();
    return value;
  }
  public Button notificationButton(){return notificationButton;}
  public void setNotificationsVisible(boolean visible){
    notificationBox.setVisible(visible);notificationBox.setManaged(visible);
  }
  /** The badge is a StackPane overlay and must be managed to receive its TOP_RIGHT layout. */
  public void setNotificationCount(int pending){
    if(notificationBadge==null||notificationButton==null)return;
    int count=Math.max(0,pending);
    notificationBadge.setText(count>9?"9+":Integer.toString(count));
    notificationBadge.setVisible(count>0);
    if(count>0){
      if(!notificationButton.getStyleClass().contains("notification-has-pending"))
        notificationButton.getStyleClass().add("notification-has-pending");
    }else notificationButton.getStyleClass().remove("notification-has-pending");
  }
  @FXML private void initialize(){
    if(notificationBadge!=null){
      notificationBadge.setManaged(true);
      notificationBadge.setMouseTransparent(true);
      StackPane.setAlignment(notificationBadge,javafx.geometry.Pos.TOP_RIGHT);
      StackPane.setMargin(notificationBadge,new Insets(-7,-6,0,0));
    }
    if(notificationButton!=null){
      notificationButton.setGraphic(FxIcon.of("bell"));
      notificationButton.setTooltip(new Tooltip("Equipment Incident Notifications · Automatically Updated"));
    }
    if(searchButton!=null){
      searchButton.setGraphic(FxIcon.of("search"));
      searchButton.setContentDisplay(ContentDisplay.LEFT);
      searchButton.setGraphicTextGap(7);
    }
    if(logoutButton!=null){
      logoutButton.setGraphic(FxIcon.of("logout"));
      logoutButton.setContentDisplay(ContentDisplay.LEFT);
      logoutButton.setGraphicTextGap(8);
      logoutButton.getStyleClass().add("logout-accent");
    }
  }

  public void bind(Runnable profile,Runnable logout,Consumer<String> search){
    profileButton.setTooltip(new Tooltip("Profile, photo, and password settings"));
    profileButton.setOnAction(e->profile.run());
    logoutButton.setOnAction(e->logout.run());
    globalSearch.setOnAction(e->search.accept(globalSearch.getText().trim()));
    searchButton.setOnAction(e->search.accept(globalSearch.getText().trim()));
    searchButton.setTooltip(new Tooltip("Find a feature or filter the current table"));
  }
}
