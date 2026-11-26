package com.labsync.service;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Locale;

/** Shared form/service validation for student profiles. */
public final class StudentValidation {
  private StudentValidation(){}
  public static String clean(String value){return value==null?"":value.strip();}
  public static String code(String value){return clean(value).toUpperCase(Locale.ROOT);}
  public static void validate(String code,String name,String national,String email,String phone,String dob,LocalDate today){
    if(!code(code).matches("HV[0-9]{2}-[0-9]{4}")) throw new IllegalArgumentException("Student code must follow HVYY-NNNN, e.g. HV26-0106.");
    if(name.length()>150 || !name.matches("[\\p{L}\\p{M}]+(?:[ '’-][\\p{L}\\p{M}]+)*")) throw new IllegalArgumentException("Full name must contain letters (including Vietnamese), with spaces, apostrophes or hyphens.");
    if(!national.isBlank() && !national.matches("[0-9]{9}|[0-9]{12}")) throw new IllegalArgumentException("National ID must contain 9 or 12 digits.");
    if(!email.isBlank() && (email.length()>150 || !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))) throw new IllegalArgumentException("Enter a valid email address.");
    if(!phone.isBlank() && !phone.matches("(?:0[0-9]{9}|\\+84[0-9]{9})")) throw new IllegalArgumentException("Phone number must have 10 digits starting with 0, or +84 followed by 9 digits.");
    if(dob.isBlank()) throw new IllegalArgumentException("Date of birth is required.");
    {
      LocalDate date;
      try{date=LocalDate.parse(dob);}catch(DateTimeParseException e){throw new IllegalArgumentException("Invalid date of birth.");}
      if(!date.isBefore(today.minusYears(10))) throw new IllegalArgumentException("Student must be older than 10 years.");
    }
  }
}
