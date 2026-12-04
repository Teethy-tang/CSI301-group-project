package edu.xjtlu.csi301.fogmap.ui.course;

import android.os.Bundle;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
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
            title.setTextSize(28);
            title.setLetterSpacing(-.025f);
            title.setLineSpacing(dp(1), 1.04f);
            title.setPadding(0, 0, 0, dp(5));
            title.setTextIsSelectable(false);
            text(getString(R.string.discovery_subtitle), 15).setTextIsSelectable(false);
        } finally {
            content = parent;
        }
    }
    private void courseCard(CourseData data) {
        boolean warm = warmCourseAccent(data);
        int accent = requireContext().getColor(warm ? R.color.fogmap_warm_accent : R.color.fogmap_primary);
        var card = new MaterialCardView(requireContext());
        card.setRadius(getResources().getDimension(R.dimen.fogmap_corner_radius));
        card.setCardElevation(0);
        card.setStrokeWidth(0);
        card.setCardBackgroundColor(requireContext().getColor(warm ? R.color.discovery_peach : R.color.discovery_blue));
        var outer = new LinearLayout.LayoutParams(-1, -2);
        outer.bottomMargin = dp(12);
        content.addView(card, outer);

        var entry = new LinearLayout(requireContext());
        entry.setGravity(Gravity.CENTER_VERTICAL);
        entry.setPaddingRelative(dp(16), dp(14), dp(13), dp(14));
        card.addView(entry);
        var courseSymbol = new ImageView(requireContext());
        courseSymbol.setImageResource(courseIcon(data.course.name));
        courseSymbol.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        var symbolParams = new LinearLayout.LayoutParams(dp(26), dp(26));
        symbolParams.setMarginEnd(dp(13));
        entry.addView(courseSymbol, symbolParams);

        var copy = new LinearLayout(requireContext());
        copy.setOrientation(LinearLayout.VERTICAL);
        entry.addView(copy, new LinearLayout.LayoutParams(0, -2, 1));

        var code = new TextView(requireContext());
        code.setText(data.course.code);
        code.setTextSize(12);
        code.setTextColor(accent);
        code.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        code.setLetterSpacing(.09f);
        copy.addView(code);

        var name = new TextView(requireContext());
        name.setText(data.course.name);
        name.setTextSize(20);
        name.setTextColor(requireContext().getColor(R.color.fogmap_ink));
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        name.setPadding(0, dp(2), 0, 0);
        copy.addView(name);

        if (!data.lectures.isEmpty()) {
            var coverage = new TextView(requireContext());
            coverage.setText(getString(data.manifest.coverage.isCompleteCourse
                    ? R.string.discovery_complete : R.string.discovery_sample, lectureRanges(data)));
            coverage.setTextSize(13);
            coverage.setTextColor(requireContext().getColor(R.color.fogmap_ink));
            coverage.setPadding(0, dp(5), 0, 0);
            copy.addView(coverage);
        }

        var arrow = new ImageView(requireContext());
        arrow.setImageResource(R.drawable.ic_learning_forward);
        arrow.setColorFilter(accent);
        arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        var arrowParams = new LinearLayout.LayoutParams(dp(22), dp(22));
        arrowParams.setMarginStart(dp(8));
        entry.addView(arrow, arrowParams);

        card.setFocusable(true);
        card.setOnClickListener(view -> go(R.id.study, scope(data.course.id, null, null)));
        androidx.core.view.ViewCompat.setScreenReaderFocusable(card, true);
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
}
