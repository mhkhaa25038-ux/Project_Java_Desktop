package com.labsync;

import com.labsync.service.AttendanceReviewService;

/** Run with java -ea com.labsync.AttendancePermissionSmoke (no database required). */
public final class AttendancePermissionSmoke {
  private AttendancePermissionSmoke(){}
  public static void main(String[] args) {
    check(AttendanceReviewService.canReview("ADMINISTRATOR"),"Admin may review attendance");
    check(AttendanceReviewService.canReview("TRAINING_STAFF"),"Training may review attendance");
    check(AttendanceReviewService.canReview("INSTRUCTOR"),"Instructor may review attendance");
    check(!AttendanceReviewService.canReview("TECHNICAL_STAFF"),"Technical cannot review attendance");
    check(!AttendanceReviewService.canReview(""),"Anonymous cannot review attendance");
    check(AttendanceReviewService.canEdit("INSTRUCTOR"),"Instructor can record attendance");
    for(String role:new String[]{"ADMINISTRATOR","TRAINING_STAFF","TECHNICAL_STAFF",""})
      check(!AttendanceReviewService.canEdit(role),"Role cannot edit attendance: "+role);
    System.out.println("PASS: 9 permission checks for attendance roles.");
  }
  private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
}
