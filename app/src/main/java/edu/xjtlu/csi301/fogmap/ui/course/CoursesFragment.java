package edu.xjtlu.csi301.fogmap.ui.course;

import android.os.Bundle;
import android.graphics.Typeface;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import com.google.android.material.card.MaterialCardView;
import edu.xjtlu.csi301.fogmap.R;
import edu.xjtlu.csi301.fogmap.data.model.CourseData;
import edu.xjtlu.csi301.fogmap.ui.ScreenFragment;

/** Course discovery: one clear choice, with content coverage from the installed bundle. */
public final class CoursesFragment extends ScreenFragment {
    @Override public void onViewCreated(@NonNull View view, Bundle state) {
        super.onViewCreated(view,state);
        app().courses().state().observe(getViewLifecycleOwner(),s->{
            clear();
            if(s.loading()){label(R.string.loading);return;}
            campusHeader();
            section(R.string.discovery_courses);
            if(s.error()!=null){text(getString(R.string.load_error,s.error()),16);button(R.string.retry,()->app().courses().reload());}
            for (CourseData course : s.courses()) courseCard(course);
            caption(getString(R.string.discovery_guest));
        });
    }
    private void campusHeader() {
        LinearLayout parent = content;
        View header = getLayoutInflater().inflate(R.layout.courses_campus_header, parent, false);
        parent.addView(header);
        content = header.findViewById(R.id.campus_header_copy);
        try {
            TextView title = heading(getString(R.string.discovery_title));
            title.setTextSize(27);
            title.setLineSpacing(0, 1.05f);
            title.setPadding(0, 0, 0, dp(8));
            text(getString(R.string.discovery_subtitle), 15);
        } finally {
            content = parent;
        }
    }
    private void courseCard(CourseData data){
        MaterialCardView card=new MaterialCardView(requireContext());
        card.setRadius(getResources().getDimension(R.dimen.fogmap_corner_radius));card.setCardElevation(0);card.setStrokeWidth(0);
        card.setCardBackgroundColor(requireContext().getColor(
                warmCourseAccent(data) ? R.color.discovery_peach : R.color.discovery_blue));
        LinearLayout.LayoutParams outer=new LinearLayout.LayoutParams(-1,-2);
        outer.setMargins(0,dp(2),0,dp(12));content.addView(card,outer);
        LinearLayout body=new LinearLayout(requireContext());body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(20),dp(14),dp(20),dp(14));card.addView(body);
        LinearLayout parent=content;content=body;
        try{
            LinearLayout top=new LinearLayout(requireContext());top.setGravity(android.view.Gravity.CENTER_VERTICAL);body.addView(top);
            TextView code=new TextView(requireContext());code.setText(data.course.code);code.setTextSize(13);code.setTypeface(null,Typeface.BOLD);code.setLetterSpacing(.08f);code.setTextColor(0xff34465f);top.addView(code,new LinearLayout.LayoutParams(0,-2,1));
            View illustration=new ConnectionArt(requireContext());illustration.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);top.addView(illustration,new LinearLayout.LayoutParams(dp(72),dp(45)));
            TextView name=heading(data.course.name);titleIcon(name,courseIcon(data.course.name));name.setTextIsSelectable(false);name.setTextSize(21);name.setPadding(0,dp(10),0,dp(12));
            if (!data.lectures.isEmpty()) {
                TextView coverage = caption(getString(data.manifest.coverage.isCompleteCourse
                        ? R.string.discovery_complete : R.string.discovery_sample, lectureRanges(data)));
                coverage.setTextIsSelectable(false);
            }
            TextView action=text(getString(R.string.discovery_explore),14);action.setTextIsSelectable(false);action.setTypeface(null,Typeface.BOLD);action.setTextColor(0xff365898);action.setPadding(0,dp(10),0,0);
        }finally{content=parent;}
        card.setClickable(true);card.setFocusable(true);
        android.util.TypedValue ripple=new android.util.TypedValue();requireContext().getTheme().resolveAttribute(android.R.attr.selectableItemBackground,ripple,true);card.setForeground(androidx.appcompat.content.res.AppCompatResources.getDrawable(requireContext(),ripple.resourceId));
        card.setOnClickListener(v->go(R.id.study,scope(data.course.id,null,null)));
    }
    private String lectureRanges(CourseData data) {
        int[] numbers = data.lectures.stream().mapToInt(lecture -> lecture.lectureNumber)
                .distinct().sorted().toArray();
        java.util.StringJoiner ranges = new java.util.StringJoiner(", ");
        for (int start = 0, end = 0; start < numbers.length; start = ++end) {
            while (end + 1 < numbers.length && numbers[end + 1] == numbers[end] + 1) end++;
            ranges.add(start == end ? String.valueOf(numbers[start])
                    : numbers[start] + "\u2013" + numbers[end]);
        }
        return ranges.toString();
    }
    /** Small decorative knowledge-connection motif; carries no course-data meaning. */
    private static final class ConnectionArt extends View{
        private final android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        ConnectionArt(android.content.Context c){super(c);}
        @Override protected void onDraw(android.graphics.Canvas canvas){super.onDraw(canvas);float w=getWidth(),h=getHeight();paint.setStrokeWidth(h*.045f);paint.setColor(0xff879bb9);canvas.drawLine(w*.15f,h*.65f,w*.48f,h*.25f,paint);canvas.drawLine(w*.48f,h*.25f,w*.85f,h*.6f,paint);canvas.drawLine(w*.15f,h*.65f,w*.85f,h*.6f,paint);float[][] points={{.15f,.65f},{.48f,.25f},{.85f,.6f}};for(int i=0;i<points.length;i++){paint.setColor(i==1?0xff5273ac:0xfffdfaf5);canvas.drawCircle(w*points[i][0],h*points[i][1],h*(i==1?.18f:.14f),paint);}}
    }
}
