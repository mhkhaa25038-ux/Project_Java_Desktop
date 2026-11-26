package com.labsync.model;
/** Form input transmitted from Controller to Service; no JDBC or UI dependency. */
public record StudentData(Long id,String code,String name,String nationalId,String email,String phone,String dateOfBirth) {}
