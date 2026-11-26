package com.labsync;
import com.labsync.service.EquipmentValidation;
public final class EquipmentValidationSmoke {
 static int n;
 static void ok(Runnable f){f.run();n++;}
 static void reject(Runnable f){try{f.run();}catch(IllegalArgumentException e){n++;return;}throw new AssertionError("Expected rejection");}
 public static void main(String[] args){
  ok(()->{if(!EquipmentValidation.code("pm-202-01").equals("PM-202-01"))throw new AssertionError();});
  ok(()->EquipmentValidation.code("PM-999-99"));
  for(String s:new String[]{"PM20201","PM-000-01","PM-202-00","PM-22-01","PM-202-1","LAB-202-01","PM-202-AB","PM-202-100"})reject(()->EquipmentValidation.code(s));
  ok(()->EquipmentValidation.specs("Intel Core i5-12400",6,8,256,"Windows 11"));
  reject(()->EquipmentValidation.specs("123",4,8,256,"Windows"));
  reject(()->EquipmentValidation.specs("Intel",0,8,256,"Windows"));
  reject(()->EquipmentValidation.specs("Intel",4,0,256,"Windows"));
  reject(()->EquipmentValidation.specs("Intel",4,8,Double.NaN,"Windows"));
  reject(()->EquipmentValidation.specs("Intel",4,8.123,256,"Windows"));
  reject(()->EquipmentValidation.specs("Intel",4,8,256,""));
  ok(()->EquipmentValidation.ticket("SC-2026-0005"));
  for(String s:new String[]{"SC-2026-0000","INC-12345","SC20260001","SC-26-0001","SC-2026-ABCD"})reject(()->EquipmentValidation.ticket(s));
  ok(()->EquipmentValidation.incident("Lỗi bàn phím","Không nhận phím Enter"));
  reject(()->EquipmentValidation.incident("a","Invalid description"));
  reject(()->EquipmentValidation.incident("Keyboard fault",""));
  reject(()->EquipmentValidation.text(" ","Reason",3,255));
  System.out.println("Equipment validation PASS: "+n);
 }
}
