package edu.xjtlu.csi301.fogmap.logic;
import org.junit.Test;
import static org.junit.Assert.*;
public class ProfileRulesTest {
 @Test public void trimsAndValidatesNickname(){assertEquals("Learner",ProfileRules.name("  Learner  "));}
 @Test(expected=IllegalArgumentException.class) public void rejectsBlank(){ProfileRules.name("   ");}
 @Test(expected=IllegalArgumentException.class) public void rejectsLongName(){ProfileRules.name("x".repeat(101));}
 @Test public void unknownAvatarFallsBack(){assertEquals("fox",ProfileRules.avatar("https://external/avatar.png"));assertEquals("owl",ProfileRules.avatar("owl"));}
}
