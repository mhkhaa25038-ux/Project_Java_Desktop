package com.labsync.view;

import com.labsync.service.AccountProfileService;
import com.labsync.service.AuthService;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.shape.Circle;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import java.io.*;
import java.nio.file.Files;
import java.util.Arrays;

/** Editable per-user profile. Not an administrative account form. */
public final class FxProfilePage extends ScrollPane {
  private byte[] selectedPhoto;
  private boolean photoChanged;
  private final ImageView imageView=new ImageView();
  private final Label noImage=new Label("No Photo");
  private final TextField fullName=new TextField();
  private final TextField email=new TextField();
  private final TextField phone=new TextField();
  private final TextArea biography=new TextArea();
  private final PasswordField currentPassword=new PasswordField();
  private final PasswordField newPassword=new PasswordField();
  private final PasswordField confirmation=new PasswordField();
  private final Runnable onSaved;
  private final Stage stage;

  public FxProfilePage(Stage stage,Runnable onSaved){
    this.stage=stage;this.onSaved=onSaved;
    setFitToWidth(true);getStyleClass().add("profile-scroll");
    VBox content=new VBox(14);content.setPadding(new Insets(18,24,26,24));content.setMaxWidth(900);
    Label title=new Label("My Profile");title.getStyleClass().add("page-heading");
    Label subtitle=new Label("Update your personal details and profile photo. Changes are saved to MySQL.");
    subtitle.getStyleClass().add("subtitle");subtitle.setWrapText(true);

    imageView.setFitWidth(100);imageView.setFitHeight(100);imageView.setPreserveRatio(false);
    imageView.setClip(new Circle(50,50,50));
    StackPane avatar=new StackPane(imageView,noImage);avatar.getStyleClass().add("profile-avatar");
    avatar.setMinSize(112,112);avatar.setPrefSize(112,112);avatar.setMaxSize(112,112);
    Button choosePhoto=new Button("Choose Photo");choosePhoto.setOnAction(e->pickPhoto());
    Button removePhoto=new Button("Remove Photo");removePhoto.setOnAction(e->{selectedPhoto=null;photoChanged=true;drawAvatar();});
    Label photoInfo=new Label("PNG or JPG, up to 2 MB");photoInfo.getStyleClass().add("subtitle");
    HBox photoActions=new HBox(10,choosePhoto,removePhoto);photoActions.setAlignment(Pos.CENTER_LEFT);
    VBox photoControls=new VBox(7,new Label("Profile Photo"),photoActions,photoInfo);
    HBox photoRow=new HBox(20,avatar,photoControls);photoRow.setAlignment(Pos.CENTER_LEFT);

    fullName.setPromptText("Display Name");email.setPromptText("Contact Email");phone.setPromptText("Phone Number (Optional)");
    biography.setPromptText("Tell us about yourself...");biography.setPrefRowCount(3);biography.setWrapText(true);
    GridPane fields=new GridPane();fields.setHgap(20);fields.setVgap(15);
    ColumnConstraints col1=new ColumnConstraints();col1.setPercentWidth(50);col1.setHgrow(Priority.ALWAYS);
    ColumnConstraints col2=new ColumnConstraints();col2.setPercentWidth(50);col2.setHgrow(Priority.ALWAYS);
    fields.getColumnConstraints().addAll(col1,col2);
    fields.add(labeled("Full Name *",fullName),0,0);
    fields.add(labeled("Email",email),1,0);
    fields.add(labeled("Phone Number",phone),0,1);
    fields.add(labeled("Bio",biography),0,2,2,1);
    Button save=new Button("Save Changes");save.getStyleClass().add("primary-button");save.setOnAction(e->saveProfile());
    VBox personalCard=new VBox(13,photoRow,fields,save);personalCard.getStyleClass().add("profile-card");

    currentPassword.setPromptText("Current Password");newPassword.setPromptText("New Password (at least 8 characters)");
    confirmation.setPromptText("Re-enter New Password");
    Button change=new Button("Update Password");change.getStyleClass().add("primary-button");change.setOnAction(e->changePassword());
    Label securityInfo=new Label("Enter your correct current password. If forgotten, use Forgot Password on the login screen.");
    securityInfo.setWrapText(true);securityInfo.getStyleClass().add("subtitle");
    VBox securityCard=new VBox(12,new Label("Change Password"),labeledPassword("Current Password",currentPassword),
        labeledPassword("New Password",newPassword),labeledPassword("Confirm Password",confirmation),securityInfo,change);
    securityCard.getStyleClass().add("profile-card");
    content.getChildren().addAll(title,subtitle,personalCard,securityCard);
    if("ADMINISTRATOR".equals(AuthService.role())){
      Label backupTitle=new Label("Administrator Backup Recovery Codes");
      backupTitle.getStyleClass().add("home-card-title");
      Label backupInfo=new Label("LSB-... backup codes recover ONLY this Administrator account, " +
          "not staff accounts. To issue an LS-... code for any role, open Accounts → " +
          "select the user → Generate Recovery Code. Each backup code works once; generating new codes invalidates old ones.");
      backupInfo.setWrapText(true);backupInfo.getStyleClass().add("subtitle");
      Label count=new Label();
      try{count.setText("Remaining usable codes: " + AuthService.unusedAdminBackupCodes());}
      catch(Exception ex){count.setText("Could not load recovery-code status: " + FxDialogs.message(ex));}
      Button generate=new Button("Generate / Replace 5 Backup Codes");
      generate.getStyleClass().add("primary-button");
      generate.setOnAction(ev-> {
        PasswordField verification=new PasswordField();
        verification.setPromptText("Current Administrator Password");
        Dialog<String> confirmDialog=new Dialog<>();confirmDialog.initOwner(stage);FxDialogs.style(confirmDialog);
        confirmDialog.setTitle("Verify Administrator");
        confirmDialog.setHeaderText("Enter current password to generate recovery codes");
        confirmDialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK,ButtonType.CANCEL);
        confirmDialog.getDialogPane().setContent(new VBox(9,new Label("Current Password"),new FxPasswordInput(verification)));
        confirmDialog.setResultConverter(b->b==ButtonType.OK?verification.getText():null);
        String password=confirmDialog.showAndWait().orElse(null);
        if(password==null)return;
        char[] secret=password.toCharArray();
        try{
          java.util.List<String> codes=AuthService.generateAdminBackupCodes(secret);
          showBackupCodes(codes);
          count.setText("Remaining usable codes: "+AuthService.unusedAdminBackupCodes());
        }catch(Exception ex){FxDialogs.error("Could Not Generate Backup Codes",ex);}
        finally{java.util.Arrays.fill(secret,'\0');verification.clear();}
      });
      VBox backupCard=new VBox(13,backupTitle,backupInfo,count,generate);
      backupCard.getStyleClass().add("profile-card");
      content.getChildren().add(backupCard);
    }
    StackPane holder=new StackPane(content);holder.setAlignment(Pos.TOP_CENTER);
    setContent(holder);
    refresh();
  }
  private void showBackupCodes(java.util.List<String> codes){
    Alert dialog=new Alert(Alert.AlertType.INFORMATION);
    dialog.initOwner(stage);FxDialogs.style(dialog);dialog.setTitle("LabSync • Backup Codes");
    dialog.setHeaderText("Save these five codes now — they cannot be viewed after closing");
    TextArea list=new TextArea(String.join("\n",codes));
    list.setEditable(false);list.setWrapText(false);list.setPrefRowCount(7);
    Label warning=new Label("Store privately. Do not share codes in group chats or include them in project reports.");
    warning.setWrapText(true);
    Button copy=new Button("Copy 5 Codes");
    copy.setOnAction(ev->{javafx.scene.input.ClipboardContent content=new javafx.scene.input.ClipboardContent();
      content.putString(String.join("\n",codes));javafx.scene.input.Clipboard.getSystemClipboard().setContent(content);});
    VBox box=new VBox(10,warning,list,copy);box.setPadding(new Insets(15));box.setPrefWidth(530);
    dialog.getDialogPane().setContent(box);dialog.showAndWait();
  }
  private VBox labeledPassword(String label,PasswordField input){
    Label heading=new Label(label);heading.getStyleClass().add("form-label");
    return new VBox(7,heading,new FxPasswordInput(input));
  }
  private VBox labeled(String label,Control input){
    Label l=new Label(label);l.getStyleClass().add("form-label");
    input.setMaxWidth(Double.MAX_VALUE);
    return new VBox(7,l,input);
  }
  public void refresh(){
    try{
      AccountProfileService.Profile p=AccountProfileService.load();
      fullName.setText(p.fullName());email.setText(p.email());phone.setText(p.phone());biography.setText(p.biography());
      selectedPhoto=p.photo();photoChanged=false;drawAvatar();
      currentPassword.clear();newPassword.clear();confirmation.clear();
    }catch(Exception e){FxDialogs.error("Could Not Load Profile",e);}
  }
  private void drawAvatar(){
    if(selectedPhoto==null){imageView.setImage(null);noImage.setVisible(true);return;}
    Image image=new Image(new ByteArrayInputStream(selectedPhoto));
    if(image.isError()) {imageView.setImage(null);noImage.setVisible(true);return;}
    imageView.setImage(image);noImage.setVisible(false);
  }
  private void pickPhoto(){
    FileChooser chooser=new FileChooser();chooser.setTitle("Choose Profile Photo");
    chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PNG / JPEG Images","*.png","*.jpg","*.jpeg"));
    File file=chooser.showOpenDialog(stage);if(file==null)return;
    try{
      if(Files.size(file.toPath())>AccountProfileService.MAX_PHOTO_BYTES)throw new IllegalArgumentException("Image must be smaller than 2 MB.");
      byte[] bytes=Files.readAllBytes(file.toPath());AccountProfileService.mimeType(bytes);
      Image probe=new Image(new ByteArrayInputStream(bytes));
      if(probe.isError())throw new IllegalArgumentException("Unable to read this image. Select a different PNG or JPEG image.");
      selectedPhoto=bytes;photoChanged=true;drawAvatar();
    }catch(Exception e){FxDialogs.error("Invalid Profile Photo",e);}
  }
  private void saveProfile(){
    try{
      AccountProfileService.save(fullName.getText(),email.getText(),phone.getText(),biography.getText(),selectedPhoto,photoChanged);
      photoChanged=false;onSaved.run();FxDialogs.info("Profile saved successfully.");
    }catch(Exception e){FxDialogs.error("Could Not Save Profile",e);}
  }
  private void changePassword(){
    char[] old=currentPassword.getText().toCharArray(),next=newPassword.getText().toCharArray(),repeat=confirmation.getText().toCharArray();
    try{
      if(next.length<8)throw new IllegalArgumentException("New password must contain at least 8 characters.");
      if(!Arrays.equals(next,repeat))throw new IllegalArgumentException("Passwords do not match.");
      AuthService.changePassword(old,next);
      currentPassword.clear();newPassword.clear();confirmation.clear();FxDialogs.info("Password changed successfully.");
    }catch(Exception e){FxDialogs.error("Could Not Change Password",e);}
    finally{Arrays.fill(old,'\0');Arrays.fill(next,'\0');Arrays.fill(repeat,'\0');}
  }
}
