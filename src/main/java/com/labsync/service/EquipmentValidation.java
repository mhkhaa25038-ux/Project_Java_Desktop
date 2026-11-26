package com.labsync.service;
import java.util.Locale;
public final class EquipmentValidation {
 private EquipmentValidation(){}
 public static String code(String v){String s=v==null?"":v.strip().toUpperCase(Locale.ROOT); if(!s.matches("PM-(?!000)[0-9]{3}-(?!00)[0-9]{2}"))throw new IllegalArgumentException("Computer code must be PM-NNN-NN (e.g. PM-202-01), room 001–999, machine 01–99.");return s;}
 public static String text(String v,String name,int min,int max){String s=v==null?"":v.strip();if(s.length()<min||s.length()>max||s.chars().anyMatch(Character::isISOControl))throw new IllegalArgumentException(name+" must contain "+min+"–"+max+" characters, without control characters.");return s;}
 public static void specs(String cpu,int cores,double ram,double disk,String os){text(cpu,"CPU model",2,120);text(os,"Operating system",2,100);if(!cpu.codePoints().anyMatch(Character::isLetter)||!os.codePoints().anyMatch(Character::isLetter))throw new IllegalArgumentException("CPU model and operating system must contain letters.");if(cores<1||cores>65535||!Double.isFinite(ram)||ram<=0||ram>999999.99||!Double.isFinite(disk)||disk<=0||disk>99999999.99||java.math.BigDecimal.valueOf(ram).stripTrailingZeros().scale()>2||java.math.BigDecimal.valueOf(disk).stripTrailingZeros().scale()>2)throw new IllegalArgumentException("Enter positive CPU cores, RAM and disk within supported limits (maximum two decimal places).");}
 public static String ticket(String v){String s=v==null?"":v.strip().toUpperCase(Locale.ROOT);if(!s.matches("SC-[0-9]{4}-(?!0000)[0-9]{4}"))throw new IllegalArgumentException("Ticket code must be SC-YYYY-NNNN (e.g. SC-2026-0005).");return s;}
 public static void incident(String title,String details){text(title,"Title",3,180);String d=details==null?"":details.strip();if(d.length()<5||d.length()>1800)throw new IllegalArgumentException("Description must contain 5–1800 characters.");}
}
