package com.labsync;

import com.labsync.service.IncidentImage;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.util.Arrays;
import javax.imageio.ImageIO;

/** Run with java -cp target/test-classes:target/classes com.labsync.IncidentImageSmoke. */
public final class IncidentImageSmoke {
  private static int passed;
  private static void valid(byte[] bytes){IncidentImage.validate(bytes);passed++;}
  private static void invalid(byte[] bytes){
    try{IncidentImage.validate(bytes);throw new AssertionError("Invalid image accepted");}
    catch(IllegalArgumentException expected){passed++;}
  }
  private static byte[] image(String format,int w,int h)throws Exception{
    ByteArrayOutputStream out=new ByteArrayOutputStream();
    if(!ImageIO.write(new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB),format,out))throw new AssertionError("No image writer");
    return out.toByteArray();
  }
  public static void main(String[] args)throws Exception{
    byte[] png=image("png",32,24),jpeg=image("jpeg",32,24);
    valid(null);valid(png);valid(jpeg);
    invalid(new byte[0]);invalid("not an image".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    invalid(new byte[IncidentImage.MAX_BYTES+1]);invalid(image("gif",16,16));
    invalid(Arrays.copyOf(png,24));invalid(image("png",4097,1));
    invalid(image("png",4000,3100));
    var file=Files.createTempFile("labsync-evidence-",".png");
    try{Files.write(file,png);if(!Arrays.equals(IncidentImage.read(file),png))throw new AssertionError("Image bytes changed");passed++;}
    finally{Files.deleteIfExists(file);}
    System.out.println("IncidentImageSmoke: "+passed+" checks passed");
  }
}
