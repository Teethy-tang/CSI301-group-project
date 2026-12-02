package edu.xjtlu.csi301.fogmap.ui.schedule;

import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.ViewModel;
import java.time.LocalDate;
import edu.xjtlu.csi301.fogmap.logic.schedule.SchedulePresentation;

public final class ScheduleViewModel extends ViewModel {
    public final SavedStateHandle state;
    public ScheduleViewModel(SavedStateHandle state){this.state=state;}
    public LocalDate selectedDay() {
        Long day = state.get("selectedDay");
        return day == null ? LocalDate.now(SchedulePresentation.CALENDAR_ZONE) : LocalDate.ofEpochDay(day);
    }
    public void selectDay(LocalDate date) { state.set("selectedDay", date.toEpochDay()); }
    public String course(){return state.get("courseFilter")==null?"all":state.get("courseFilter");}
    public String category(){return state.get("categoryFilter")==null?"all":state.get("categoryFilter");}
}
