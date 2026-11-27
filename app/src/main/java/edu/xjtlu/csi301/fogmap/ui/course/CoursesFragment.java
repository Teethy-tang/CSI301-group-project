package edu.xjtlu.csi301.fogmap.ui.course;

import android.os.Bundle;
import android.view.View;
import androidx.annotation.NonNull;
import edu.xjtlu.csi301.fogmap.R;
import edu.xjtlu.csi301.fogmap.ui.ScreenFragment;
import java.util.*;

public final class CoursesFragment extends ScreenFragment {
    @Override public void onViewCreated(@NonNull View view,Bundle state){super.onViewCreated(view,state);
        app().courses().state().observe(getViewLifecycleOwner(),s->{
            clear();
            if(s.loading()){label(R.string.loading);return;}
            if(s.error()!=null){text(getString(R.string.load_error,s.error()),16);button(R.string.retry,()->app().courses().reload());}
            List<Row> items=new ArrayList<>();s.courses().forEach(c->items.add(new Row(c.course.code+" · "+c.course.name,"",()->go(R.id.study,scope(c.course.id,null,null)))));rows(items);

        });
    }
}
