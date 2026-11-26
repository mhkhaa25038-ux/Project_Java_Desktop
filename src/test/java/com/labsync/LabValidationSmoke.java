package com.labsync;
import com.labsync.service.LabValidation;
public final class LabValidationSmoke {
 static void ok(boolean b){if(!b)throw new AssertionError();}
 static void reject(Runnable r){try{r.run();}catch(IllegalArgumentException ex){return;}throw new AssertionError("Expected rejection");}
 public static void main(String[] args){
  ok(LabValidation.code("pm-202").equals("PM-202"));ok(LabValidation.code("PM-001").equals("PM-001"));
  for(String v:new String[]{"PM-000","PM202","PM-20","PM-2020","LAB-202","PM-ABC","PM-2 2"})reject(()->LabValidation.code(v));
  ok(LabValidation.name("Phòng thực hành 202").equals("Phòng thực hành 202"));ok(LabValidation.location("Tầng 2, khu A").equals("Tầng 2, khu A"));
  reject(()->LabValidation.name("123"));reject(()->LabValidation.location(""));reject(()->LabValidation.name("Room @!"));
  LabValidation.capacity(20);reject(()->LabValidation.capacity(0));reject(()->LabValidation.capacity(-1));
  ok(LabValidation.note("test").equals("test"));reject(()->LabValidation.note("x".repeat(501)));
  System.out.println("PASS - 19 lab validation assertions (offline).");
 }
}
