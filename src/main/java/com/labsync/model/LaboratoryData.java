package com.labsync.model;
/** Form input transmitted from Controller to Service; no JDBC or UI dependency. */
public record LaboratoryData(Long id,String code,String name,String location,int capacity,String status) {}
