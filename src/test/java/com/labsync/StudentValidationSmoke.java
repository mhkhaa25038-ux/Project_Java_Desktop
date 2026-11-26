package com.labsync;
import com.labsync.service.StudentValidation;
import java.time.LocalDate;
public final class StudentValidationSmoke {
  private static final LocalDate TODAY=LocalDate.of(2026,11,25);
  private static int cases;
  private static void check(boolean valid,String code,String name,String ni,String email,String phone,String dob){
    boolean actual=true;
    try{StudentValidation.validate(code,name,ni,email,phone,dob,TODAY);}catch(IllegalArgumentException ex){actual=false;}
    if(actual!=valid)throw new AssertionError("Case failed: "+code+" "+name+" "+dob+" expected "+valid);
    cases++;
  }
  public static void main(String[] args){
    check(true,"HV26-0106","Nguyễn Mỹ Diễm","123456789012","abc@example.test","0901234567","2016-11-24");
    check(true,"hv26-0106","Trần Văn An","","","+84901234567","2000-02-29");
    check(false,"HV260106","Nguyễn A","","","","2000-01-01");
    check(false,"HV26-106","Nguyễn A","","","","2000-01-01");
    check(false,"HV26-0106","Nguyễn A1","","","","2000-01-01");
    check(false,"HV26-0106","Nguyễn A","1234","","","2000-01-01");
    check(false,"HV26-0106","Nguyễn A","","bad-email","","2000-01-01");
    check(false,"HV26-0106","Nguyễn A","","","abc1234567","2000-01-01");
    check(false,"HV26-0106","Nguyễn A","","","","2016-11-25");
    check(false,"HV26-0106","Nguyễn A","","","","2016-11-26");
    check(false,"HV26-0106","Nguyễn A","","","","2027-01-01");
    check(false,"HV26-0106","Nguyễn A","","","","");
    check(false,"HV26-0106","Nguyễn A","","","","2000-02-30");
    System.out.println("PASS: "+cases+" student validation cases");
  }
}
