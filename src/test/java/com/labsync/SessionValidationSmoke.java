package com.labsync;
import com.labsync.service.DomainChecks;
import java.time.*;
public final class SessionValidationSmoke {
  static void ok(boolean condition,String name){if(!condition)throw new AssertionError(name);}
  public static void main(String[] args){
    LocalDateTime now=LocalDateTime.of(2030,1,1,8,0),future=now.plusHours(1);
    ok(DomainChecks.sessionEditBlock("SCHEDULED",future,now,0,0).isEmpty(),"future unused session editable");
    ok(DomainChecks.sessionEditBlock("SCHEDULED",now,now,0,0).contains("started"),"starts now locked");
    ok(DomainChecks.sessionEditBlock("SCHEDULED",now.minusMinutes(1),now,0,0).contains("started"),"past locked");
    ok(DomainChecks.sessionEditBlock("SCHEDULED",future,now,1,0).contains("attendance"),"attendance locked");
    ok(DomainChecks.sessionEditBlock("SCHEDULED",future,now,0,1).contains("allocation"),"room history locked");
    ok(!DomainChecks.sessionEditBlock("COMPLETED",future,now,0,0).isEmpty(),"completed locked");
    ok(!DomainChecks.sessionEditBlock("CANCELLED",future,now,0,0).isEmpty(),"cancelled locked");
    ok(!DomainChecks.overlaps(now,future,future,future.plusHours(1)),"adjacent sessions allowed");
    ok(DomainChecks.overlaps(now,future,now.plusMinutes(30),future.plusHours(1)),"overlap detected");
    System.out.println("PASS - 9 session lock / overlap assertions (offline).");
  }
}
