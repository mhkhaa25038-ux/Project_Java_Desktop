package com.labsync.controller;

import com.labsync.service.*;
import java.sql.Connection;
import java.sql.Timestamp;
import java.util.*;

/** Entry point for JavaFX events; delegates validations to domain services. */
public final class TrainingController {
  public void saveStudent(Long id,String code,String name,String national,String email,String phone,String dob) throws Exception { StudentService.saveStudent(new com.labsync.model.StudentData(id,code,name,national,email,phone,dob)); }
  public void enroll(long student,long batch) throws Exception { StudentService.enroll(student,batch); }
  public void cancelEnrollment(long enrollment) throws Exception { StudentService.cancelEnrollment(enrollment); }
  public void saveTechnology(Long id,String code,String name,String description,boolean active) throws Exception { BatchService.saveTechnology(id,code,name,description,active); }
  public void saveBatch(Long id,String code,long technology,String track,String start,String end,int capacity,String status) throws Exception { BatchService.saveBatch(new com.labsync.model.BatchData(id,code,technology,track,start,end,capacity,status)); }
  public void removeWeekly(long shift) throws Exception { BatchService.removeWeekly(shift); }
  public void addWeekly(long batch,int weekday,String start,String end) throws Exception { BatchService.addWeekly(batch,weekday,start,end); }
  public void updateWeekly(long shift,int weekday,String start,String end) throws Exception { BatchService.updateWeekly(shift,weekday,start,end); }
  public void saveInstructor(Long id,String code,String name,String email,String phone,String status,Long account) throws Exception { InstructorService.saveInstructor(id,code,name,email,phone,status,account); }
  public void removeSkill(long instructor,long tech) throws Exception { InstructorService.removeSkill(instructor,tech); }
  public void replaceSkill(long instructor,long oldTechnology,long newTechnology)throws Exception { InstructorService.replaceSkill(instructor,oldTechnology,newTechnology); }
  public void addSkill(long instructor,long tech) throws Exception { InstructorService.addSkill(instructor,tech); }
  public void assignInstructor(long batch,long instructor) throws Exception { InstructorService.assignInstructor(batch,instructor); }
}