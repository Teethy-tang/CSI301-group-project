package edu.xjtlu.csi301.fogmap.ui.schedule;

import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;

public final class ScheduleViewModel extends ViewModel {
    public final SavedStateHandle state;
    public ScheduleViewModel(SavedStateHandle state){this.state=state;}
    public String course(){return state.get("courseFilter")==null?"all":state.get("courseFilter");}
    public String category(){return state.get("categoryFilter")==null?"all":state.get("categoryFilter");}
}
