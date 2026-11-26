package com.labsync;
import com.labsync.service.InstructorValidation;
public class InstructorValidationSmoke {
  static int n;
  static void good(String c,String name,String email,String phone,String status){InstructorValidation.validate(c,name,email,phone,status);n++;}
  static void bad(String c,String name,String email,String phone,String status){try{InstructorValidation.validate(c,name,email,phone,status);}catch(IllegalArgumentException e){n++;return;}throw new AssertionError("Accepted invalid value: "+c+" / "+name+" / "+email+" / "+phone+" / "+status);}
  public static void main(String[] args){
    good("INS-JAVA-01","Nguyễn Minh Anh","gv@example.test","0912345678","ACTIVE");
    good("ins-dotnet-02","Trần Phương Lan","","+84912345678","INACTIVE");
    good("INS-HTML5-03","Lê Quốc Bảo","","","ACTIVE");
    bad("INSJAVA01","Nguyễn Văn A","","","ACTIVE");
    bad("INS-JAVA-001","Nguyễn Văn A","","","ACTIVE");
    bad("GV-JAVA-01","Nguyễn Văn A","","","ACTIVE");
    bad("INS-5JAVA-01","Nguyễn Văn A","","","ACTIVE");
    bad("INS-C#-01","Nguyễn Văn A","","","ACTIVE");
    bad("INS-JAVA-AB","Nguyễn Văn A","","","ACTIVE");
    bad("INS-JAVA-01","Nguyễn 123","","","ACTIVE");
    bad("INS-JAVA-01","","","","ACTIVE");
    bad("INS-JAVA-01","Nguyễn Văn A","wrong@","","ACTIVE");
    bad("INS-JAVA-01","Nguyễn Văn A","","09123","ACTIVE");
    bad("INS-JAVA-01","Nguyễn Văn A","","+840912345678","ACTIVE");
    bad("INS-JAVA-01","Nguyễn Văn A","","","OTHER");
    if(!InstructorValidation.phone("+84912345678").equals("0912345678"))throw new AssertionError("Phone normalization");n++;
    if(!InstructorValidation.code(" ins-java-01 ").equals("INS-JAVA-01"))throw new AssertionError("Code normalization");n++;
    System.out.println("Instructor validation: "+n+" cases passed");
  }
}
