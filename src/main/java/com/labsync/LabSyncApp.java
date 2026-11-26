package com.labsync;

import com.labsync.service.AuthService;
import com.labsync.view.FxDialogs;
import com.labsync.view.FxWorkbench;
import com.labsync.view.FxPasswordRecovery;
import com.labsync.service.AccountProfileService;
import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import java.util.Arrays;

/** JavaFX desktop launcher. No Swing dependency is used by the application. */
public final class LabSyncApp extends Application {
  private Stage primary;
  @Override public void start(Stage stage) {
    primary=stage;primary.setTitle("LabSync | Computer Lab Management System");primary.setMinWidth(750);primary.setMinHeight(530);primary.setFullScreenExitHint("Press F11 or ESC to exit full screen");
    try {
      // Support fresh installations without role records while preserving existing data.
      AuthService.ensureRoles();
      AccountProfileService.ensureTables();
      if (AuthService.needsBootstrap() && !firstAdmin()) { Platform.exit(); return; }
      showLogin();
    } catch (Exception e) {
      FxDialogs.error("Could Not Initialize Database Connection",e);
      errorScene(e);
    }
    primary.show();
    primary.setMaximized(true);
  }
  private boolean firstAdmin() throws Exception {
    String[] value=FxDialogs.form("Initial Administrator Setup",new String[]{"Username","Password","Confirm Password"},new String[]{"admin","",""});
    if(value==null)return false;
    if(!value[1].equals(value[2]))throw new IllegalArgumentException("Passwords do not match. Restart the application and try again.");
    char[] pass=value[1].toCharArray();
    try{AuthService.bootstrap(value[0].trim(),pass);}finally{Arrays.fill(pass,'\0');}
    return true;
  }
  public void showLogin() {
    try {
      FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/labsync/Login.fxml"));
      Parent view = loader.load();
      com.labsync.view.FxLoginController controller = loader.getController();
      controller.configure(primary, this::showDashboard);
      scene(view, 1040, 680);
    } catch (Exception e) {
      FxDialogs.error("Could Not Open Login Screen", e);
      errorScene(e);
    }
  }
  private void showDashboard(){
    scene(new FxWorkbench(primary,()->{AuthService.logout();showLogin();}),1100,740);
    if("ADMINISTRATOR".equals(AuthService.role())){
      try{if(AuthService.unusedAdminBackupCodes()==0){
        Platform.runLater(()->FxDialogs.info("The Administrator account has no backup recovery codes. " +
          "Open My Profile → Generate 5 Backup Codes and store them safely for self-service password recovery."));
      }}catch(Exception ignored){/* Optional migration may not yet be imported; SQL guide covers it. */}
    }
  }
  private void errorScene(Exception e){VBox root=new VBox(18,new Label("Could Not Connect to Database"),new Label("Check config/db.properties and initialize the database using database/LabSync_CSDL_Moi_Giu_7_Tai_Khoan.sql."),new Label(FxDialogs.message(e)));
    root.setPadding(new Insets(35));root.setAlignment(Pos.CENTER);scene(root,1060,720);}
  private void scene(javafx.scene.Parent root,double width,double height){
    // Keep the same Scene and Stage when switching authentication views.
    // Replacing a sized Scene can reset native Windows maximized bounds.
    if(primary.getScene()!=null){primary.getScene().setRoot(root);return;}
    Scene scene=new Scene(root,width,height);
    var css=getClass().getResource("/com/labsync/theme.css");if(css!=null)scene.getStylesheets().add(css.toExternalForm());primary.setScene(scene);
    scene.setOnKeyPressed(event->{
      if(event.getCode()==javafx.scene.input.KeyCode.F11){primary.setFullScreen(!primary.isFullScreen());event.consume();}
    });
  }
  public static void main(String[] args){launch(args);}
}
