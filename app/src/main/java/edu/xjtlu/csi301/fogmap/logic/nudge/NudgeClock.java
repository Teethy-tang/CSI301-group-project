package edu.xjtlu.csi301.fogmap.logic.nudge;
/** Monotonic elapsed time supplied by the Android host; background/locked intervals excluded. */
public final class NudgeClock {
    private long start=-1,total;private boolean dismissed;
    public void resume(long now){if(start<0)start=now;}
    public void pause(long now){if(start>=0){total+=Math.max(0,now-start);start=-1;}}
    public boolean eligible(long now,boolean relatedPosts,boolean editing,boolean enabled){return enabled&&!dismissed&&!editing&&relatedPosts&&total+(start<0?0:Math.max(0,now-start))>=180000;}
    public void dismiss(){dismissed=true;}
}
