package com.labsync.service;

import java.io.*;
import java.nio.file.*;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;

/** Optional PNG/JPEG incident evidence; bound compressed size and decoded dimensions. */
public final class IncidentImage {
  public static final int MAX_BYTES=5*1024*1024;
  private IncidentImage(){}
  public static byte[] read(Path file)throws IOException {
    try(InputStream in=Files.newInputStream(file)){
      byte[] data=in.readNBytes(MAX_BYTES+1);validate(data);return data;
    }
  }
  public static void validate(byte[] data){
    if(data==null)return;
    if(data.length==0||data.length>MAX_BYTES)throw new IllegalArgumentException("Image must be between 1 byte and 5 MB.");
    try(MemoryCacheImageInputStream stream=new MemoryCacheImageInputStream(new ByteArrayInputStream(data))){
      var readers=ImageIO.getImageReaders(stream);
      if(!readers.hasNext())throw new IllegalArgumentException("Choose a valid PNG or JPEG image.");
      ImageReader reader=readers.next();
      try{
        String format=reader.getFormatName();
        if(!format.equalsIgnoreCase("PNG")&&!format.equalsIgnoreCase("JPEG"))throw new IllegalArgumentException("Only PNG and JPEG images are accepted.");
        reader.setInput(stream,true,true);
        int w=reader.getWidth(0),h=reader.getHeight(0);
        if(w<1||h<1||w>4096||h>4096||(long)w*h>12_000_000)throw new IllegalArgumentException("Image must be at most 4096 px per side and 12 megapixels.");
        if(reader.read(0)==null)throw new IllegalArgumentException("Cannot decode image.");
      }finally{reader.dispose();}
    }catch(IOException ex){throw new IllegalArgumentException("Cannot read image: invalid or damaged PNG/JPEG.",ex);}
  }
}
