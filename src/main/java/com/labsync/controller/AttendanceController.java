package com.labsync.controller;

import com.labsync.service.*;
import java.sql.Connection;
import java.sql.Timestamp;
import java.util.*;

/** Entry point for JavaFX events; delegates validations to domain services. */
public final class AttendanceController {
  public void attendance(long sid,long student,String status,String reason) throws Exception { AttendanceService.attendance(sid,student,status,reason); }
}