package com.labsync.view;

import com.labsync.service.AuthService;
import javafx.fxml.FXML;
import javafx.application.Platform;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.geometry.Pos;
import javafx.stage.Stage;
import java.util.Arrays;

/** FXML login controller. Secrets are cleared from UI immediately after each login attempt. */
public final class FxLoginController {
  @FXML private TextField username;
  @FXML private PasswordField password;
  @FXML private HBox passwordRow;
  private FxPasswordInput passwordInput;
  @FXML private Hyperlink forgotLink;
  @FXML private Button signInButton;
  @FXML private Label errorText;
  @FXML private VBox featureList, heroContent, loginCard;
  @FXML private StackPane brandBadge, accountGlyph, passwordGlyph;

  private static HBox feature(String icon,String name,String note){
    StackPane glyph=new StackPane(FxIcon.of(icon));
    glyph.getStyleClass().add("login-feature-icon");
    Label title=new Label(name);title.getStyleClass().add("login-feature-name");
    Label subtitle=new Label(note);subtitle.getStyleClass().add("login-feature-description");subtitle.setWrapText(true);
    VBox texts=new VBox(4,title,subtitle);texts.setMinWidth(0);
    HBox row=new HBox(14,glyph,texts);row.setAlignment(Pos.CENTER_LEFT);
    HBox.setHgrow(texts,Priority.ALWAYS);
    row.getStyleClass().add("login-feature-row");
    return row;
  }

  private static void decorateFocus(TextField field){
    if(field.getParent() instanceof HBox wrapper){
      field.focusedProperty().addListener((obs,oldValue,focused)->{
        if(focused){
          if(!wrapper.getStyleClass().contains("login-field-focused"))
            wrapper.getStyleClass().add("login-field-focused");
        }else wrapper.getStyleClass().remove("login-field-focused");
      });
    }
  }

  private static void trackFocus(TextField field,HBox wrapper) {
    field.focusedProperty().addListener((obs,previous,focused)->{
      if(focused && !wrapper.getStyleClass().contains("login-field-focused"))
        wrapper.getStyleClass().add("login-field-focused");
      else if(!focused)wrapper.getStyleClass().remove("login-field-focused");
    });
  }

  public void configure(Stage owner, Runnable onSuccess) {
    heroContent.setMaxHeight(Region.USE_PREF_SIZE);
    loginCard.setMaxHeight(Region.USE_PREF_SIZE);
    // UI-only visual elements. These describe supported modules without faking live data.
    brandBadge.getChildren().setAll(FxIcon.of("cube"));
    accountGlyph.getChildren().setAll(FxIcon.of("user"));
    passwordGlyph.getChildren().setAll(FxIcon.of("shield"));
    featureList.getChildren().setAll(
      feature("calendar","Practical Sessions","Track classes and lab usage schedules"),
      feature("people","Students & Classes","Manage enrollments according to your account permissions"),
      feature("monitor","Equipment & Incidents","Track computers and maintenance status")
    );
    signInButton.setGraphic(FxIcon.of("login"));
    signInButton.setContentDisplay(ContentDisplay.RIGHT);
    signInButton.setGraphicTextGap(14);
    decorateFocus(username);
    // Detach the FXML field before wrapping it (a JavaFX Node has one parent).
    int slot = passwordRow.getChildren().indexOf(password);
    passwordRow.getChildren().remove(slot);
    passwordInput = new FxPasswordInput(password);
    passwordRow.getChildren().add(slot, passwordInput);
    HBox.setHgrow(passwordInput, Priority.ALWAYS);
    trackFocus(password, passwordRow);
    trackFocus(passwordInput.revealedField(), passwordRow);

    signInButton.setOnAction(e -> {
      String name = username.getText().trim();
      char[] secret = password.getText().toCharArray();
      try {
        if (name.isBlank() || secret.length == 0) {
          errorText.setText("Enter your username and password.");
        } else if (AuthService.login(name, secret)) {
          errorText.setText("");
          onSuccess.run();
        } else {
          errorText.setText("Invalid credentials or the account is locked.");
        }
      } catch (Exception ex) {
        errorText.setText(FxDialogs.message(ex));
      } finally {
        Arrays.fill(secret, '\0');
        password.clear();
        passwordInput.hidePassword();
      }
    });
    password.setOnAction(e -> signInButton.fire());
    passwordInput.revealedField().setOnAction(e -> signInButton.fire());
    forgotLink.setOnAction(e -> FxPasswordRecovery.show(owner, username.getText().trim()));
    Platform.runLater(username::requestFocus);
  }
}
