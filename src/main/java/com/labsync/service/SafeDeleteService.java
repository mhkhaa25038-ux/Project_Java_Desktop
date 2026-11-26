package com.labsync.service;

import com.labsync.dao.Database;
import java.util.List;

/** Explicit, restrict-only deletion of unused catalog records.
 *  Referenced records must be cancelled/deactivated instead of deleting their history.
 *  MySQL foreign keys remain the final safety net against concurrent inserts.
 */
public final class SafeDeleteService {
  private SafeDeleteService(){}
  private record Reference(String table,String condition,String description){}
  private record Policy(String table,String key,String role,List<Reference> references){}
  private static Reference ref(String table,String condition,String name){return new Reference(table,condition,name);}
  private static final java.util.Map<String,Policy> POLICIES=java.util.Map.of(
    "student",new Policy("students","student_id","TRAINING_STAFF",List.of(
      ref("enrollments","student_id=?","enrollment"),ref("attendance","student_id=?","attendance"))),
    "technology",new Policy("training_technologies","technology_id","TRAINING_STAFF",List.of(
      ref("batches","technology_id=?","training classes"),ref("instructor_skills","technology_id=?","instructor qualifications"))),
    "batch",new Policy("batches","batch_id","TRAINING_STAFF",List.of(
      ref("enrollments","batch_id=?","enrollment"),ref("batch_weekly_schedules","batch_id=?","weekly shifts"),
      ref("instructor_assignments","batch_id=?","instructor assignments"),ref("practical_sessions","batch_id=?","practical sessions"))),
    "instructor",new Policy("instructors","instructor_id","TRAINING_STAFF",List.of(
      ref("instructor_skills","instructor_id=?","qualifications"),ref("instructor_assignments","instructor_id=?","assignments"),
      ref("practical_sessions","instructor_id=?","sessions"),
      ref("schedule_change_history","old_instructor_id=? OR new_instructor_id=?","change history"))),
    "lab",new Policy("laboratories","lab_id","TRAINING_STAFF",List.of(
      ref("lab_allocations","lab_id=?","room assignments"),ref("computers","lab_id=?","computers"),
      ref("computer_room_history","old_lab_id=? OR new_lab_id=?","computer movement history"))),
    "computer",new Policy("computers","computer_id","TECHNICAL_STAFF",List.of(
      ref("computer_room_history","computer_id=?","placement history"),ref("incident_tickets","computer_id=?","incidents")))
  );
  public static void deleteUnused(String kind,long id) throws Exception {
    Policy policy=POLICIES.get(kind);
    Database.check(policy!=null,"Unsupported record type for deletion.");
    Database.requireRole(policy.role());
    Database.tx(c->{
      String key=policy.key();
      Database.check(Database.one(c,"SELECT "+key+" FROM "+policy.table()+" WHERE "+key+"=? FOR UPDATE",id)!=null,
          "Record does not exist or has already been deleted.");
      if("batch".equals(kind))Database.check(Database.num(c,"SELECT COUNT(*) FROM batches WHERE batch_id=? AND status IN ('COMPLETED','CANCELLED')",id)==0,"Closed classes cannot be deleted.");
      for(Reference reference:policy.references()){
        boolean doubleKey=reference.condition().chars().filter(ch->ch=='?').count()==2;
        long n=doubleKey
          ?Database.num(c,"SELECT COUNT(*) FROM "+reference.table()+" WHERE "+reference.condition(),id,id)
          :Database.num(c,"SELECT COUNT(*) FROM "+reference.table()+" WHERE "+reference.condition(),id);
        Database.check(n==0,"Cannot delete: there are "+n+" related "+reference.description()+" records. " +
          "Cancel or deactivate instead of deleting to preserve history.");
      }
      if("computer".equals(kind)){
        Database.check(Database.one(c,"SELECT lab_id FROM computers WHERE computer_id=?",id).get("lab_id")==null,
          "Remove computers from the lab before deletion so capacity requirements can be checked.");
        var history=Database.rows(c,"SELECT history_id,old_configuration,change_reason FROM computer_configuration_history WHERE computer_id=? FOR UPDATE",id);
        Database.check(history.size()<=1,"Cannot delete: this computer has specification change history. Preserve the record for auditing.");
        if(!history.isEmpty()){
          var first=history.get(0);
          Database.check(first.get("old_configuration")==null && "Computer registered".equals(Database.str(first,"change_reason")),
            "Cannot delete: this computer has specification changes that must be retained in history.");
          Database.run(c,"DELETE FROM computer_configuration_history WHERE history_id=?",first.get("history_id"));
        }
      }
      Database.check(Database.run(c,"DELETE FROM "+policy.table()+" WHERE "+key+"=?",id)==1,
        "This record cannot be deleted.");
      return null;
    });
  }
}
