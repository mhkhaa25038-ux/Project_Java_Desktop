package com.labsync.service;

import java.util.Locale;

/** Stable room identifiers compatible with the existing PM-202 / PM-301 catalog. */
public final class LabValidation {
  private LabValidation(){}
  public static String code(String value){String s=value==null?"":value.strip().toUpperCase(Locale.ROOT);require(s.matches("PM-[0-9]{3}")&&!s.equals("PM-000"),"Lab code must be PM- followed by exactly 3 digits (001–999), e.g. PM-202.");return s;}
  public static String name(String value){return text(value,2,100,"Lab name");}
  public static String location(String value){return text(value,2,200,"Lab location");}
  private static String text(String value,int min,int max,String field){String s=value==null?"":value.strip();require(s.length()>=min&&s.length()<=max&&s.matches("[\\p{L}\\p{M}\\p{N} .,/()_-]+")&&s.matches("(?s).*\\p{L}.*"),field+": "+min+"–"+max+" characters; must contain a letter. Use letters, digits, spaces and ordinary location punctuation.");return s;}
  public static void capacity(int n){require(n>0,"Capacity must be a positive whole number.");}
  public static String note(String value){String s=value==null?"":value.strip();require(s.length()<=500,"Notes must not exceed 500 characters.");return s;}
  private static void require(boolean b,String message){if(!b)throw new IllegalArgumentException(message);}
}
