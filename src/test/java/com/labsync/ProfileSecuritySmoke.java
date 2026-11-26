package com.labsync;
import com.labsync.service.AccountProfileService;
import com.labsync.service.AuthService;
import java.util.Arrays;
public class ProfileSecuritySmoke {
  public static void main(String[] args) throws Exception {
    byte[] png={(byte)137,80,78,71,13,10,26,10};
    byte[] jpeg={(byte)255,(byte)216,(byte)255,0};
    if(!AccountProfileService.mimeType(png).equals("image/png"))throw new AssertionError("PNG magic");
    if(!AccountProfileService.mimeType(jpeg).equals("image/jpeg"))throw new AssertionError("JPEG magic");
    try{AccountProfileService.mimeType(new byte[]{1,2,3,4});throw new AssertionError("invalid image allowed");}
    catch(IllegalArgumentException expected){}
    char[] password="Example@Strong2026".toCharArray();
    String hash=AuthService.hash(password);
    if(!AuthService.matches(password,hash)||AuthService.matches("invalid-password".toCharArray(),hash))throw new AssertionError("password hash");
    Arrays.fill(password,'\0');
    System.out.println("PASS profile security smoke (4 checks)");
  }
}
