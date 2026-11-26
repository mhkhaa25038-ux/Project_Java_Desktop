package com.labsync.view;

import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

/**
 * One shared password input with an accessible show/hide toggle.
 * The existing PasswordField remains the source of truth for validation and submission.
 * No password text is written to logs or persisted by this control.
 */
public final class FxPasswordInput extends HBox {
  private final PasswordField masked;
  private final TextField revealed = new TextField();
  private final Button toggle = new Button();
  private boolean showing;

  public FxPasswordInput(PasswordField field) {
    this.masked = field;
    getStyleClass().add("password-input");
    setAlignment(Pos.CENTER_LEFT);
    setSpacing(5);
    setMinWidth(0);
    setMaxWidth(Double.MAX_VALUE);

    revealed.textProperty().bindBidirectional(masked.textProperty());
    revealed.promptTextProperty().bind(masked.promptTextProperty());
    revealed.setVisible(false);
    revealed.setManaged(false);
    revealed.setMaxWidth(Double.MAX_VALUE);
    masked.setMaxWidth(Double.MAX_VALUE);
    revealed.getStyleClass().add("password-revealed-field");

    StackPane fieldArea = new StackPane(masked, revealed);
    fieldArea.setMinWidth(0);
    fieldArea.setMaxWidth(Double.MAX_VALUE);
    HBox.setHgrow(fieldArea, Priority.ALWAYS);

    toggle.getStyleClass().add("password-visibility-button");
    toggle.setFocusTraversable(false);
    toggle.setMinSize(36, 36);
    toggle.setPrefSize(36, 36);
    toggle.setMaxSize(36, 36);
    toggle.setOnAction(e -> setShowing(!showing));
    getChildren().addAll(fieldArea, toggle);
    setShowing(false);
  }

  public TextField revealedField() { return revealed; }
  public void hidePassword() { setShowing(false); }

  private void setShowing(boolean show) {
    if (showing != show) {
      int caret = showing ? revealed.getCaretPosition() : masked.getCaretPosition();
      showing = show;
      masked.setVisible(!show);
      masked.setManaged(!show);
      revealed.setVisible(show);
      revealed.setManaged(show);
      TextField active = show ? revealed : masked;
      active.requestFocus();
      active.positionCaret(Math.min(caret, active.getLength()));
    }
    toggle.setGraphic(FxIcon.of(showing ? "eye-off" : "eye"));
    String hint = showing ? "Hide Password" : "Show Password";
    toggle.setTooltip(new Tooltip(hint));
    toggle.setAccessibleText(hint);
    toggle.setAccessibleHelp("Click to " + hint.toLowerCase(java.util.Locale.ROOT));
  }
}
