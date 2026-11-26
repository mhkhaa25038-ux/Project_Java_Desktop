package com.labsync.service;

import com.labsync.dao.Database;
import com.labsync.model.UserSession;

import java.sql.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.*;
import java.util.*;

/** Portable PBKDF2 authentication: no default admin account and no plaintext stored. */
public final class AuthService {

  private static UserSession current;
  public static UserSession user(){return current;}
  public static String role(){return current==null?"":current.role();}
  public static long uid(){return current==null?0:current.id();}
  public static void logout(){current=null;}
  static void refreshSessionName(String name){if(current!=null)current=new UserSession(current.id(),name,current.role(),current.username());}
  public static String hash(char[] password)throws Exception{
    Database.check(password.length>=8,"Password requires at least 8 characters.");
    byte[] salt=new byte[16];new SecureRandom().nextBytes(salt);
    int rounds=210000;
    byte[] out=derive(password,salt,rounds);
    return "pbkdf2$"+rounds+"$"+Base64.getEncoder().encodeToString(salt)+"$"+Base64.getEncoder().encodeToString(out);
  }
  public static byte[] derive(char[] pass,byte[] salt,int rounds)throws Exception{
    PBEKeySpec spec=new PBEKeySpec(pass,salt,rounds,256);
    try{return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();}finally{spec.clearPassword();}
  }
  public static boolean matches(char[] pw,String encoded)throws Exception {
    String[] a=encoded.split("\\$");if(a.length!=4||!a[0].equals("pbkdf2"))return false;
    byte[] expected=Base64.getDecoder().decode(a[3]);
    return MessageDigest.isEqual(expected,derive(pw,Base64.getDecoder().decode(a[2]),Integer.parseInt(a[1])));
  }
  public static boolean active(Object v){return v instanceof Boolean b?b:v instanceof Number n?n.intValue()!=0:Boolean.parseBoolean(String.valueOf(v));}
  /** Seed the four fixed system roles when a newly created v4 database is empty. */
  public static void ensureRoles() throws Exception {
    Database.tx(c -> {
      String[][] roles = {{"ADMINISTRATOR","Administrator"}, {"TRAINING_STAFF","Training Staff"},
                          {"INSTRUCTOR","Instructor"}, {"TECHNICAL_STAFF","Technical Staff"}};
      for(String[] r : roles) Database.run(c,
          "INSERT INTO roles(role_code,role_name) VALUES(?,?) ON DUPLICATE KEY UPDATE role_name=VALUES(role_name)", r[0], r[1]);
      return null;
    });
  }
  public static boolean needsBootstrap()throws Exception{try(Connection c=Database.open()){return Database.num(c,"SELECT COUNT(*) FROM user_accounts")==0;}}
  public static boolean login(String name,char[] password)throws Exception{
    current=null;
    if(name==null || name.isBlank() || password==null || password.length==0)return false;
    try(Connection c=Database.open()) {
      Map<String,Object> row=Database.one(c,"SELECT u.user_id,u.username,u.full_name,u.password_hash,u.is_active,r.role_code FROM user_accounts u JOIN roles r ON r.role_id=u.role_id WHERE u.username=?",name);
      if(row==null||!active(row.get("is_active"))||!matches(password,Database.str(row,"password_hash")))return false;
      current=new UserSession(Database.id(row,"user_id"),Database.str(row,"full_name"),Database.str(row,"role_code"),Database.str(row,"username"));return true;
    }
  }
  public static void bootstrap(String name,char[] password)throws Exception{
    DomainChecks.requireNonblank(name,"Admin username");
    Database.tx(c->{
      // Serialize simultaneous first-start attempts through the immutable Administrator role row.
      Database.one(c,"SELECT role_id FROM roles WHERE role_code='ADMINISTRATOR' FOR UPDATE");
      Database.check(Database.num(c,"SELECT COUNT(*) FROM user_accounts") == 0,"Bootstrap only works if no user exists.");
      long role=Database.num(c,"SELECT role_id FROM roles WHERE role_code='ADMINISTRATOR'");Database.check(role>0,"System roles missing; initialize roles first.");
      Database.insert(c,"INSERT INTO user_accounts(username,password_hash,full_name,role_id) VALUES(?,?,?,?)",name,hash(password),"LabSync Administrator",role);return null;
    });
  }
  public static void addUser(String name,char[] password,String full,String role)throws Exception{
    Database.requireRole("ADMINISTRATOR");DomainChecks.requireNonblank(name,"Username");DomainChecks.requireNonblank(full,"Full name");
    Database.tx(c->{long rid=Database.num(c,"SELECT role_id FROM roles WHERE role_code=?",role);
      Database.check(rid>0,"Unknown role");Database.insert(c,"INSERT INTO user_accounts(username,password_hash,full_name,role_id) VALUES(?,?,?,?)",name,hash(password),full,rid);return null;});
  }
  public static void updateUser(long id,String full,String role,boolean active)throws Exception{
    DomainChecks.requireNonblank(full,"Full name");
    Database.requireRole("ADMINISTRATOR");Database.check(!(id==uid()&&!active),"Cannot disable your current account.");
    Database.tx(c->{long rid=Database.num(c,"SELECT role_id FROM roles WHERE role_code=?",role);Database.check(rid>0,"Invalid role");
      if(id==uid())Database.check(role.equals("ADMINISTRATOR"),"Cannot demote your current admin account.");
      if(!role.equals("INSTRUCTOR"))Database.check(Database.num(c,"SELECT COUNT(*) FROM instructors WHERE user_id=?",id)==0,"Account linked to an instructor profile; unlink it before changing role.");
      if(!active)Database.check(Database.num(c,"SELECT COUNT(*) FROM instructors i JOIN instructor_assignments a ON a.instructor_id=i.instructor_id JOIN batches b ON b.batch_id=a.batch_id WHERE i.user_id=? AND a.ended_at IS NULL AND b.status IN ('PLANNED','OPEN','IN_PROGRESS')",id)==0,
        "This instructor account is assigned to active classes. Reassign those classes before locking it.");
      Database.run(c,"UPDATE user_accounts SET full_name=?,role_id=?,is_active=? WHERE user_id=?",full,rid,active,id);return null;});
  }
  public static String resetPassword(long target)throws Exception{
    Database.requireRole("ADMINISTRATOR");
    final String chars="ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#";
    SecureRandom random=new SecureRandom();StringBuilder newPassword=new StringBuilder();
    for(int i=0;i<14;i++)newPassword.append(chars.charAt(random.nextInt(chars.length())));
    Database.tx(c->{Database.check(Database.num(c,"SELECT COUNT(*) FROM user_accounts WHERE user_id=?",target)>0,"User not found.");
      Database.run(c,"UPDATE user_accounts SET password_hash=? WHERE user_id=?",hash(newPassword.toString().toCharArray()),target);
      // A previously issued recovery code must not undo an administrator password reset.
      Database.run(c,"DELETE FROM user_password_resets WHERE user_id=?",target);
      return null;});
    return newPassword.toString();
  }
  public static void changePassword(char[] oldPw,char[] newPw)throws Exception{
    Database.check(current!=null,"You must sign in before changing your password.");
    Database.requireRole("ADMINISTRATOR","TRAINING_STAFF","INSTRUCTOR","TECHNICAL_STAFF");
    Database.tx(c->{Map<String,Object> m=Database.one(c,"SELECT password_hash FROM user_accounts WHERE user_id=? FOR UPDATE",uid());
      Database.check(matches(oldPw,Database.str(m,"password_hash")),"Current password incorrect.");
      Database.run(c,"UPDATE user_accounts SET password_hash=? WHERE user_id=?",hash(newPw),uid());
      // A successful password change revokes unused administrator-issued recovery codes.
      Database.run(c,"DELETE FROM user_password_resets WHERE user_id=?",uid());
      return null;});
  }
  /** An authenticated Administrator can issue a code to ANY active LabSync account,
   * including other administrators and accounts in all three staff roles.
   * This LS- code is separate from the administrator-only LSB- emergency codes.
   * Only its SHA-256 digest is stored in the database. */
  public static String issueRecoveryCode(long target) throws Exception {
    Database.requireRole("ADMINISTRATOR");
    byte[] random=new byte[24];new SecureRandom().nextBytes(random);
    String code="LS-"+Base64.getUrlEncoder().withoutPadding().encodeToString(random);
    String digest=sha256(code);
    Database.tx(c->{
      Map<String,Object> account=Database.one(c,"SELECT user_id,is_active FROM user_accounts WHERE user_id=? FOR UPDATE",target);
      Database.check(account!=null && active(account.get("is_active")),"No active account found.");
      Database.run(c,"INSERT INTO user_password_resets(user_id,token_hash,expires_at,issued_by) VALUES(?,?,DATE_ADD(NOW(),INTERVAL 30 MINUTE),?) "+
          "ON DUPLICATE KEY UPDATE token_hash=VALUES(token_hash),expires_at=VALUES(expires_at),issued_by=VALUES(issued_by),created_at=CURRENT_TIMESTAMP",
          target,digest,uid());
      return null;
    });
    return code;
  }

  /** Issue five printable, high-entropy one-use backup codes for the currently authenticated admin.
   * Reauthentication is required; regenerating invalidates ALL old unused codes. */
  public static List<String> generateAdminBackupCodes(char[] currentPassword) throws Exception {
    Database.requireRole("ADMINISTRATOR");
    Database.check(currentPassword!=null && currentPassword.length>0,"Enter your current password to confirm.");
    SecureRandom random=new SecureRandom();
    List<String> codes=new ArrayList<>();
    for(int i=0;i<5;i++){
      byte[] secret=new byte[24];random.nextBytes(secret);
      codes.add("LSB-"+Base64.getUrlEncoder().withoutPadding().encodeToString(secret));
      Arrays.fill(secret,(byte)0);
    }
    Database.tx(c->{
      Map<String,Object> account=Database.one(c,
        "SELECT password_hash FROM user_accounts WHERE user_id=? AND is_active=1 FOR UPDATE",uid());
      Database.check(account!=null && matches(currentPassword,Database.str(account,"password_hash")),
        "Current password is incorrect.");
      Database.run(c,"DELETE FROM admin_backup_codes WHERE user_id=?",uid());
      for(String code:codes)Database.run(c,
        "INSERT INTO admin_backup_codes(user_id,code_hash) VALUES(?,?)",uid(),sha256(code));
      return null;
    });
    return List.copyOf(codes);
  }
  /** Existing admins can check whether recovery was configured without exposing secret codes. */
  public static int unusedAdminBackupCodes() throws Exception {
    Database.requireRole("ADMINISTRATOR");
    try(Connection c=Database.open()){
      return (int)Database.num(c,"SELECT COUNT(*) FROM admin_backup_codes WHERE user_id=?",uid());
    }
  }

  /** Recovery requires a code from an authenticated administrator, not just the username. */
  public static void recoverPassword(String username, String code, char[] newPassword) throws Exception {
    Database.check(newPassword!=null && newPassword.length>=8,"New password must contain at least 8 characters.");
    Database.check(username!=null && !username.isBlank() && code!=null && !code.isBlank() && code.length()<=160,
        "Enter username and recovery code.");
    final String digest=sha256(code.trim());
    Database.tx(c->{
      Map<String,Object> account=Database.one(c,
        "SELECT u.user_id,u.is_active,r.role_code FROM user_accounts u " +
        "JOIN roles r ON r.role_id=u.role_id WHERE u.username=? FOR UPDATE", username.trim());
      String denied="Invalid or expired account recovery code.";
      Database.check(account!=null && active(account.get("is_active")),denied);
      long id=Database.id(account,"user_id");
      if(code.trim().startsWith("LSB-")){
        Database.check("ADMINISTRATOR".equals(Database.str(account,"role_code")),denied);
        Map<String,Object> backup=Database.one(c,
          "SELECT code_id FROM admin_backup_codes WHERE user_id=? AND code_hash=? FOR UPDATE",id,digest);
        Database.check(backup!=null,denied);
        Database.run(c,"UPDATE user_accounts SET password_hash=? WHERE user_id=?",hash(newPassword),id);
        Database.run(c,"DELETE FROM admin_backup_codes WHERE code_id=?",Database.id(backup,"code_id"));
        Database.run(c,"DELETE FROM user_password_resets WHERE user_id=?",id);
      }else{
        Map<String,Object> reset=Database.one(c,
          "SELECT token_hash,(expires_at > NOW()) AS valid_time FROM user_password_resets WHERE user_id=? FOR UPDATE",id);
        boolean valid=reset!=null && active(reset.get("valid_time")) &&
          MessageDigest.isEqual(digest.getBytes(StandardCharsets.US_ASCII),
              Database.str(reset,"token_hash").getBytes(StandardCharsets.US_ASCII));
        Database.check(valid,denied);
        Database.run(c,"UPDATE user_accounts SET password_hash=? WHERE user_id=?",hash(newPassword),id);
        Database.run(c,"DELETE FROM user_password_resets WHERE user_id=?",id);
      }
      return null;
    });
  }
  private static String sha256(String s) throws Exception {
    return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
  }

}
