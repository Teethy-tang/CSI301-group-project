package edu.xjtlu.csi301.fogmap.ui.course;

import android.animation.ValueAnimator;
import android.content.Context;
import android.os.*;
import android.transition.AutoTransition;
import android.transition.TransitionManager;
import android.transition.TransitionSet;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.core.view.ViewCompat;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import edu.xjtlu.csi301.fogmap.R;
import edu.xjtlu.csi301.fogmap.data.model.CourseData;
import edu.xjtlu.csi301.fogmap.data.model.LearningPosition;
import edu.xjtlu.csi301.fogmap.data.model.ScheduleData;
import edu.xjtlu.csi301.fogmap.data.remote.AccountSession;
import edu.xjtlu.csi301.fogmap.logic.graph.GraphRules;
import edu.xjtlu.csi301.fogmap.logic.search.SearchEngine;
import edu.xjtlu.csi301.fogmap.ui.ScreenFragment;
import edu.xjtlu.csi301.fogmap.ui.graph.ConceptOverview;
import edu.xjtlu.csi301.fogmap.ui.graph.GraphView;
import edu.xjtlu.csi301.fogmap.ui.graph.GraphExploration;
import edu.xjtlu.csi301.fogmap.ui.graph.GraphItemPicker;
import edu.xjtlu.csi301.fogmap.ui.graph.LectureGraph;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

public final class StudyFragment extends ScreenFragment {
    private StudyViewModel model;private GraphView graph;private CourseData data;private LinearLayout results;
    private GraphView conceptGraph;
    private final Handler handler=new Handler(Looper.getMainLooper());private Runnable search;
    private AccountSession.Token account;private boolean restored;private long foreground=-1;
    private LinearLayout learningPanel;
    private Boolean showCourseTip;
    private final Runnable nudgeTick=new Runnable(){public void run(){
        if(binding==null||!isResumed())return;
        long now=SystemClock.elapsedRealtime();boolean active=requireActivity().hasWindowFocus()&&!requireContext().getSystemService(android.app.KeyguardManager.class).isKeyguardLocked();
        if(active){model.nudge.resume(now);if(foreground<0)foreground=now;}else pauseTiming();
        if(active&&account!=null&&account.uid()!=null&&data!=null&&arg("nodeId")!=null&&!model.nudgeChecked&&model.nudge.eligible(now,true,false,app().local().preferences(account).getBoolean("nudge",true))){
            model.nudgeChecked=true;AccountSession.Token requestAccount=account;
            app().community().list(requestAccount,data.course.courseVersionId,arg("nodeId"),null,false,null,page->{if(binding==null||!isResumed()||!app().session().current(requestAccount)||page.posts().isEmpty())return;model.nudge.dismiss();new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.gentle_nudge).setMessage(R.string.nudge_message).setPositiveButton(R.string.view_shares,(d,w)->go(R.id.community,scope(data.course.id,arg("lectureId"),arg("nodeId")))).setNegativeButton(R.string.skip,(d,w)->{}).setNeutralButton(R.string.disable_nudge,(d,w)->app().local().preferences(requestAccount).edit().putBoolean("nudge",false).apply()).show();},e->{});
        }
        handler.postDelayed(this,2000);
    }};
    @Override public void onViewCreated(@NonNull View view,Bundle saved){super.onViewCreated(view,saved);model=new ViewModelProvider(this).get(StudyViewModel.class);
        if(!model.state.contains("graphResultKey"))model.state.set("graphResultKey",UUID.randomUUID().toString());
        getParentFragmentManager().setFragmentResultListener(model.state.get("graphResultKey"),getViewLifecycleOwner(),(key,result)->{Bundle viewport=result.getBundle("viewport");model.state.set("viewport",viewport);if(graph!=null)graph.viewport(viewport);});
        getParentFragmentManager().setFragmentResultListener(conceptResultKey(),getViewLifecycleOwner(),
                (key,result)->model.state.set("fullConceptViewport",result.getBundle("viewport")));
        account=app().session().token();
        app().courses().state().observe(getViewLifecycleOwner(),s->{data=app().courses().get(arg("courseId"));if(data!=null){render();restoreLocal();}else{clear();label(s.loading()?R.string.loading:R.string.missing_content);}});
        app().session().state().observe(getViewLifecycleOwner(),t->{pauseTiming();if(!Objects.equals(model.nudgeUid,t.uid())){model.nudge=new edu.xjtlu.csi301.fogmap.logic.nudge.NudgeClock();model.nudgeChecked=false;model.nudgeUid=t.uid();}account=t;if(data!=null){render();restoreLocal();}});
    }
    private void restoreLocal(){if(restored||account.uid()==null||getArguments()==null||!getArguments().getBoolean("restoreLocal"))return;restored=true;app().local().run(account,db->db.dao().record("recent",data.course.courseVersionId),row->{if(binding==null||row==null)return;LearningPosition p=app().local().gson.fromJson(row.payload,LearningPosition.class);model.state.set("query",p.query);model.state.set("depth",p.depth);model.state.set("scroll",p.scroll);model.state.set("viewport",p.viewport());render();},this::error);}
    private void render(){
        clear();graph=null;conceptGraph=null;
        CourseData.Node node=data.node(arg("nodeId"));CourseData.Lecture lecture=data.lecture(arg("lectureId"));
        boolean courseLanding = node == null && lecture == null && arg("mode") == null;
        boolean demo = "demo".equals(data.course.datasetKind);
        String title = node != null ? node.title : lecture != null
                ? getString(R.string.lecture_format, lecture.numberLabel(), lecture.title)
                : getString(R.string.graph_detail_scope, data.course.code, data.course.name);
        featureHeader(title, 0, warmCourseAccent(data));
        if (!courseLanding) {
            String scope = node == null && lecture == null ? "" : data.course.code + " · ";
            caption(scope + getString(demo ? R.string.demo : R.string.reference));
        } else if (demo) {
            caption(getString(R.string.demo));
        }
        if(node!=null){renderNode(node);Integer scroll=model.state.get("scroll");if(scroll!=null)binding.scroll.post(()->{if(binding!=null)binding.scroll.scrollTo(0,scroll);});return;}
        if(courseLanding){
            button(R.string.enter_learning, () -> {
                Bundle args = scope(data.course.id, null, null);
                args.putString("mode", "overview");
                go(R.id.study, args);
            });
            courseTip();
            searchBox(null);
            courseInformation();restoreScroll();return;
        }
        searchBox(lecture);
        if(lecture==null){
            if(arg("mode")==null){courseInformation();restoreScroll();return;}
            showConceptOverview();
            showLectureGraph();
            disclosure(R.string.lectures,()->directory(null));
        }else{
            button(R.string.switch_lecture,()->{
                Bundle args=scope(data.course.id,null,null);
                args.putString("selectedLectureId",lecture.id);
                go(R.id.fullscreen_graph_page,args);
            });
            button(R.string.open_slides,()->chooseSources(lecture.materialIds.stream().map(id->source(id,1)).collect(Collectors.toList())));
            List<CourseData.Node> nodes=data.nodes.stream().filter(n->n.lectureId.equals(lecture.id)).collect(Collectors.toList());
            showNodes(nodes,null);
            graphGuide();
            button(R.string.whole_course,()->go(R.id.study,scope(data.course.id,null,null)));
            directory(lecture);
        }
        restoreScroll();
    }
    private void courseTip() {
        if (showCourseTip == null) {
            var preferences = requireContext().getSharedPreferences("course-onboarding", Context.MODE_PRIVATE);
            showCourseTip = !preferences.getBoolean("landingTipShown", false);
            if (showCourseTip) preferences.edit().putBoolean("landingTipShown", true).apply();
        }
        if (!showCourseTip) return;

        LinearLayout tip = new LinearLayout(requireContext());
        tip.setGravity(Gravity.CENTER_VERTICAL);
        tip.setBackgroundResource(R.drawable.bg_course_staff);
        tip.setPadding(dp(12), dp(4), dp(6), dp(4));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(4);
        params.bottomMargin = dp(8);
        content.addView(tip, params);

        TextView instruction = new TextView(requireContext());
        instruction.setText(R.string.course_landing_tip);
        instruction.setTextColor(requireContext().getColor(R.color.course_info_body));
        instruction.setTextSize(14);
        instruction.setPadding(0, dp(6), dp(8), dp(6));
        tip.addView(instruction, new LinearLayout.LayoutParams(0, -2, 1));

        Button dismiss = new Button(requireContext(), null, android.R.attr.borderlessButtonStyle);
        dismiss.setAllCaps(false);
        dismiss.setTextColor(requireContext().getColor(R.color.course_info_accent));
        dismiss.setTextSize(14);
        dismiss.setText(R.string.course_tip_dismiss);
        dismiss.setMinHeight(dp(48));
        dismiss.setOnClickListener(view -> {
            showCourseTip = false;
            tip.setVisibility(View.GONE);
        });
        tip.addView(dismiss, new LinearLayout.LayoutParams(-2, -2));
    }

    private void restoreScroll(){
        Integer scroll=model.state.get("scroll");if(scroll!=null)binding.scroll.post(()->{if(binding!=null)binding.scroll.scrollTo(0,scroll);});
    }
    private String conceptResultKey(){
        return model.state.get("graphResultKey")+"/concept";
    }
    private void showConceptOverview(){
        section(R.string.course_knowledge_map);
        ConceptOverview overview=new ConceptOverview(data);
        if(overview.nodes().isEmpty()){label(R.string.missing_content);return;}
        conceptGraph=new GraphView(requireContext());
        conceptGraph.setMinimumHeight(0);
        conceptGraph.setId(R.id.concept_map);
        overview.render(conceptGraph);
        attachGraph(conceptGraph,240,"conceptViewport");
        exploreGraph(conceptGraph, this::openNode);
        GraphExploration.connectConcepts(conceptGraph, data);
        actions(new int[]{R.string.fullscreen_concept_map,R.string.browse_concepts},()->{
            Bundle args=scope(data.course.id,null,null);
            args.putBoolean("conceptOverview",true);
            args.putBundle("viewport",model.state.get("fullConceptViewport"));
            args.putString("resultKey",conceptResultKey());
            go(R.id.fullscreen_graph_page,args);
        },()->{
            List<CourseData.Node> nodes=overview.nodes();
            GraphItemPicker.show(requireContext(), R.string.browse_concepts,
                    nodes.stream().map(n -> n.title).toArray(String[]::new),
                    index -> openNode(nodes.get(index).id));
        });
    }
    private void showLectureGraph(){
        section(R.string.lecture_map_title);
        LectureGraph lectures=new LectureGraph(requireContext(),data);
        graph=new GraphView(requireContext());
        graph.setId(R.id.lecture_map);
        lectures.render(graph,lectures.items());
        int screenHeight=getResources().getConfiguration().screenHeightDp;
        attachGraph(graph,Math.min(440,Math.max(260,screenHeight-180)),"viewport");
        exploreGraph(graph, id -> go(R.id.study, scope(data.course.id, id, null)));
        graphControls();
        if(lectures.hasConnections())button(R.string.lecture_connections,lectures::browseConnections);
        graphGuide();
    }
    private void searchBox(CourseData.Lecture lecture){
        TextInputEditText input=input(R.string.search_short,model.query(),false);input.setId(R.id.search_input);
        ((com.google.android.material.textfield.TextInputLayout)input.getParent().getParent()).setHint(getString(R.string.layout_scoped_search,lecture==null?data.course.code:getString(R.string.lecture_format,lecture.numberLabel(),lecture.title)));
        results=new LinearLayout(requireContext());results.setOrientation(LinearLayout.VERTICAL);content.addView(results);
        watch(input,q->{model.state.set("query",q);if(search!=null)handler.removeCallbacks(search);search=()->renderResults(q,lecture);handler.postDelayed(search,200);});renderResults(model.query(),lecture);
    }
    private void courseInformation(){
        courseDisclosure(R.string.course_info,"courseInfoExpanded",false,
                ()->infoRow(R.string.academic_period,(data.course.academicYear==null?getString(R.string.info_pending):data.course.academicYear)+(data.course.semester==null?"":" · "+data.course.semester)),
                ()->{
            divider();infoSection(R.string.teaching_staff);
            Set<String> staffNotes=new LinkedHashSet<>();
            for(int i=0;i<data.course.staff.size();i++){
                CourseData.Staff person=data.course.staff.get(i);
                staffBlock(person);
                if(person.note!=null&&!person.note.isBlank())staffNotes.add(person.note);
            }
            for(String note:staffNotes){TextView source=caption(note);source.setTextSize(12);source.setPadding(0,dp(2),0,dp(4));}
            divider();infoSection(R.string.timetable);
            for(int i=0;i<data.course.teachingInfo.size();i++){
                CourseData.Info info=data.course.teachingInfo.get(i);if(i>0)divider();
                infoRow("lecture".equals(info.kind)?R.string.lecture_arrangement:"lab_tutorial".equals(info.kind)?R.string.lab_arrangement:R.string.timetable,info.value==null?getString(R.string.timetable_pending):info.value);
            }
        });
        courseDisclosure(R.string.course_schedule,"courseScheduleExpanded",true,
                this::courseSchedulePreview,()->{
            divider();
            caption(getString(R.string.reference_schedule_notice));
            for(CourseData.Event event:data.events.stream().limit(3).collect(Collectors.toList())){text(event.title,15);caption(event.startAt!=null?java.time.OffsetDateTime.parse(event.startAt).format(java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy · HH:mm",Locale.ENGLISH)):event.dateOnly!=null?event.dateOnly:getString(R.string.time_unknown));divider();}
            button(R.string.view_course_schedule,()->go(R.id.schedule,scope(data.course.id,null,null)));
        });
        button(R.string.review_learning,()->go(R.id.review,null));
        disclosure(R.string.content_sources,()->card(()->{field(R.string.coverage,data.manifest.coverage.description);divider();field(R.string.course_version,data.course.courseVersionId);caption(data.course.description);button(R.string.sources,()->chooseSources(data.materials.stream().filter(m->"handbook".equals(m.kind)).map(m->source(m.id,1)).collect(Collectors.toList())));}));
    }
    private void courseSchedulePreview() {
        LinearLayout dates = new LinearLayout(requireContext());
        dates.setBaselineAligned(false);
        DateTimeFormatter monthAndYear = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);
        DateTimeFormatter fullDate = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);
        for (CourseData.Event event : data.events) {
            if (dates.getChildCount() == 3) break;
            if (!"active".equals(event.sourceStatus)) continue;
            LocalDate date = event.startAt != null ? OffsetDateTime.parse(event.startAt).toLocalDate()
                    : event.dateOnly != null ? LocalDate.parse(event.dateOnly) : null;
            if (date == null) continue;

            TextView tile = new TextView(requireContext());
            tile.setText(getString(R.string.course_schedule_date_tile,
                    date.getDayOfMonth(), date.format(monthAndYear)));
            tile.setContentDescription(getString(R.string.course_schedule_date_accessibility,
                    event.title, date.format(fullDate)));
            tile.setGravity(Gravity.CENTER);
            tile.setTextSize(13);
            tile.setTextColor(requireContext().getColor(R.color.course_info_title));
            tile.setBackgroundResource(R.drawable.bg_course_schedule_date);
            tile.setPadding(dp(4), dp(6), dp(4), dp(6));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -2, 1);
            if (dates.getChildCount() > 0) params.setMarginStart(dp(6));
            dates.addView(tile, params);
        }
        if (dates.getChildCount() > 0) content.addView(dates);
        else caption(getString(R.string.course_schedule_no_dates));
    }

    private void courseDisclosure(int label,String stateKey,boolean hideSummaryWhenExpanded,Runnable summary,Runnable details){
        card(()->{
            LinearLayout header=new LinearLayout(requireContext());
            header.setGravity(Gravity.CENTER_VERTICAL);
            header.setMinimumHeight(dp(48));
            header.setFocusable(true);
            header.setContentDescription(getString(label));
            ViewCompat.setAccessibilityHeading(header,true);
            android.util.TypedValue ripple=new android.util.TypedValue();
            requireContext().getTheme().resolveAttribute(android.R.attr.selectableItemBackground,ripple,true);
            header.setBackgroundResource(ripple.resourceId);
            content.addView(header);

            TextView title=new TextView(requireContext());
            title.setText(label);
            title.setTextSize(21);
            title.setTypeface(null,android.graphics.Typeface.BOLD);
            title.setTextColor(requireContext().getColor(R.color.course_info_title));
            title.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            header.addView(title,new LinearLayout.LayoutParams(0,-2,1));

            ImageView arrow=new ImageView(requireContext());
            arrow.setImageResource(R.drawable.ic_expand_more);
            arrow.setColorFilter(requireContext().getColor(R.color.course_info_accent));
            arrow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams arrowParams=new LinearLayout.LayoutParams(dp(24),dp(24));
            arrowParams.setMarginStart(dp(8));
            header.addView(arrow,arrowParams);

            LinearLayout parent=content;
            LinearLayout preview=new LinearLayout(requireContext());
            preview.setOrientation(LinearLayout.VERTICAL);
            parent.addView(preview);
            content=preview;
            try{summary.run();}finally{content=parent;}

            LinearLayout body=new LinearLayout(requireContext());
            body.setOrientation(LinearLayout.VERTICAL);
            parent.addView(body);
            content=body;
            try{details.run();}finally{content=parent;}

            java.util.function.Consumer<Boolean> update=animate->{
                boolean expanded=Boolean.TRUE.equals(model.state.get(stateKey));
                float rotation=expanded?180f:0f;
                if(animate&&binding!=null&&ValueAnimator.areAnimatorsEnabled()){
                    TransitionManager.endTransitions(binding.content);
                    TransitionManager.beginDelayedTransition(binding.content,new AutoTransition()
                            .setOrdering(TransitionSet.ORDERING_TOGETHER).setDuration(170));
                    arrow.animate().rotation(rotation).setDuration(170).start();
                }else{
                    arrow.setRotation(rotation);
                }
                preview.setVisibility(expanded && hideSummaryWhenExpanded ? View.GONE : View.VISIBLE);
                body.setVisibility(expanded?View.VISIBLE:View.GONE);
                ViewCompat.setStateDescription(header,getString(expanded?R.string.course_section_expanded:R.string.course_section_collapsed));
            };
            header.setOnClickListener(v->{
                model.state.set(stateKey,!Boolean.TRUE.equals(model.state.get(stateKey)));
                update.accept(true);
            });
            update.accept(false);
        });
    }
    private void infoSection(int label){
        TextView title=text(getString(label),13);title.setTypeface(android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL));
        title.setTextColor(requireContext().getColor(R.color.course_info_accent));title.setLetterSpacing(.03f);title.setPadding(0,dp(4),0,dp(10));
        androidx.core.view.ViewCompat.setAccessibilityHeading(title,true);
    }
    private void staffBlock(CourseData.Staff person){
        LinearLayout parent=content,block=new LinearLayout(requireContext());block.setOrientation(LinearLayout.VERTICAL);
        block.setBackgroundResource(R.drawable.bg_course_staff);block.setPadding(dp(12),dp(10),dp(12),dp(10));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,0,0,dp(10));parent.addView(block,lp);content=block;
        try{
            TextView name=text(person.value,15);name.setTypeface(android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL));
            name.setTextColor(requireContext().getColor(R.color.course_info_title));name.setPadding(0,0,0,dp(8));
            infoRow(R.string.office_hour,person.officeHour==null?null:person.officeHour.value==null?null:person.officeHour.value.replace("; ","\n"));
            infoRow(R.string.office,person.office==null?null:person.office.value);
        }finally{content=parent;}
    }
    private void infoRow(int label,String value){
        if(getResources().getConfiguration().fontScale>1.2f){
            TextView key=caption(getString(label));key.setTextSize(12);key.setPadding(0,dp(6),0,dp(2));
            TextView detail=text(value==null?getString(R.string.info_pending):value,14);detail.setPadding(0,0,0,dp(6));return;
        }
        LinearLayout line=new LinearLayout(requireContext());line.setGravity(android.view.Gravity.TOP);content.addView(line);
        TextView key=new TextView(requireContext());key.setText(label);key.setTextSize(12);key.setTextColor(requireContext().getColor(R.color.course_info_muted));key.setPadding(0,dp(5),dp(12),dp(5));line.addView(key,new LinearLayout.LayoutParams(dp(104),-2));
        TextView detail=new TextView(requireContext());detail.setText(value==null?getString(R.string.info_pending):value);detail.setTextSize(14);detail.setTextColor(requireContext().getColor(R.color.course_info_body));detail.setLineSpacing(dp(3),1.08f);detail.setPadding(0,dp(4),0,dp(5));line.addView(detail,new LinearLayout.LayoutParams(0,-2,1));
    }
    private void graphGuide(){disclosure(R.string.graph_guide,()->card(()->{caption(getString(R.string.graph_gestures));divider();field(R.string.prerequisite,getString(R.string.solid_arrow));field(R.string.related,getString(R.string.dashed_line));field(R.string.learning_order,getString(R.string.dash_dot_arrow));}));}
    private void renderResults(String query,CourseData.Lecture lecture){
        if(results==null)return;results.removeAllViews();if(query.isBlank())return;
        LinearLayout original=content;content=results;
        List<CourseData.Node> found=SearchEngine.search(data.nodes,data.course.courseVersionId,lecture==null?null:lecture.id,query);
        if(found.isEmpty())label(R.string.no_results);else rows(found.stream().map(this::nodeRow).collect(Collectors.toList()));
        content=original;
    }
    private void directory(CourseData.Lecture lecture){if(lecture!=null)section(R.string.directory);
        if(lecture==null)rows(data.lectures.stream().map(l->new Row(getString(R.string.lecture_format,l.numberLabel(),l.title),l.summary,()->go(R.id.study,scope(data.course.id,l.id,null)))).collect(Collectors.toList()));
        else rows(data.nodes.stream().filter(n->n.lectureId.equals(lecture.id)).map(this::nodeRow).collect(Collectors.toList()));
    }
    private Row nodeRow(CourseData.Node n){CourseData.Lecture l=data.lecture(n.lectureId);return new Row(n.title,n.summary,getString(R.string.lecture_format,l.numberLabel(),l.title),()->openNode(n.id));}
    private void openNode(String id){CourseData.Node n=data.node(id);if(n!=null&&!id.equals(arg("nodeId")))go(R.id.study,scope(data.course.id,n.lectureId,n.id));}
    private void renderNode(CourseData.Node n){
        text(getString(R.string.lecture_format,data.lecture(n.lectureId).numberLabel(),data.lecture(n.lectureId).title),15).setTextIsSelectable(false);
        List<GraphRules.Link> links=links();Set<String> neighbourhood=GraphRules.neighbours(n.id,links,model.depth());
        List<CourseData.Node> nodes=data.nodes.stream().filter(i->neighbourhood.contains(i.id)).collect(Collectors.toList());
        showNodes(nodes,n.id);
        int depth = model.depth();
        if (depth == 1) {
            actions(new int[]{R.string.fit_full_map,R.string.expand},graph::animateFocus,()->changeDepth(depth+1));
        } else {
            actions(new int[]{R.string.fit_full_map,R.string.expand,R.string.collapse},graph::animateFocus,
                    ()->changeDepth(depth+1),()->changeDepth(1));
        }
        graphGuide();
        card(()->{section(R.string.explanation);text(n.explanation,16);if(!n.examples.isEmpty()){divider();section(R.string.examples);for(String example:n.examples)text(example,15);}button(R.string.view_source,()->chooseSources(n.sources));});
        disclosure(R.string.explanation_source,()->caption(getString(R.string.editorial)));
        section(R.string.relations);
        for(CourseData.Edge e:data.edges)if(e.fromNodeId.equals(n.id)||e.toNodeId.equals(n.id)){
            String other=e.fromNodeId.equals(n.id)?e.toNodeId:e.fromNodeId;
            card(()->{caption(getString("prerequisite".equals(e.type)?R.string.prerequisite:"learning_order".equals(e.type)?R.string.learning_order:R.string.related));text(data.node(e.fromNodeId).title+" → "+data.node(e.toNodeId).title,16);text(e.reason,15);button(R.string.open_connected,()->openNode(other));
                button(R.string.report_connection,()->{Bundle b=scope(data.course.id,n.lectureId,n.id);b.putString("targetKind","preset_edge");b.putString("targetId",e.id);b.putString("courseVersionId",data.course.courseVersionId);go(R.id.feedback,b);});});
        }
        section(R.string.directory);rows(nodes.stream().map(this::nodeRow).collect(Collectors.toList()));
        button(R.string.personal,()->go(R.id.personal,scope(data.course.id,n.lectureId,n.id)));
        button(R.string.community,()->go(R.id.community,scope(data.course.id,n.lectureId,n.id)));
        learningPanel=new LinearLayout(requireContext());learningPanel.setOrientation(LinearLayout.VERTICAL);content.addView(learningPanel);learningControls(n);
        button(R.string.feedback,()->{Bundle b=scope(data.course.id,n.lectureId,n.id);b.putString("targetKind","preset_node");b.putString("targetId",n.id);b.putString("courseVersionId",data.course.courseVersionId);go(R.id.feedback,b);});
    }
    private void changeDepth(int depth) {
        model.state.set("depth", depth);
        model.state.remove("viewport");
        render();
    }
    private void learningControls(CourseData.Node n){
        LinearLayout panel=learningPanel;panel.removeAllViews();if(account==null||account.uid()==null){LinearLayout old=content;content=panel;button(R.string.sign_in,()->go(R.id.auth,null));content=old;return;}
        AccountSession.Token t=account;app().local().run(t,db->db.dao().record("learningState",n.id),row->{if(binding==null||learningPanel!=panel)return;ScheduleData.LearningState state=row==null?new ScheduleData.LearningState():app().local().gson.fromJson(row.payload,ScheduleData.LearningState.class);state.ownerUid=t.uid();state.courseVersionId=data.course.courseVersionId;state.targetId=n.id;
            LinearLayout old=content;content=panel;label(R.string.learning_marks);button(state.bookmarked?R.string.remove_bookmark:R.string.bookmark,()->{state.bookmarked=!state.bookmarked;saveLearning(t,state,n);});
            String[] values={"none","in_progress","stuck","review_later","completed"};String[] titles={getString(R.string.state_none),getString(R.string.state_in_progress),getString(R.string.state_stuck),getString(R.string.state_review),getString(R.string.state_completed)};int selected=Arrays.asList(values).indexOf(state.status);
            button(getString(R.string.learning_status,titles[Math.max(0,selected)]),()->new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.learning_marks).setSingleChoiceItems(titles,selected,(dialog,index)->{state.status=values[index];saveLearning(t,state,n);dialog.dismiss();}).setNegativeButton(R.string.cancel,null).show());content=old;
        },this::error);
    }
    private void saveLearning(AccountSession.Token t,ScheduleData.LearningState state,CourseData.Node n){state.updatedAt=System.currentTimeMillis();app().local().record(t,"learningState",n.id,state,()->{if(binding!=null)learningControls(n);},this::error);}
    private List<GraphRules.Link> links(){return data.edges.stream().map(e->new GraphRules.Link(e.fromNodeId,e.toNodeId,e.type)).collect(Collectors.toList());}
    private void showNodes(List<CourseData.Node> nodes,String selected){Set<String> ids=nodes.stream().map(n->n.id).collect(Collectors.toSet());showGraph(nodes.stream().map(n->new GraphView.Item(n.id,n.title,0,0)).collect(Collectors.toList()),links().stream().filter(l->ids.contains(l.from())&&ids.contains(l.to())).collect(Collectors.toList()),this::openNode);graph.setSelected(selected);}
    private void showGraph(List<GraphView.Item> items,List<GraphRules.Link> links,java.util.function.Consumer<String> action){
        graph=new GraphView(requireContext());
        graph.setGraph(items,links,false);
        attachGraph(graph,arg("nodeId")==null?280:220,"viewport");
        exploreGraph(graph, action);
        GraphExploration.connectConcepts(graph, data);
        graphControls();
    }
    private void exploreGraph(GraphView current, java.util.function.Consumer<String> action) {
        var focused = button("", () -> {});
        focused.setVisibility(View.GONE);
        GraphExploration.configure(current, focused, action, true);
    }
    private void attachGraph(GraphView current,int height,String viewportKey){
        content.addView(current,new LinearLayout.LayoutParams(-1,dp(height)));
        current.post(()->{
            Bundle viewport=model.state.get(viewportKey);
            if(viewport==null)current.focus();else current.viewport(viewport);
        });
    }
    private void graphControls(){
        GraphView current=graph;
        button(R.string.fullscreen_graph,()->{
            Bundle args=scope(data.course.id,arg("lectureId"),arg("nodeId"));
            args.putInt("depth",model.depth());
            args.putBundle("viewport",current.viewport());
            args.putString("resultKey",model.state.get("graphResultKey"));
            go(R.id.fullscreen_graph_page,args);
        });
    }
    private CourseData.Source source(String material,int page){CourseData.Source s=new CourseData.Source();s.materialId=material;s.pageNumber=page;return s;}
    private void chooseSources(List<CourseData.Source> sources){
        List<CourseData.Source> valid=sources.stream().filter(s->s.materialId!=null&&s.pageNumber!=null&&data.material(s.materialId)!=null&&data.material(s.materialId).pdfPath!=null).collect(Collectors.toList());
        if(valid.isEmpty()){message(R.string.missing_content);return;}
        if(valid.size()==1){openPdf(valid.get(0));return;}
        new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.select_source).setItems(valid.stream().map(s->getString(R.string.source_format,data.material(s.materialId).title,s.pageNumber)).toArray(String[]::new),(d,i)->openPdf(valid.get(i))).show();
    }
    private void openPdf(CourseData.Source source){Bundle b=scope(data.course.id,arg("lectureId"),arg("nodeId"));b.putString("materialId",source.materialId);b.putInt("page",source.pageNumber);go(R.id.reader,b);}
    private void capture(){if(model!=null&&binding!=null){model.state.set("scroll",binding.scroll.getScrollY());if(graph!=null)model.state.set("viewport",graph.viewport());if(conceptGraph!=null)model.state.set("conceptViewport",conceptGraph.viewport());if(data!=null&&account!=null&&account.uid()!=null){LearningPosition p=new LearningPosition();p.ownerUid=account.uid();p.courseId=data.course.id;p.courseVersionId=data.course.courseVersionId;p.lectureId=arg("lectureId");p.nodeId=arg("nodeId");p.mode=arg("mode");p.query=model.query();p.depth=model.depth();p.scroll=binding.scroll.getScrollY();p.viewport(model.state.get("viewport"));app().local().record(account,"recent",p.courseVersionId,p);}}}
    private void pauseTiming(){long now=SystemClock.elapsedRealtime();if(model!=null)model.nudge.pause(now);if(foreground>=0&&data!=null&&account!=null){app().local().statistics(account,data.course.courseVersionId+":"+arg("nodeId"),now-foreground,false);foreground=-1;}}
    @Override public void onResume(){super.onResume();handler.post(nudgeTick);if(data!=null)app().local().statistics(account,data.course.courseVersionId+":"+arg("nodeId"),0,true);}
    @Override public void onPause(){pauseTiming();handler.removeCallbacks(nudgeTick);capture();super.onPause();}
    @Override public void onStop(){capture();super.onStop();}
    @Override public void onSaveInstanceState(@NonNull Bundle out){capture();super.onSaveInstanceState(out);}
    @Override public void onDestroyView(){capture();handler.removeCallbacksAndMessages(null);graph=null;conceptGraph=null;results=null;showCourseTip=null;super.onDestroyView();}
}
