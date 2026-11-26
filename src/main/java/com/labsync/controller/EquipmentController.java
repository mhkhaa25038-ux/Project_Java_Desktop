package com.labsync.controller;

import com.labsync.service.*;
import java.sql.Connection;
import java.sql.Timestamp;
import java.util.*;

/** Entry point for JavaFX events; delegates validations to domain services. */
public final class EquipmentController {
  public void saveComputer(Long id,String code,String cpu,int cores,double ram,double storage,String os,String status,String reason) throws Exception { ComputerService.saveComputer(new com.labsync.model.ComputerData(id,code,cpu,cores,ram,storage,os,status,reason)); }
  public String moveComputer(long computer,Long newLab,String reason) throws Exception { return ComputerService.moveComputer(computer,newLab,reason); }
  public String readiness(long sid) throws Exception { return ComputerService.readiness(sid); }
}