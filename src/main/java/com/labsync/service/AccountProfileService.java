package com.labsync.service;

import com.labsync.dao.Database;
import com.labsync.model.UserSession;
import java.sql.*;
import java.util.*;

/** Personal profile stored in MySQL rather than in local machine paths. */
public final class AccountProfileService {
  private AccountProfileService() {}
  public static final int MAX_PHOTO_BYTES = 2 * 1024 * 1024;
  public record Profile(String username, String fullName, String email, String role,
                        String phone, String biography, byte[] photo) {}

  /** Safe additive migration, preserving all existing users and business data. */
  public static void ensureTables() throws Exception {
    try(Connection c=Database.open(); Statement st=c.createStatement()) {
      st.executeUpdate("CREATE TABLE IF NOT EXISTS user_profiles ("+
          "user_id BIGINT UNSIGNED NOT NULL PRIMARY KEY,"+
          "phone VARCHAR(25) NULL, biography VARCHAR(500) NULL,"+
          "photo_data MEDIUMBLOB NULL, photo_type VARCHAR(20) NULL,"+
          "updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,"+
          "CONSTRAINT fk_profile_user FOREIGN KEY(user_id) REFERENCES user_accounts(user_id) ON DELETE CASCADE) ENGINE=InnoDB");
      st.executeUpdate("CREATE TABLE IF NOT EXISTS user_password_resets ("+
          "user_id BIGINT UNSIGNED NOT NULL PRIMARY KEY, token_hash CHAR(64) NOT NULL,"+
          "expires_at DATETIME NOT NULL, issued_by BIGINT UNSIGNED NOT NULL,"+
          "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"+
          "CONSTRAINT fk_reset_user FOREIGN KEY(user_id) REFERENCES user_accounts(user_id) ON DELETE CASCADE,"+
          "CONSTRAINT fk_reset_issuer FOREIGN KEY(issued_by) REFERENCES user_accounts(user_id) ON DELETE RESTRICT) ENGINE=InnoDB");
      st.executeUpdate("CREATE TABLE IF NOT EXISTS admin_backup_codes ("+
          "code_id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY,"+
          "user_id BIGINT UNSIGNED NOT NULL, code_hash CHAR(64) NOT NULL UNIQUE,"+
          "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,"+
          "CONSTRAINT fk_backup_user FOREIGN KEY(user_id) REFERENCES user_accounts(user_id) ON DELETE CASCADE,"+
          "INDEX idx_backup_user(user_id)) ENGINE=InnoDB");
    }
  }

  public static Profile load() throws Exception {
    requireSignedIn();
    Database.requireRole("ADMINISTRATOR", "TRAINING_STAFF", "INSTRUCTOR", "TECHNICAL_STAFF");
    try(Connection c=Database.open()) {
      Map<String,Object> m=Database.one(c,"SELECT u.username,u.full_name,u.email,r.role_code,p.phone,p.biography,p.photo_data FROM user_accounts u "+
          "JOIN roles r ON r.role_id=u.role_id LEFT JOIN user_profiles p ON p.user_id=u.user_id WHERE u.user_id=?",AuthService.uid());
      Database.check(m!=null,"Account does not exist.");
      return new Profile(Database.str(m,"username"),Database.str(m,"full_name"),Database.str(m,"email"),
          Database.str(m,"role_code"),Database.str(m,"phone"),Database.str(m,"biography"),(byte[])m.get("photo_data"));
    }
  }
  public static void save(String name,String email,String phone,String biography,byte[] photo,boolean photoChanged) throws Exception {
    requireSignedIn();
    Database.requireRole("ADMINISTRATOR", "TRAINING_STAFF", "INSTRUCTOR", "TECHNICAL_STAFF");
    String validName = name==null?"":name.trim();
    String validEmail = email==null?"":email.trim();
    String validPhone = phone==null?"":phone.trim();
    String validBio = biography==null?"":biography.trim();
    Database.check(!validName.isBlank() && validName.length() <= 150,"Full name must contain 1–150 characters.");
    Database.check(validEmail.isEmpty() || (validEmail.length()<=150 && validEmail.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")),"Invalid email format.");
    Database.check(validPhone.length()<=25 && validPhone.matches("[0-9+().\\s-]*"),"Invalid phone number.");
    Database.check(validBio.length()<=500,"Bio must be 500 characters or fewer.");
    String mime=photoChanged && photo!=null?mimeType(photo):null;
    if(photoChanged && photo!=null) Database.check(photo.length <= MAX_PHOTO_BYTES,"Image is too large (maximum 2 MB).");
    Database.tx(c->{
      Database.check(Database.run(c,"UPDATE user_accounts SET full_name=?,email=? WHERE user_id=? AND is_active=1",
          validName,validEmail.isEmpty()?null:validEmail,AuthService.uid())==1,"The account is disabled.");
      Database.run(c,"INSERT INTO user_profiles(user_id,phone,biography) VALUES(?,?,?) "+
          "ON DUPLICATE KEY UPDATE phone=VALUES(phone),biography=VALUES(biography)",AuthService.uid(),validPhone,validBio);
      if(photoChanged) Database.run(c,"UPDATE user_profiles SET photo_data=?,photo_type=? WHERE user_id=?",photo,mime,AuthService.uid());
      return null;
    });
    AuthService.refreshSessionName(validName);
  }
  public static String mimeType(byte[] bytes){
    Database.check(bytes!=null && bytes.length>=4,"Invalid image.");
    if(bytes.length>=8 && (bytes[0]&255)==137 && (bytes[1]&255)==80 && (bytes[2]&255)==78 && (bytes[3]&255)==71
       && (bytes[4]&255)==13 && (bytes[5]&255)==10 && (bytes[6]&255)==26 && (bytes[7]&255)==10)return "image/png";
    if((bytes[0]&255)==255 && (bytes[1]&255)==216 && (bytes[2]&255)==255)return "image/jpeg";
    throw new IllegalArgumentException("Only valid PNG or JPEG images are accepted.");
  }
  private static void requireSignedIn(){Database.check(AuthService.user()!=null,"Please sign in.");}
}
