package com.labsync;
import com.labsync.service.TrainingValidation;
import com.labsync.service.TrainingValidation.Shift;
import java.time.*;
import java.util.*;
public final class TrainingValidationSmoke {
 private static int count=0;
 private static void check(boolean b){if(!b)throw new AssertionError("Failed case "+(count+1));count++;}
 private static void reject(Runnable r){try{r.run();throw new AssertionError("Expected rejection case "+(count+1));}catch(IllegalArgumentException e){count++;}}
 public static void main(String[] args){
  var start=LocalDate.of(2026,11,23);var end=LocalDate.of(2026,12,20);var a=LocalTime.of(7,0);var b=LocalTime.of(10,0);
  check(TrainingValidation.technologyCode("java").equals("JAVA"));check(TrainingValidation.technologyCode("C2").equals("C2"));reject(()->TrainingValidation.technologyCode("1JAVA"));reject(()->TrainingValidation.technologyCode("C#"));reject(()->TrainingValidation.technologyCode("J"));reject(()->TrainingValidation.technologyCode("JAVA 2"));reject(()->TrainingValidation.technologyCode("ABCDEFGHIJKLM"));
  check(TrainingValidation.technologyName("Lập trình C# và .NET").equals("Lập trình C# và .NET"));reject(()->TrainingValidation.technologyName("123"));reject(()->TrainingValidation.technologyName("???"));reject(()->TrainingValidation.description("x".repeat(501)));
  check(TrainingValidation.classCode("java-1126-d","JAVA",start).equals("JAVA-1126-D"));reject(()->TrainingValidation.classCode("DOTNET-1126-D","JAVA",start));reject(()->TrainingValidation.classCode("JAVA-1226-D","JAVA",start));reject(()->TrainingValidation.classCode("JAVA1126D","JAVA",start));reject(()->TrainingValidation.classCode("JAVA-1126-01","JAVA",start));reject(()->TrainingValidation.dates(end,start));
  var days=List.of(new Shift(1,a,b),new Shift(3,a,b),new Shift(4,a,b),new Shift(5,a,b));TrainingValidation.shifts(days,start,end);check(days.stream().mapToLong(s->TrainingValidation.occurrences(start,end,s.weekday())).sum()==16);
  reject(()->TrainingValidation.shifts(List.of(),start,end));reject(()->TrainingValidation.shifts(List.of(new Shift(1,b,a)),start,end));reject(()->TrainingValidation.shifts(List.of(new Shift(1,a,a)),start,end));reject(()->TrainingValidation.shifts(List.of(new Shift(2,a,b)),start,start));reject(()->TrainingValidation.shifts(List.of(new Shift(1,a,b),new Shift(1,a,b)),start,end));TrainingValidation.shifts(List.of(new Shift(1,a,b),new Shift(1,b,LocalTime.NOON)),start,end);check(true);
  System.out.println("PASS: "+count+" training validation cases");
 }
}
