package com.labsync;

import com.labsync.dao.TableQueries;
import com.labsync.service.AuthService;
import com.labsync.service.BatchService;
import com.labsync.service.DomainChecks;
import com.labsync.service.CsvSecurity;
import java.time.*;
import java.util.*;

/** Offline domain smoke test. Requires only the JDK; no database or JavaFX environment. */
public final class BusinessRulesSmoke {
  private static void ok(boolean b,String desc){if(!b)throw new AssertionError(desc);}
  private static void rejected(Runnable work,String desc){
    try {work.run();throw new AssertionError("Expected rejection: "+desc);} catch(IllegalArgumentException ok) {}
  }
  public static void main(String[] args)throws Exception {
    ok(BatchService.allowedTransition("PLANNED","OPEN"),"planned->open");
    ok(BatchService.allowedTransition("OPEN","IN_PROGRESS"),"open->in progress");
    ok(BatchService.allowedTransition("IN_PROGRESS","COMPLETED"),"in progress->completed");
    ok(!BatchService.allowedTransition("COMPLETED","PLANNED"),"closed class cannot reopen");
    char[] a="ExamplePassword!123".toCharArray();char[] b="WrongPassword!123".toCharArray();
    String digest=AuthService.hash(a);
    ok(digest.startsWith("pbkdf2$"),"hash format");
    ok(!digest.contains("ExamplePassword"),"no plaintext");
    ok(AuthService.matches(a,digest),"hash verification");
    ok(!AuthService.matches(b,digest),"incorrect password rejected");
    for(String title:List.of("Students / OP1","Enrollments / OP1","Batches / OP2","Instructors / OP3",
      "Practical Sessions / OP4","Lab Allocations / OP5","Laboratories / OP6","Computers / OP7",
      "Computer Placement / OP8","Incidents / OP9","User Accounts / OP10", "My Attendance",
      "Technologies"))
      ok(TableQueries.get(title).startsWith("SELECT"),"Query present: "+title);
    ok(TableQueries.reports().length==6,"report definitions");
    var start=LocalDateTime.of(2030,5,7,9,0);
    var end=LocalDateTime.of(2030,5,7,10,0);
    ok(DomainChecks.overlaps(start,end,start.plusMinutes(30),end.plusMinutes(30)),"Overlapping class sessions");
    ok(!DomainChecks.overlaps(start,end,end,end.plusHours(1)),"Adjacent sessions must not conflict");
    ok(DomainChecks.overlaps(LocalTime.of(9,0),LocalTime.of(11,0),LocalTime.of(10,30),LocalTime.of(12,0)),"Overlapping weekly shifts");
    ok(!DomainChecks.overlaps(LocalTime.of(9,0),LocalTime.of(11,0),LocalTime.of(11,0),LocalTime.of(12,0)),"Adjacent weekly shifts");
    DomainChecks.requireSessionWindow(start,end,LocalDate.of(2030,5,1),LocalDate.of(2030,5,31));
    rejected(()->DomainChecks.requireSessionWindow(start,end.plusDays(1),LocalDate.of(2030,5,1),LocalDate.of(2030,5,31)),"Overnight sessions");
    rejected(()->DomainChecks.requireSessionWindow(start,end,LocalDate.of(2030,5,8),LocalDate.of(2030,5,31)),"Outside batch dates");
    DomainChecks.requireAttendanceWindow(start,start.plusMinutes(1),"PRESENT");
    rejected(()->DomainChecks.requireAttendanceWindow(start,start.minusMinutes(1),"PRESENT"),"Attendance before class");
    rejected(()->DomainChecks.requireAttendanceWindow(start,start.plusMinutes(1),"UNKNOWN"),"Invalid attendance status");
    DomainChecks.requireCapacity(20,20);
    rejected(()->DomainChecks.requireCapacity(19,20),"Room/class below enrolled students");
    rejected(()->DomainChecks.requireChoice("track","OTHER","FAST_TRACK","NORMAL_TRACK","SLOW_TRACK"),"Invalid track");
    ok(CsvSecurity.escapeCell("=cmd").equals("\"'=cmd\""),"CSV formula injection blocked");
    ok(CsvSecurity.escapeCell("Hello \"lab\"").equals("\"Hello \"\"lab\"\"\""),"CSV quoting escaped");
    System.out.println("PASS - 21+ domain/security assertions: states, hashing, overlaps, attendance, capacity, CSV and registered queries.");
  }
}
