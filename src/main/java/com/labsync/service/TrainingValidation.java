package com.labsync.service;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Shared catalog and weekly schedule rules, independent of JavaFX/JDBC. */
public final class TrainingValidation {
  private TrainingValidation(){}
  public static String code(String value){return value==null?"":value.strip().toUpperCase(Locale.ROOT);}
  public static String technologyCode(String value){String s=code(value);require(s.matches("[A-Z][A-Z0-9]{1,11}"),"Technology code: 2–12 letters/digits, starts with a letter, no spaces or punctuation (e.g. JAVA, DOTNET, C2).");return s;}
  public static String technologyName(String value){String s=value==null?"":value.strip();require(s.length()>=2&&s.length()<=100&&s.matches("[\\p{L}\\p{M}\\p{N} .+#&()/_-]+")&&s.matches("(?s).*\\p{L}.*"),"Technology name: 2–100 characters, including at least one letter; only letters, digits, spaces and common technology punctuation (. + # & ( ) / _ -).");return s;}
  public static String description(String value){String s=value==null?"":value.strip();require(s.length()<=500,"Description must not exceed 500 characters.");return s;}
  public static String classCode(String value,String technology,LocalDate start){String s=code(value);String prefix=technologyCode(technology)+"-"+start.format(DateTimeFormatter.ofPattern("MMyy",Locale.ROOT))+"-";require(s.startsWith(prefix)&&s.substring(prefix.length()).matches("[A-Z]"),"Class code must be "+prefix+"A (technology code, start month/year MMYY, one letter A–Z).");return s;}
  public static void dates(LocalDate start,LocalDate end){require(start!=null&&end!=null&&!end.isBefore(start),"End date must be on or after start date.");}
  public record Shift(int weekday,LocalTime start,LocalTime end){}
  public static long occurrences(LocalDate first,LocalDate last,int weekday){dates(first,last);require(weekday>=1&&weekday<=7,"Choose a weekday from Monday to Sunday.");LocalDate day=first.plusDays(Math.floorMod(weekday-first.getDayOfWeek().getValue(),7));return day.isAfter(last)?0:java.time.temporal.ChronoUnit.DAYS.between(day,last)/7+1;}
  public static void shifts(List<Shift> shifts,LocalDate first,LocalDate last){require(shifts!=null&&!shifts.isEmpty(),"Select at least one weekday.");for(int i=0;i<shifts.size();i++){Shift s=shifts.get(i);require(s!=null&&s.start()!=null&&s.end()!=null&&s.start().isBefore(s.end()),"End time must be later than start time on every selected day.");require(occurrences(first,last,s.weekday())>0,"No "+DayOfWeek.of(s.weekday())+" occurs during the class period.");for(int j=0;j<i;j++){Shift p=shifts.get(j);require(p.weekday()!=s.weekday()||!DomainChecks.overlaps(p.start(),p.end(),s.start(),s.end()),"Selected shifts overlap.");}}}
  private static void require(boolean ok,String message){if(!ok)throw new IllegalArgumentException(message);}
}
