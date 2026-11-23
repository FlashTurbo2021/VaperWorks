package com.createfly.vaporworks;
import java.util.Locale;
import java.util.regex.Pattern;
/** Parse the same game/realtime units that the navigator displays; bare numbers are minutes. */
public final class PhoneNavigationTime {
 private static final Pattern PART=Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*([dhmsдчмс])");
 public static int parse(String input,boolean realtime){
  String value=input.trim().toLowerCase(Locale.ROOT);if(value.equals("0"))return 0;
  if(value.matches("\\d+(?:[.,]\\d+)?"))value+="m";
  var matcher=PART.matcher(value);double ticks=0;int end=0;
  while(matcher.find()){
   if(!value.substring(end,matcher.start()).isBlank())throw new IllegalArgumentException("Время: например 1h 30m или 1ч 30м");
   double n=Double.parseDouble(matcher.group(1).replace(',','.'));char unit=matcher.group(2).charAt(0);
   double scale=switch(unit){case 'd','д'->realtime?1728000:24000;case 'h','ч'->realtime?72000:1000;case 'm','м'->realtime?1200:1000.0/60;default->realtime?20:1000.0/3600;};
   ticks+=n*scale;end=matcher.end();
  }
  if(end==0||!value.substring(end).isBlank()||!Double.isFinite(ticks)||ticks>72000)throw new IllegalArgumentException("Проверьте время и единицы: d h m s / д ч м с");
  return (int)Math.round(ticks);
 }
 private PhoneNavigationTime(){}
}
