package com.labsync.view;

import com.labsync.service.IncidentImage;
import com.labsync.service.IncidentService;
import java.io.ByteArrayInputStream;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;

/** Shared optional evidence picker and on-demand ticket image viewer. */
public final class FxIncidentImage extends VBox {
  private byte[] data;
  private boolean changed;
  private final ImageView preview=new ImageView();
  private final Label status=new Label();
  private final Button remove=new Button("Remove image");
  public FxIncidentImage(byte[] initial){
    super(6);data=initial;
    Label heading=new Label("Incident image (optional)");heading.getStyleClass().add("form-label");
    Label hint=new Label("PNG / JPEG · Up to 5 MB · 4096 px per side, 12 MP maximum");hint.setWrapText(true);hint.getStyleClass().add("subtitle");
    Button choose=new Button("Choose image...");
    choose.setOnAction(e->{
      FileChooser picker=new FileChooser();picker.setTitle("Select incident evidence");
      picker.getExtensionFilters().add(new FileChooser.ExtensionFilter("PNG / JPEG images","*.png","*.jpg","*.jpeg","*.PNG","*.JPG","*.JPEG"));
      var file=picker.showOpenDialog(getScene()==null?null:getScene().getWindow());
      if(file==null)return;
      try{byte[] next=IncidentImage.read(file.toPath());Image image=decode(next,240,135);data=next;changed=true;update(image);}
      catch(Exception ex){FxDialogs.error("Cannot attach image",ex);}
    });
    remove.setOnAction(e->{data=null;changed=true;update(null);});
    preview.setPreserveRatio(true);preview.setFitWidth(240);preview.setFitHeight(135);status.setWrapText(true);
    FlowPane actions=new FlowPane(8,6,choose,remove);
    getChildren().addAll(heading,hint,actions,status,preview);
    try{update(initial==null?null:decode(initial,240,135));}catch(Exception ex){update(null);status.setText("Stored image could not be displayed. Choose a replacement or remove it.");remove.setDisable(false);}
  }
  public byte[] bytes(){return data;}
  public boolean changed(){return changed;}
  private void update(Image image){
    preview.setImage(image);preview.setVisible(image!=null);preview.setManaged(image!=null);
    remove.setDisable(data==null);status.setText(data==null?"No image attached":String.format(java.util.Locale.ROOT,"Image attached (%.1f KB)",data.length/1024.0));
  }
  private static Image decode(byte[] data,double w,double h){
    Image img=new Image(new ByteArrayInputStream(data),w,h,true,true);
    if(img.isError())throw new IllegalArgumentException("Unable to display the image.");return img;
  }
  public static void view(long ticket)throws Exception{
    byte[] bytes=IncidentService.incidentImage(ticket);
    if(bytes==null){FxDialogs.info("No image attached to this incident.");return;}
    IncidentImage.validate(bytes);
    var bounds=FxDialogs.activeScreenBounds();
    double w=Math.min(900,bounds.getWidth()-100),h=Math.min(650,bounds.getHeight()-220);
    ImageView image=new ImageView(decode(bytes,w,h));image.setPreserveRatio(true);
    ScrollPane scroll=new ScrollPane(new StackPane(image));scroll.setFitToWidth(true);scroll.setFitToHeight(true);
    scroll.setPrefViewportWidth(w);scroll.setPrefViewportHeight(h);
    Dialog<ButtonType> dialog=new Dialog<>();dialog.setTitle("LabSync • Incident Image");FxDialogs.style(dialog);dialog.setResizable(true);
    dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);dialog.getDialogPane().setContent(scroll);dialog.showAndWait();
  }
}
