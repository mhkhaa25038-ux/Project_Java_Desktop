package com.labsync.controller;

import com.labsync.model.UserSession;
import com.labsync.service.AuthService;
/** GUI event bridge for authentication and account administration. */
public final class AuthController {
  public UserSession currentUser(){return AuthService.user();}
  public String role(){return AuthService.role();}
  public long userId(){return AuthService.uid();}
  public boolean login(String user,char[] password)throws Exception{return AuthService.login(user,password);}
  public boolean needsBootstrap()throws Exception{return AuthService.needsBootstrap();}
  public void bootstrap(String user,char[] password)throws Exception{AuthService.bootstrap(user,password);}
  public void logout(){AuthService.logout();}
  public void changePassword(char[] oldPw,char[] newPw)throws Exception{AuthService.changePassword(oldPw,newPw);}
  public void addUser(String user,char[] password,String name,String role)throws Exception{AuthService.addUser(user,password,name,role);}
  public void updateUser(long id,String name,String role,boolean active)throws Exception{AuthService.updateUser(id,name,role,active);}
  public String issueRecoveryCode(long id)throws Exception{return AuthService.issueRecoveryCode(id);}
}
