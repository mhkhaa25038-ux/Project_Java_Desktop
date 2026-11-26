package com.labsync.view;

import com.labsync.service.AuthService;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import java.util.Arrays;

/** Self-service password reset: admin-issued LS- codes work for all roles;
 * only administrators may use their own pre-generated LSB- emergency backup codes. */
public final class FxPasswordRecovery {
  private FxPasswordRecovery(){}
  public static void show(Stage owner,String initialUsername){
    Dialog<Void> dialog=new Dialog<>();dialog.initOwner(owner);FxDialogs.style(dialog);dialog.setTitle("LabSync • Forgot Password");
    dialog.setHeaderText("Reset Password with a Verification Code");
    ButtonType submit=new ButtonType("Reset Password",ButtonBar.ButtonData.OK_DONE);
    dialog.getDialogPane().getButtonTypes().addAll(submit,ButtonType.CANCEL);
    TextField username=new TextField(initialUsername==null?"":initialUsername.trim());username.setPromptText("Username");
    PasswordField recoveryCode=new PasswordField();recoveryCode.setPromptText("Enter an LS-... code issued by an Administrator");
    PasswordField next=new PasswordField();next.setPromptText("At least 8 characters");
    PasswordField repeat=new PasswordField();repeat.setPromptText("Re-enter your new password");
    Label info=new Label("Any role can reset a password using an LS-... code issued by an Administrator " +
        "for the correct username (valid for 30 minutes and one use only). " +
        "Only an Administrator can use LSB-... backup codes created for their own account. " +
        "The system does not automatically send emails.");
    info.setWrapText(true);info.getStyleClass().add("subtitle");
    Label codeHint=new Label("The Administrator must issue an LS-... code for your exact username.");
    codeHint.setWrapText(true);codeHint.getStyleClass().add("subtitle");
    recoveryCode.textProperty().addListener((obs,oldCode,newCode)->{
      if(newCode!=null && newCode.trim().startsWith("LSB-"))
        codeHint.setText("Note: LSB-... codes are ONLY for the Administrator account that generated them. Staff need an LS-... code issued by an Administrator.");
      else codeHint.setText("The Administrator must issue an LS-... code for your exact username.");
    });
    Label error=new Label();error.setWrapText(true);error.getStyleClass().add("error-text");
    VBox content=new VBox(11,info,labeled("Username",username),
        labeledPassword("Recovery Code",recoveryCode),codeHint,
        labeledPassword("New Password",next),labeledPassword("Confirm Password",repeat),error);
    content.setPadding(new Insets(13));content.setPrefWidth(490);
    dialog.getDialogPane().setContent(content);
    Node resetButton=dialog.getDialogPane().lookupButton(submit);
    resetButton.addEventFilter(javafx.event.ActionEvent.ACTION,ev->{
      char[] password=next.getText().toCharArray();char[] confirmation=repeat.getText().toCharArray();
      try{
        if(!Arrays.equals(password,confirmation))throw new IllegalArgumentException("Passwords do not match.");
        AuthService.recoverPassword(username.getText(),recoveryCode.getText(),password);
        FxDialogs.info("Password changed. Sign in using your new password.");
      }catch(Exception e){error.setText(FxDialogs.message(e));ev.consume();}
      finally{Arrays.fill(password,'\0');Arrays.fill(confirmation,'\0');}
    });
    dialog.showAndWait();
  }
  /** Copyable, one-time admin-facing recovery code. Never put the code in logs. */
  public static void showIssuedCode(String code,String username,String fullName,String role){
    Alert alert=new Alert(Alert.AlertType.INFORMATION);FxDialogs.style(alert);
    alert.setTitle("LabSync • Recovery Code for " + username);
    alert.setHeaderText("LS-... code generated (valid for 30 minutes, one use only)");
    Label detail=new Label("Give this code directly only to the verified account owner:\n"+
        fullName + " (" + username + ") — " + role + "\n"+
        "The recipient selects 'Forgot Password?' on the sign-in screen and enters their exact username, " +
        "the LS-... code and a new password. Do not share the code with anyone else.");
    detail.setWrapText(true);
    TextField value=new TextField(code);value.setEditable(false);value.setMaxWidth(Double.MAX_VALUE);
    Button copy=new Button("Copy Code");copy.setOnAction(e->{
      javafx.scene.input.ClipboardContent clipboard=new javafx.scene.input.ClipboardContent();
      clipboard.putString(code);javafx.scene.input.Clipboard.getSystemClipboard().setContent(clipboard);
      copy.setText("Copied");
    });
    VBox box=new VBox(12,detail,value,copy);box.setPadding(new Insets(12));box.setPrefWidth(460);
    alert.getDialogPane().setContent(box);
    alert.showAndWait();
  }
  private static VBox labeledPassword(String label,PasswordField input){
    Label title=new Label(label);title.getStyleClass().add("form-label");
    return new VBox(5,title,new FxPasswordInput(input));
  }
  private static VBox labeled(String text,Control input){Label label=new Label(text);label.getStyleClass().add("form-label");
    input.setMaxWidth(Double.MAX_VALUE);return new VBox(5,label,input);}
}
