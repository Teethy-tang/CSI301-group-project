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
        binding.scroll.setBackground(null);
        app().courses().state().observe(getViewLifecycleOwner(),s->{
            clear();
            if(s.loading()){label(R.string.loading);return;}
            TextView eyebrow=caption(getString(R.string.discovery_eyebrow));
            eyebrow.setLetterSpacing(.13f);
            eyebrow.setTypeface(null,Typeface.BOLD);
            TextView title=heading(getString(R.string.discovery_title));
            title.setTextSize(28);
            title.setLineSpacing(0,1.05f);
            title.setPadding(0,dp(6),0,dp(14));
            text(getString(R.string.discovery_subtitle),15);
            section(R.string.discovery_courses);
            if(s.error()!=null){text(getString(R.string.load_error,s.error()),16);button(R.string.retry,()->app().courses().reload());}
            for(int i=0;i<s.courses().size();i++)courseCard(s.courses().get(i),i);
            caption(getString(R.string.discovery_guest));
        });
    }
    private void courseCard(CourseData data,int index){
        MaterialCardView card=new MaterialCardView(requireContext());
        card.setRadius(getResources().getDimension(R.dimen.fogmap_corner_radius));card.setCardElevation(0);card.setStrokeWidth(0);
        int cardColor = requireContext().getColor(index%2==0?R.color.discovery_blue:R.color.discovery_peach);
        card.setCardBackgroundColor(androidx.core.graphics.ColorUtils.setAlphaComponent(cardColor, 236));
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
            TextView coverage=caption(getString(data.manifest.coverage.isCompleteCourse?R.string.discovery_complete:R.string.discovery_sample, data.lectures.stream().mapToInt(l->l.lectureNumber).min().orElse(0)+"\u2013"+data.lectures.stream().mapToInt(l->l.lectureNumber).max().orElse(0)));coverage.setTextIsSelectable(false);
            TextView action=text(getString(R.string.discovery_explore),14);action.setTextIsSelectable(false);action.setTypeface(null,Typeface.BOLD);action.setTextColor(0xff365898);action.setPadding(0,dp(10),0,0);
        }finally{content=parent;}
        card.setClickable(true);card.setFocusable(true);
        android.util.TypedValue ripple=new android.util.TypedValue();requireContext().getTheme().resolveAttribute(android.R.attr.selectableItemBackground,ripple,true);card.setForeground(androidx.appcompat.content.res.AppCompatResources.getDrawable(requireContext(),ripple.resourceId));
        card.setOnClickListener(v->go(R.id.study,scope(data.course.id,null,null)));
    }
    /** Small decorative knowledge-connection motif; carries no course-data meaning. */
    private static final class ConnectionArt extends View{
        private final android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        ConnectionArt(android.content.Context c){super(c);}
        @Override protected void onDraw(android.graphics.Canvas canvas){super.onDraw(canvas);float w=getWidth(),h=getHeight();paint.setStrokeWidth(h*.045f);paint.setColor(0xff879bb9);canvas.drawLine(w*.15f,h*.65f,w*.48f,h*.25f,paint);canvas.drawLine(w*.48f,h*.25f,w*.85f,h*.6f,paint);canvas.drawLine(w*.15f,h*.65f,w*.85f,h*.6f,paint);float[][] points={{.15f,.65f},{.48f,.25f},{.85f,.6f}};for(int i=0;i<points.length;i++){paint.setColor(i==1?0xff5273ac:0xfffdfaf5);canvas.drawCircle(w*points[i][0],h*points[i][1],h*(i==1?.18f:.14f),paint);}}
    }
}
