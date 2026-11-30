package com.labsync.controller;

import com.labsync.service.*;
import java.sql.Connection;
import java.sql.Timestamp;
import java.util.*;

/** Entry point for JavaFX events; delegates validations to domain services. */
public final class IncidentController {
  public void reportIncident(long computer,String code,String title,String description,String severity) throws Exception { IncidentService.reportIncident(computer,code,title,description,severity); }
  public void reportIncident(long computer,String code,String title,String description,String severity,byte[] image) throws Exception { IncidentService.reportIncident(computer,code,title,description,severity,image); }
  public void processIncident(long iid,String next,Long technician,String resolution,String action,String reason) throws Exception { IncidentService.processIncident(iid,next,technician,resolution,action,reason); }
}