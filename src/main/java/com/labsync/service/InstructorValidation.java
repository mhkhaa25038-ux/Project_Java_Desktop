package com.labsync.service;

import java.util.Locale;

/** Canonical instructor identifiers and contact details. */
public final class InstructorValidation {
  private InstructorValidation(){}
  public static String clean(String s){return s==null?"":s.strip();}
  public static String code(String s){return clean(s).toUpperCase(Locale.ROOT);}
  public static String phone(String s){s=clean(s);return s.startsWith("+84")?"0"+s.substring(3):s;}
  public static void validate(String code,String name,String email,String phone,String status){
    if(!code(code).matches("INS-[A-Z][A-Z0-9]{1,11}-[0-9]{2}"))throw new IllegalArgumentException("Instructor code must follow INS-TECH-NN, e.g. INS-JAVA-01 (two hyphens, two final digits).");
    if(name.length()<2||name.length()>150||!name.matches("[\\p{L}\\p{M}]+(?:[ '’-][\\p{L}\\p{M}]+)*"))throw new IllegalArgumentException("Full name must contain letters (including Vietnamese), spaces, apostrophes or hyphens; 2–150 characters.");
    if(!email.isBlank()&&(email.length()>150||!email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")))throw new IllegalArgumentException("Enter a valid email address (max 150 characters).");
    if(!phone.isBlank()&&!phone.matches("0[0-9]{9}|\\+84[0-9]{9}"))throw new IllegalArgumentException("Phone must contain 10 digits starting with 0, or +84 followed by 9 digits.");
    if(!"ACTIVE".equals(status)&&!"INACTIVE".equals(status))throw new IllegalArgumentException("Invalid instructor status.");
  }
}
