package com.labsync.controller;

import com.labsync.service.*;
import java.sql.Connection;
import java.sql.Timestamp;
import java.util.*;

/** Entry point for JavaFX events; delegates validations to domain services. */
public final class SchedulingController {
  public void session(long batch,String start,String end) throws Exception { SchedulingService.session(batch,start,end); }
  public void editSession(long sid,String start,String end,boolean cancel,String reason) throws Exception { SchedulingService.editSession(sid,start,end,cancel,reason); }
  public void completeSession(long sid)throws Exception { SchedulingService.completeSession(sid); }
  public String availableLabs(long sid) throws Exception { return LaboratoryService.availableLabs(sid); }
  public void allocateLab(long sid,long lab,String note) throws Exception { LaboratoryService.allocateLab(sid,lab,note); }
  public void releaseLab(long sid) throws Exception { LaboratoryService.releaseLab(sid); }
  public void saveLab(Long id,String code,String name,String location,int capacity,String status) throws Exception { LaboratoryService.saveLab(new com.labsync.model.LaboratoryData(id,code,name,location,capacity,status)); }
}