package com.labsync.model;
/** Form input transmitted from Controller to Service; no JDBC or UI dependency. */
public record ComputerData(Long id,String code,String cpuModel,int cpuCores,double ramGb,double storageGb,String operatingSystem,String status,String reason) {}
