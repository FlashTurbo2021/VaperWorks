package com.createfly.vaporworks.clientonly;
public final class UpdateFeedTest {
 public static void run(){
  if(UpdateFeed.compare("2.2.10","2.2.9")<=0||UpdateFeed.compare("2.2.7-client+mc26.3-author","2.2.7")!=0)throw new AssertionError("Numeric versions and edition suffixes");
  String json="{\"releases\":[{\"version\":\"2.2.8\",\"date\":\"2026-11-05\",\"changes\":[\"Изменение\"],\"downloads\":{\"26.3\":{\"standard\":\"https://nefthelp.ru/downloads/standard.jar\",\"author\":\"https://nefthelp.ru/downloads/author.jar\"}}}]}";
  var author=UpdateFeed.parse(json,"26.3",true);
  if(author.size()!=1||!author.getFirst().download().endsWith("/author.jar")||!author.getFirst().changes().getFirst().equals("Изменение"))throw new AssertionError("Edition changelog");
  if(!UpdateFeed.parse(json,"1.21.11",false).isEmpty())throw new AssertionError("Incompatible target hidden");
  try{UpdateFeed.parse(json.replace("https://nefthelp.ru/","https://untrusted.invalid/"),"26.3",false);throw new AssertionError("Foreign download accepted");}catch(IllegalArgumentException expected){}
 }
}
