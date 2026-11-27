package edu.xjtlu.csi301.fogmap.ui.course;
import androidx.lifecycle.*;
public final class StudyViewModel extends ViewModel {
    public final SavedStateHandle state;
    public edu.xjtlu.csi301.fogmap.logic.nudge.NudgeClock nudge=new edu.xjtlu.csi301.fogmap.logic.nudge.NudgeClock();
    public String nudgeUid;
    public boolean nudgeChecked;
    public StudyViewModel(SavedStateHandle state){this.state=state;}
    public String query(){String q=state.get("query");return q==null?"":q;}
    public int depth(){Integer d=state.get("depth");return d==null?1:d;}
}
