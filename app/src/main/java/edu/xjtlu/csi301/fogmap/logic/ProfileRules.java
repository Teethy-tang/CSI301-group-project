package edu.xjtlu.csi301.fogmap.logic;
import java.util.List;
public final class ProfileRules {
 private ProfileRules(){}
 public static final List<String> AVATARS=List.of("fox","cat","panda","owl","koala","rabbit");
 public static String name(String input){String value=input==null?"":input.strip();if(value.isEmpty()||value.codePointCount(0,value.length())>100||value.codePoints().anyMatch(Character::isISOControl))throw new IllegalArgumentException("Invalid public nickname");return value;}
 public static String avatar(String id){return AVATARS.contains(id)?id:"fox";}
 public static String symbol(String id){return switch(avatar(id)){case "cat"->"\uD83D\uDC31";case "panda"->"\uD83D\uDC3C";case "owl"->"\uD83E\uDD89";case "koala"->"\uD83D\uDC28";case "rabbit"->"\uD83D\uDC30";default->"\uD83E\uDD8A";};}
}
