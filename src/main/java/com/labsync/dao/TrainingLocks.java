package com.labsync.dao;

/** Shared reference checks for training catalog edit permissions and transactional guards. */
public final class TrainingLocks {
  private TrainingLocks(){}
  public static final String TECHNOLOGY_STATE = "CASE WHEN EXISTS(SELECT 1 FROM batches b WHERE b.technology_id=t.technology_id) THEN 'Locked: classes exist' WHEN EXISTS(SELECT 1 FROM instructor_skills k WHERE k.technology_id=t.technology_id) THEN 'Locked: instructor qualifications' ELSE 'Editable' END";
  public static final String BATCH_STATE = "CASE WHEN b.status IN ('COMPLETED','CANCELLED') THEN 'Locked: class closed' WHEN EXISTS(SELECT 1 FROM practical_sessions p WHERE p.batch_id=b.batch_id) THEN 'Locked: practical sessions' WHEN EXISTS(SELECT 1 FROM enrollments e WHERE e.batch_id=b.batch_id) THEN 'Locked: enrollment history' WHEN EXISTS(SELECT 1 FROM instructor_assignments a WHERE a.batch_id=b.batch_id) THEN 'Locked: instructor assignments' WHEN EXISTS(SELECT 1 FROM batch_weekly_schedules w WHERE w.batch_id=b.batch_id) THEN 'Locked: weekly shifts' ELSE 'Editable' END";
  public static final String WEEKLY_ADD_STATE = "CASE WHEN b.status IN ('COMPLETED','CANCELLED') THEN 'Locked: class closed' WHEN EXISTS(SELECT 1 FROM practical_sessions p WHERE p.batch_id=b.batch_id) THEN 'Locked: practical sessions' ELSE 'Editable' END";
  public static final String WEEKLY_STATE = "CASE WHEN b.status IN ('COMPLETED','CANCELLED') THEN 'Locked: class closed' WHEN EXISTS(SELECT 1 FROM practical_sessions p WHERE p.batch_id=b.batch_id) THEN 'Locked: practical sessions' WHEN EXISTS(SELECT 1 FROM enrollments e WHERE e.batch_id=b.batch_id) THEN 'Locked: enrollment history' WHEN EXISTS(SELECT 1 FROM instructor_assignments a WHERE a.batch_id=b.batch_id) THEN 'Locked: instructor assignments' ELSE 'Editable' END";
}
