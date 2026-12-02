package edu.xjtlu.csi301.fogmap.ui.schedule;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.LinearLayout.LayoutParams;
import android.widget.TextView;
import edu.xjtlu.csi301.fogmap.R;
import edu.xjtlu.csi301.fogmap.logic.schedule.SchedulePresentation;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

final class ScheduleCalendar {
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH);

    private final LinearLayout body;
    private final YearMonth month;
    private final Map<LocalDate, TextView> days = new LinkedHashMap<>();
    private LocalDate selected;

    ScheduleCalendar(Context context, LocalDate selection, Consumer<LocalDate> select) {
        body = new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL);
        selected = selection;
        month = YearMonth.from(selected);
        LinearLayout toolbar = new LinearLayout(context);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        body.addView(toolbar);
        TextView title = label(month.format(MONTH), 19);
        title.setGravity(Gravity.CENTER_VERTICAL);
        title.setTypeface(null, Typeface.BOLD);
        toolbar.addView(title, new LayoutParams(0, dp(48), 1));
        navigation(toolbar, context.getString(R.string.calendar_today), R.string.calendar_today, () -> select.accept(LocalDate.now(SchedulePresentation.CALENDAR_ZONE)));
        navigation(toolbar, "‹", R.string.calendar_previous, () -> select.accept(selected.minusMonths(1)));
        navigation(toolbar, "›", R.string.calendar_next, () -> select.accept(selected.plusMonths(1)));

        LinearLayout weekdays = new LinearLayout(context);
        body.addView(weekdays);
        for (DayOfWeek weekday : DayOfWeek.values()) {
            TextView name = label(weekday.getDisplayName(TextStyle.SHORT, Locale.ENGLISH), 11);
            weekdays.addView(name, new LayoutParams(0, dp(30), 1));
        }

        int offset = month.atDay(1).getDayOfWeek().getValue() - 1;
        int rows = (offset + month.lengthOfMonth() + 6) / 7;
        for (int row = 0; row < rows; row++) {
            LinearLayout week = new LinearLayout(context);
            week.setBaselineAligned(false);
            body.addView(week, new LayoutParams(LayoutParams.MATCH_PARENT, dp(48)));
            for (int column = 0; column < 7; column++) {
                int dayNumber = row * 7 + column - offset + 1;
                boolean inMonth = dayNumber >= 1 && dayNumber <= month.lengthOfMonth();
                TextView day = label(inMonth ? Integer.toString(dayNumber) : "", 15);
                LayoutParams cell = new LayoutParams(0, dp(44), 1);
                cell.setMargins(dp(1), dp(2), dp(1), dp(2));
                week.addView(day, cell);
                if (!inMonth) continue;
                LocalDate date = month.atDay(dayNumber);
                days.put(date, day);
                day.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
                day.setFocusable(true);
                day.setOnClickListener(view -> select.accept(date));
            }
        }
    }

    LinearLayout view() { return body; }

    boolean contains(LocalDate date) { return month.equals(YearMonth.from(date)); }

    void update(LocalDate selection, LocalDate today, Set<LocalDate> active) {
        selected = selection;
        for (Map.Entry<LocalDate, TextView> entry : days.entrySet()) {
            LocalDate date = entry.getKey();
            TextView day = entry.getValue();
            boolean isSelected = date.equals(selected);
            boolean isToday = date.equals(today);
            boolean hasActive = active.contains(date);
            day.setSelected(isSelected);
            day.setContentDescription(hasActive
                    ? body.getContext().getString(R.string.calendar_active_day, date.format(DAY)) : date.format(DAY));
            day.setTypeface(null, isToday || isSelected ? Typeface.BOLD : Typeface.NORMAL);
            day.setBackground(ripple(isSelected ? body.getContext().getColor(R.color.discovery_blue)
                    : android.graphics.Color.TRANSPARENT, isToday ? body.getContext().getColor(R.color.fogmap_primary) : 0));
            day.setPadding(0, dp(7), 0, dp(6));
            GradientDrawable dot = null;
            if (hasActive) {
                dot = new GradientDrawable();
                dot.setShape(GradientDrawable.OVAL);
                dot.setColor(0xff237a4a);
                dot.setBounds(0, 0, dp(5), dp(5));
            }
            day.setCompoundDrawables(null, null, null, dot);
            day.setCompoundDrawablePadding(dp(2));
        }
    }

    private void navigation(LinearLayout toolbar, String label, int description, Runnable action) {
        TextView button = label(label, description == R.string.calendar_today ? 13 : 25);
        button.setTextColor(body.getContext().getColor(R.color.fogmap_primary));
        button.setContentDescription(body.getContext().getString(description));
        button.setBackground(ripple(android.graphics.Color.TRANSPARENT, 0));
        button.setFocusable(true);
        button.setOnClickListener(view -> action.run());
        toolbar.addView(button, new LayoutParams(dp(48), dp(48)));
    }

    private TextView label(String text, int size) {
        TextView view = new TextView(body.getContext());
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(0xff173456);
        view.setGravity(Gravity.CENTER);
        return view;
    }

    private RippleDrawable ripple(int color, int stroke) {
        GradientDrawable surface = new GradientDrawable();
        surface.setColor(color);
        surface.setCornerRadius(body.getResources().getDimension(R.dimen.fogmap_corner_radius));
        if (stroke != 0) surface.setStroke(dp(1), stroke);
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(android.graphics.Color.WHITE);
        mask.setCornerRadius(body.getResources().getDimension(R.dimen.fogmap_corner_radius));
        return new RippleDrawable(ColorStateList.valueOf(0x26365c98), surface, mask);
    }

    private int dp(int value) {
        return Math.round(value * body.getResources().getDisplayMetrics().density);
    }
}
