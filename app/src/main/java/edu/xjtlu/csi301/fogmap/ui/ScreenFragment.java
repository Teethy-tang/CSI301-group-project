package edu.xjtlu.csi301.fogmap.ui;

import android.os.Bundle;
import edu.xjtlu.csi301.fogmap.ui.graph.GraphExploration;
import edu.xjtlu.csi301.fogmap.ui.graph.GraphView;
import android.text.*;
import android.view.*;
import android.widget.*;
import androidx.annotation.*;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.*;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.*;
import edu.xjtlu.csi301.fogmap.*;
import edu.xjtlu.csi301.fogmap.databinding.*;
import java.util.*;
import java.util.function.Consumer;

/** Small UI helpers. Content is data-driven; user-facing labels come from resources. */
public abstract class ScreenFragment extends Fragment {
    protected FragmentScreenBinding binding;
    protected LinearLayout content;
    private FogMapApp application;
    public ScreenFragment(){this(R.layout.fragment_screen);}
    protected ScreenFragment(@LayoutRes int layout) { super(layout); }
    @Override public void onAttach(@NonNull android.content.Context context){super.onAttach(context);application=(FogMapApp)context.getApplicationContext();}
    @Override public void onViewCreated(@NonNull View view,Bundle state){binding=FragmentScreenBinding.bind(view.findViewById(R.id.scroll));content=binding.content;}
    protected FogMapApp app(){return application;}
    protected String arg(String key){return getArguments()==null?null:getArguments().getString(key);}
    protected void clear(){content.removeAllViews();}
    protected TextView text(CharSequence value,int sp){TextView t=new TextView(requireContext());t.setText(value);t.setTextSize(sp);t.setLineSpacing(dp(3),1.12f);t.setTextColor(requireContext().getColor(R.color.fogmap_ink));t.setPadding(0,dp(4),0,dp(8));t.setTextIsSelectable(true);content.addView(t);return t;}
    protected TextView heading(CharSequence value){TextView t=text(value,26);t.setTypeface(null,android.graphics.Typeface.BOLD);t.setPadding(0,dp(4),0,dp(10));androidx.core.view.ViewCompat.setAccessibilityHeading(t,true);return t;}
    protected TextView label(int res){return text(getString(res),15);}
    protected TextView section(int res){TextView title=text(getString(res),17);title.setTypeface(null,android.graphics.Typeface.BOLD);title.setPadding(0,dp(12),0,dp(8));androidx.core.view.ViewCompat.setAccessibilityHeading(title,true);return title;}
    protected TextView caption(CharSequence value){TextView t=text(value,13);t.setTextColor(0xff657084);return t;}
    protected void divider(){View line=new View(requireContext());line.setBackgroundColor(requireContext().getColor(R.color.fogmap_divider));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(1));lp.setMargins(0,dp(8),0,dp(8));content.addView(line,lp);}
    protected void card(Runnable render){LinearLayout parent=content;com.google.android.material.card.MaterialCardView card=new com.google.android.material.card.MaterialCardView(requireContext());card.setRadius(getResources().getDimension(R.dimen.fogmap_corner_radius));card.setCardElevation(0);card.setStrokeWidth(dp(1));card.setStrokeColor(requireContext().getColor(R.color.fogmap_divider));card.setCardBackgroundColor(requireContext().getColor(R.color.fogmap_surface));LinearLayout body=new LinearLayout(requireContext());body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(18),dp(12),dp(18),dp(12));card.addView(body);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(4),0,dp(10));parent.addView(card,lp);content=body;try{render.run();}finally{content=parent;}}
    protected void titleIcon(TextView title,int resource){
        android.graphics.drawable.Drawable icon=androidx.appcompat.content.res.AppCompatResources.getDrawable(requireContext(),resource);
        if(icon==null||!(title.getParent() instanceof LinearLayout))return;
        LinearLayout parent=(LinearLayout)title.getParent();int index=parent.indexOfChild(title);
        parent.removeView(title);
        LinearLayout row=new LinearLayout(requireContext());row.setGravity(Gravity.TOP);parent.addView(row,index,new LinearLayout.LayoutParams(-1,-2));
        ImageView image=new ImageView(requireContext());image.setImageDrawable(icon);image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams imageParams=new LinearLayout.LayoutParams(dp(24),dp(24));imageParams.setMarginEnd(dp(10));imageParams.topMargin=dp(7);row.addView(image,imageParams);
        row.addView(title,new LinearLayout.LayoutParams(0,-2,1));
    }
    protected int courseIcon(String name){
        String key=name.toLowerCase(java.util.Locale.ROOT);
        if(key.contains("network"))return R.drawable.ic_duo_network;
        if(key.contains("machine learning"))return R.drawable.ic_duo_brain;
        return R.drawable.ic_duo_book_open;
    }
    private int featureIcon(int description){
        if(description==R.string.style_personal_intro||description==R.string.notes_course_intro)return R.drawable.ic_duo_notebook;
        if(description==R.string.style_auth_intro)return R.drawable.ic_duo_user_circle;
        if(description==R.string.style_settings_intro)return R.drawable.ic_duo_gear_six;
        if(description==R.string.style_community_intro)return R.drawable.ic_duo_chats_circle;
        if(description==R.string.style_feedback_intro)return R.drawable.ic_duo_chat_circle_text;
        if(description==R.string.style_schedule_intro)return R.drawable.ic_duo_calendar_dots;
        if(description==R.string.style_review_intro)return R.drawable.ic_duo_arrow_counter_clockwise;
        if(description==R.string.style_concept_intro)return R.drawable.ic_duo_brain;
        return R.drawable.ic_duo_book_open;
    }
    protected com.google.android.material.card.MaterialCardView featureHeader(CharSequence title,int description,boolean peach){
        LinearLayout parent=content;
        card(()->{CharSequence display=title;if(title.toString().equals(getString(R.string.personal)))display=getString(R.string.layout_personal_title);else if(title.toString().equals(getString(R.string.community)))display=getString(R.string.layout_community_title);else if(title.toString().equals(getString(R.string.schedule)))display=getString(R.string.layout_schedule_title);TextView name=heading(display);titleIcon(name,featureIcon(description));name.setTextSize(23);name.setPadding(0,dp(2),0,dp(description==0?2:8));
            if(description!=0){TextView subtitle=text(getString(description),14);subtitle.setPadding(0,0,0,dp(2));}});
        var header = (com.google.android.material.card.MaterialCardView)parent.getChildAt(parent.getChildCount()-1);
        header.setCardBackgroundColor(requireContext().getColor(peach ? R.color.discovery_peach : R.color.discovery_blue));
        return header;
    }
    protected boolean warmCourseAccent(edu.xjtlu.csi301.fogmap.data.model.CourseData course) {
        var state = app().courses().state().getValue();
        return state != null && state.courses().indexOf(course) % 2 == 1;
    }
    protected void courseChoices(int destination){
        var state=app().courses().state().getValue();if(state==null)return;
        for(var course:state.courses()){
            LinearLayout parent=content;
            card(()->{TextView code=caption(course.course.code);code.setTextIsSelectable(false);code.setLetterSpacing(.08f);TextView name=heading(course.course.name);name.setTextSize(21);titleIcon(name,courseIcon(course.course.name));name.setTextIsSelectable(false);TextView open=text(getString(destination==R.id.community?R.string.layout_view_shares:R.string.layout_open_notes),14);open.setTextIsSelectable(false);open.setTextColor(0xff365898);open.setTypeface(null,android.graphics.Typeface.BOLD);});
            var tile=(com.google.android.material.card.MaterialCardView)parent.getChildAt(parent.getChildCount()-1);tile.setCardBackgroundColor(requireContext().getColor(warmCourseAccent(course)?R.color.discovery_peach:R.color.discovery_blue));tile.setClickable(true);tile.setFocusable(true);tile.setOnClickListener(v->go(destination,scope(course.course.id,null,null)));
        }
    }
    protected void field(int name,CharSequence value){caption(getString(name));text(value,15);}
    protected void disclosure(int title, Runnable render) {
        disclosure(title, false, render);
    }

    protected void disclosure(int title, boolean expanded, Runnable render) {
        LinearLayout parent = content;
        LinearLayout body = new LinearLayout(requireContext());
        body.setOrientation(LinearLayout.VERTICAL);
        MaterialButton toggle = disclosureHeader(getString(title));
        toggle.setOnClickListener(view -> {
            boolean open = body.getVisibility() != View.VISIBLE;
            body.setVisibility(open ? View.VISIBLE : View.GONE);
            setExpanded(toggle, open);
        });
        parent.addView(body);
        content = body;
        try { render.run(); } finally { content = parent; }
        body.setVisibility(expanded ? View.VISIBLE : View.GONE);
        setExpanded(toggle, expanded);
    }

    protected MaterialButton disclosureHeader(CharSequence title) {
        MaterialButton view = createButton(title, false, () -> {});
        view.setBackgroundTintList(android.content.res.ColorStateList.valueOf(android.graphics.Color.TRANSPARENT));
        view.setStrokeWidth(0);
        view.setTextColor(requireContext().getColor(R.color.fogmap_ink));
        view.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        view.setIconGravity(MaterialButton.ICON_GRAVITY_END);
        view.setPadding(0, 0, dp(6), 0);
        content.addView(view, new LinearLayout.LayoutParams(-1, -2));
        setExpanded(view, false);
        return view;
    }

    protected void setExpanded(MaterialButton view, boolean expanded) {
        android.graphics.drawable.Drawable icon = androidx.appcompat.content.res.AppCompatResources
                .getDrawable(requireContext(), R.drawable.ic_expand_more);
        if (expanded && icon != null) {
            android.graphics.drawable.RotateDrawable rotated = new android.graphics.drawable.RotateDrawable();
            rotated.setDrawable(icon);
            rotated.setFromDegrees(180);
            rotated.setToDegrees(180);
            icon = rotated;
        }
        view.setIcon(icon);
        androidx.core.view.ViewCompat.setStateDescription(view, getString(expanded
                ? R.string.course_section_expanded : R.string.course_section_collapsed));
    }

    protected MaterialButton button(int res, Runnable action) {
        boolean primary = res == R.string.save || res == R.string.publish || res == R.string.enter_learning
                || res == R.string.new_document || res == R.string.sign_in || res == R.string.new_event;
        return addButton(getString(res), primary, action);
    }

    protected MaterialButton button(CharSequence title, Runnable action) {
        return addButton(title, false, action);
    }

    private MaterialButton addButton(CharSequence title, boolean primary, Runnable action) {
        MaterialButton view = createButton(title, primary, action);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(primary ? -1 : -2, -2);
        params.setMargins(0, dp(2), 0, dp(4));
        content.addView(view, params);
        return view;
    }

    protected MaterialButton createButton(CharSequence title, boolean primary, Runnable action) {
        MaterialButton view = new MaterialButton(requireContext(), null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
        view.setText(title);
        view.setMinHeight(dp(48));
        view.setMinWidth(dp(48));
        view.setMaxLines(5);
        view.setAllCaps(false);
        if (primary) {
            view.setBackgroundTintList(android.content.res.ColorStateList.valueOf(requireContext().getColor(R.color.fogmap_primary)));
            view.setTextColor(android.graphics.Color.WHITE);
            view.setIconTint(android.content.res.ColorStateList.valueOf(android.graphics.Color.WHITE));
            view.setStrokeWidth(0);
        }
        view.setOnClickListener(clicked -> action.run());
        return view;
    }

    protected ImageButton toolIcon(int icon, int description, Runnable action) {
        ImageButton view = new androidx.appcompat.widget.AppCompatImageButton(requireContext());
        view.setImageResource(icon);
        view.setImageTintList(android.content.res.ColorStateList.valueOf(requireContext().getColor(R.color.fogmap_primary)));
        view.setContentDescription(getString(description));
        view.setTooltipText(getString(description));
        android.util.TypedValue background = new android.util.TypedValue();
        requireContext().getTheme().resolveAttribute(android.R.attr.selectableItemBackground, background, true);
        view.setBackgroundResource(background.resourceId);
        view.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
        view.setScaleType(ImageView.ScaleType.CENTER);
        view.setOnClickListener(clicked -> action.run());
        return view;
    }

    protected void addGraphList(LinearLayout row, GraphView graph,
                                int label, Consumer<String> open) {
        row.addView(toolIcon(R.drawable.ic_learning_list, label,
                () -> GraphExploration.browseItems(graph, label, open)));
    }

    protected void graphSelection(GraphView graph, Consumer<String> open) {
        var selected = createButton("", true, () -> {});
        content.addView(selected, new LinearLayout.LayoutParams(-1, -2));
        GraphExploration.configure(graph, selected, open, true);
    }

    protected LinearLayout actionRow(int title) {
        return actionRow(getString(title), 17);
    }

    protected LinearLayout actionRow(CharSequence title, int textSize) {
        LinearLayout row = new LinearLayout(requireContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        content.addView(row, new LinearLayout.LayoutParams(-1, -2));
        TextView heading = new TextView(requireContext());
        heading.setText(title);
        heading.setTextColor(requireContext().getColor(R.color.course_info_title));
        heading.setTextSize(textSize);
        heading.setTypeface(null, android.graphics.Typeface.BOLD);
        androidx.core.view.ViewCompat.setAccessibilityHeading(heading, true);
        row.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));
        return row;
    }

    protected ImageButton menuIcon(LinearLayout row, int description,
                                   java.util.function.Consumer<android.view.Menu> configure) {
        return menuIcon(row, R.drawable.ic_learning_more, description, configure);
    }

    protected ImageButton menuIcon(LinearLayout row, int icon, int description,
                                   Consumer<Menu> configure) {
        ImageButton anchor = toolIcon(icon, description, () -> {});
        anchor.setOnClickListener(view -> {
            var menu = new androidx.appcompat.widget.PopupMenu(requireContext(), anchor);
            configure.accept(menu.getMenu());
            menu.show();
        });
        row.addView(anchor);
        return anchor;
    }

    protected android.view.MenuItem menuAction(android.view.Menu menu, int label, Runnable action) {
        return menu.add(label).setOnMenuItemClickListener(item -> { action.run(); return true; });
    }

    protected MaterialButton textAction(int label, Runnable action) {
        MaterialButton button = new MaterialButton(requireContext(), null,
                android.R.attr.borderlessButtonStyle);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextColor(requireContext().getColor(R.color.fogmap_primary));
        button.setMinHeight(dp(48));
        button.setMinWidth(dp(48));
        button.setOnClickListener(view -> action.run());
        return button;
    }

    protected void actions(int[] labels, Runnable... actions) {
        LinearLayout row = new LinearLayout(requireContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        content.addView(row);
        for (int i = 0; i < labels.length; i++) {
            MaterialButton view = createButton(getString(labels[i]), false, actions[i]);
            view.setPadding(dp(6), 0, dp(6), 0);
            view.setMaxLines(3);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -2, 1);
            params.setMargins(dp(2), 0, dp(2), 0);
            row.addView(view, params);
        }
    }
    protected TextInputEditText input(int hint, String value, boolean multiline) {
        return FogMapField.add(content, hint, value, multiline);
    }

    protected LinearLayout dialogForm() {
        LinearLayout form = new LinearLayout(requireContext());
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(24), dp(8), dp(24), dp(8));
        return form;
    }

    protected void watch(EditText e,Consumer<String> consumer){e.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){consumer.accept(s.toString());}public void afterTextChanged(Editable e){}});}
    protected void go(int destination,Bundle args){((MainActivity)requireActivity()).navigate(destination,args);}
    protected void back(){NavHostFragment.findNavController(this).popBackStack();}
    protected Bundle scope(String courseId,String lectureId,String nodeId){Bundle b=new Bundle();b.putString("courseId",courseId);b.putString("lectureId",lectureId);b.putString("nodeId",nodeId);return b;}
    protected void message(int res){Toast.makeText(requireContext(),res,Toast.LENGTH_LONG).show();}
    protected void error(Throwable error) { if (isAdded()) label(R.string.try_again); }
    protected int dp(float value){return Math.round(value*getResources().getDisplayMetrics().density);}
    public record Row(String title,String detail,String metadata,Runnable action,String authorUid){public Row(String title,String detail,String metadata,Runnable action){this(title,detail,metadata,action,null);}public Row(String title,String detail,Runnable action){this(title,detail,"",action,null);}}
    protected void bindAuthor(Row row,TextView target){}
    protected RecyclerView rows(List<Row> data){
        RecyclerView list=new RecyclerView(requireContext());list.setLayoutManager(new LinearLayoutManager(requireContext()));list.setNestedScrollingEnabled(false);
        list.setAdapter(new RecyclerView.Adapter<RowHolder>(){
            @NonNull public RowHolder onCreateViewHolder(@NonNull ViewGroup p,int type){return new RowHolder(ItemRowBinding.inflate(getLayoutInflater(),p,false));}
            public void onBindViewHolder(@NonNull RowHolder h,int pos){Row row=data.get(pos);h.b.rowTitle.setText(row.title);h.b.rowDetail.setText(row.detail);h.b.rowDetail.setVisibility(row.detail==null||row.detail.isBlank()?View.GONE:View.VISIBLE);h.b.rowMeta.setText(row.metadata);h.b.rowMeta.setVisibility(row.metadata==null||row.metadata.isBlank()?View.GONE:View.VISIBLE);bindAuthor(row,h.b.rowMeta);h.b.getRoot().setOnClickListener(v->row.action.run());h.b.getRoot().setFocusable(true);}
            public int getItemCount(){return data.size();}
        });content.addView(list,new LinearLayout.LayoutParams(-1,-2));return list;
    }
    private static class RowHolder extends RecyclerView.ViewHolder {final ItemRowBinding b;RowHolder(ItemRowBinding b){super(b.getRoot());this.b=b;}}
    @Override public void onDestroyView(){binding=null;content=null;super.onDestroyView();}
}
