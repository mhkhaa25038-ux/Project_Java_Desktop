package com.labsync.service;

import com.labsync.dao.Database;
import com.labsync.service.AuthService;
import java.sql.*;
import java.time.*;
import java.util.*;

/** Shared validated business rules for service classes. */
abstract class BusinessRules {
static Timestamp ts(String s){return Timestamp.valueOf(LocalDateTime.parse(s.replace(' ','T')));}
static java.sql.Date date(String s){return java.sql.Date.valueOf(s);}
static void validPeriod(Timestamp start,Timestamp end){Database.check(end.after(start),"End must be later than start.");}
static void training(){Database.requireRole("TRAINING_STAFF");}
static void tech(){Database.requireRole("TECHNICAL_STAFF");}
static void adminOrTraining(){Database.requireRole("ADMINISTRATOR","TRAINING_STAFF");}
static void instructor(){Database.requireRole("INSTRUCTOR");}
static void technicianOrInstructor(){Database.requireRole("INSTRUCTOR","TECHNICAL_STAFF");}
static void pos(int n,String name){Database.check(n>0,name+" must be positive.");}

  // OP1 - Student + transactional enrollment
}
