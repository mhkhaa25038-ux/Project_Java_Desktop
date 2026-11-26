package com.labsync.model;
/** Form input transmitted from Controller to Service; no JDBC or UI dependency. */
public record BatchData(Long id,String code,long technologyId,String track,String startDate,String endDate,int capacity,String status) {}
