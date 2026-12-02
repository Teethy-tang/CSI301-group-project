package edu.xjtlu.csi301.fogmap.ui.schedule;

import android.Manifest;
import android.app.*;
import android.os.*;
import android.view.View;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.activity.result.contract.ActivityResultContracts;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import edu.xjtlu.csi301.fogmap.R;
import edu.xjtlu.csi301.fogmap.data.local.*;
import edu.xjtlu.csi301.fogmap.data.model.*;
import edu.xjtlu.csi301.fogmap.ui.ScreenFragment;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Collectors;

public final class ScheduleFragment extends ScreenFragment {
    private List<ScheduleData.Item> items=List.of();private boolean refreshing,refreshed;private ScheduleViewModel model;private LinearLayout eventList;
    private final androidx.activity.result.ActivityResultLauncher<String> permission=registerForActivityResult(new ActivityResultContracts.RequestPermission(),allowed->{app().alarms().reconcile();render();});
    @Override public void onViewCreated(@NonNull View view,Bundle state){super.onViewCreated(view,state);model=new androidx.lifecycle.ViewModelProvider(this).get(ScheduleViewModel.class);if(!model.state.contains("courseFilter"))model.state.set("courseFilter",arg("courseId")==null?"all":arg("courseId"));app().courses().state().observe(getViewLifecycleOwner(),s->{if(!s.loading()){load();if(!refreshed){refreshed=true;refresh();}}});app().session().state().observe(getViewLifecycleOwner(),t->{items=List.of();eventList=null;clear();label(R.string.loading);refreshing=false;load();});}
    @Override public void onDestroyView(){eventList=null;super.onDestroyView();}
    private void refresh(){if(refreshing)return;refreshing=true;app().schedule().refresh(ok->{refreshing=false;if(binding!=null)load();},e->{refreshing=false;if(binding!=null){label(R.string.source_cached);error(e);}});}
    private void load(){app().schedule().load(result->{if(binding==null)return;items=result;if(eventList!=null&&arg("eventId")==null)renderEvents();else render();},e->{if(binding!=null)error(e);});}
    private String time(ScheduleData.Item i){return i.time()!=null?Instant.ofEpochMilli(i.time()).atZone(ZoneId.of("Asia/Shanghai")).format(DateTimeFormatter.ofPattern("dd MMM yyyy · HH:mm z",Locale.ENGLISH)):i.dateOnly()!=null?i.dateOnly()+" · "+getString(R.string.time_unknown):getString(R.string.time_unknown);}
    private void render(){clear();eventList=null;
        if(arg("eventId")!=null){ScheduleData.Item item=items.stream().filter(i->i.id().equals(arg("eventId"))).findFirst().orElse(null);if(item==null){label(R.string.missing_content);return;}detail(item);return;}
        featureHeader(getString(R.string.schedule),R.string.style_schedule_intro,true);
        filters();
        button(R.string.new_event,()->{if(requireLogin())editPersonal(null);});
        eventList=new LinearLayout(requireContext());eventList.setOrientation(LinearLayout.VERTICAL);eventList.setId(R.id.schedule_results);content.addView(eventList);renderEvents();
        disclosure(R.string.schedule_help,()->{caption(getString(R.string.reminder_inexact));long checked=app().schedule().lastChecked();if(checked>0)caption(getString(R.string.source_refreshed,Instant.ofEpochMilli(checked).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd MMM yyyy · HH:mm z",Locale.ENGLISH))));else caption(getString(R.string.source_cached));button(R.string.refresh,this::refresh);});
    }
    private void filters(){
        card(()->{List<String> ids=new ArrayList<>(),labels=new ArrayList<>();ids.add("all");labels.add(getString(R.string.filter_all_courses));for(CourseData c:app().courses().state().getValue().courses()){ids.add(c.course.id);labels.add(c.course.code);}ids.add("none");labels.add(getString(R.string.no_course));
            Spinner course=new Spinner(requireContext());course.setId(R.id.schedule_course_filter);course.setMinimumHeight(dp(48));course.setContentDescription(getString(R.string.filter_course));course.setAdapter(new ArrayAdapter<>(requireContext(),android.R.layout.simple_spinner_dropdown_item,labels));course.setSelection(Math.max(0,ids.indexOf(model.course())));content.addView(course);
            course.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> p){}public void onItemSelected(AdapterView<?> p,View v,int position,long id){String next=ids.get(position);if(!Objects.equals(model.course(),next)){model.state.set("courseFilter",next);renderEvents();}}});
            String[] kinds={"all","assessment","teaching","personal"};int[] names={R.string.filter_all_events,R.string.filter_assessment,R.string.filter_teaching,R.string.filter_personal};
            Spinner category=new Spinner(requireContext());category.setMinimumHeight(dp(48));category.setContentDescription(getString(R.string.all_categories));
            category.setAdapter(new ArrayAdapter<>(requireContext(),android.R.layout.simple_spinner_dropdown_item,Arrays.stream(names).mapToObj(this::getString).collect(Collectors.toList())));
            category.setSelection(Math.max(0,Arrays.asList(kinds).indexOf(model.category())));content.addView(category);
            category.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> p){}public void onItemSelected(AdapterView<?> p,View v,int position,long id){String next=kinds[position];if(!Objects.equals(next,model.category())){model.state.set("categoryFilter",next);renderEvents();}}});
        });
    }
    private void tintFilter(com.google.android.material.button.MaterialButton button,boolean selected){button.setSelected(selected);button.setBackgroundTintList(android.content.res.ColorStateList.valueOf(selected?0xffe3eaf9:0xffffffff));button.setStrokeColor(android.content.res.ColorStateList.valueOf(selected?0xff4568ab:0xffe8e3dc));}
    private void renderEvents(){if(eventList==null)return;eventList.removeAllViews();LinearLayout parent=content;content=eventList;try{
        var visible=items.stream().filter(i->edu.xjtlu.csi301.fogmap.logic.schedule.ScheduleFilter.matches(i,model.course(),model.category())).collect(Collectors.toList());
        if(visible.isEmpty()){label(items.isEmpty()?R.string.empty_schedule:R.string.filter_no_results);if(!"all".equals(model.course())||!"all".equals(model.category()))button(R.string.filter_clear,()->{model.state.set("courseFilter","all");model.state.set("categoryFilter","all");render();});}
        long now=System.currentTimeMillis();
        var reference=visible.stream().filter(i->edu.xjtlu.csi301.fogmap.logic.schedule.SchedulePresentation.reference(i,now)).collect(Collectors.toList());
        for(var item:visible)if(!reference.contains(item))eventCard(item);
        if(!reference.isEmpty()){
            LinearLayout parentList=content,body=new LinearLayout(requireContext());body.setOrientation(LinearLayout.VERTICAL);
            boolean expanded=Boolean.TRUE.equals(model.state.get("referenceExpanded"));
            String title=getString(R.string.schedule_reference_dates)+" ("+reference.size()+")";
            var toggle=button(title+(expanded?"  -":"  +"),()->{});
            toggle.setOnClickListener(v->{boolean open=body.getVisibility()!=View.VISIBLE;body.setVisibility(open?View.VISIBLE:View.GONE);model.state.set("referenceExpanded",open);toggle.setText(title+(open?"  -":"  +"));});
            parentList.addView(body);content=body;try{caption(getString(R.string.schedule_reference_intro));for(var item:reference)eventCard(item);}finally{content=parentList;}
            body.setVisibility(expanded?View.VISIBLE:View.GONE);
        }
    }finally{content=parent;}}
    private void eventCard(ScheduleData.Item item){
        LinearLayout parent=content;
        card(()->{eventHeader(item);caption(item.courseId()==null?getString(R.string.no_course):item.courseId().toUpperCase(Locale.ROOT)).setTextIsSelectable(false);text(time(item),15).setTextIsSelectable(false);divider();caption(getString(!item.enabledCourse()?R.string.event_historical:item.preference().reminderEnabled?R.string.event_reminder_on:R.string.event_reminder_off)).setTextIsSelectable(false);});
        View card=parent.getChildAt(parent.getChildCount()-1);card.setClickable(true);card.setFocusable(true);card.setOnClickListener(v->{Bundle b=new Bundle();b.putString("eventId",item.id());go(R.id.schedule,b);});
    }
    private void eventHeader(ScheduleData.Item item){
        LinearLayout header=new LinearLayout(requireContext());header.setGravity(android.view.Gravity.TOP);content.addView(header);TextView title=new TextView(requireContext());title.setText(item.title());title.setTextColor(0xff173456);title.setTextSize(17);title.setLineSpacing(dp(3),1.05f);title.setTypeface(null,android.graphics.Typeface.BOLD);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        String state="cancelled".equals(item.sourceStatus())?"cancelled":item.preference().personalStatus;
        int label="cancelled".equals(state)?R.string.event_cancelled:"completed".equals(state)?R.string.event_completed:item.preference().conflict?R.string.event_conflict:!item.personal()&&!item.enabledCourse()?R.string.event_reference:edu.xjtlu.csi301.fogmap.logic.schedule.SchedulePresentation.past(item,System.currentTimeMillis())?R.string.event_past:R.string.event_active;
        int color=label==R.string.event_active?0xff237a4a:label==R.string.event_conflict?0xffa56413:0xff617187;
        TextView status=new TextView(requireContext());status.setText(label);status.setTextSize(12);status.setTextColor(color);status.setMaxWidth(dp(106));status.setPadding(dp(10),dp(3),0,0);android.graphics.drawable.GradientDrawable dot=new android.graphics.drawable.GradientDrawable();dot.setShape(android.graphics.drawable.GradientDrawable.OVAL);dot.setColor(color);dot.setBounds(0,0,dp(7),dp(7));status.setCompoundDrawablesRelative(dot,null,null,null);status.setCompoundDrawablePadding(dp(5));header.addView(status,new LinearLayout.LayoutParams(-2,-2));
    }
    private boolean requireLogin(){if(app().session().token().uid()!=null)return true;if(app().session().configured())go(R.id.auth,null);else message(R.string.cloud_missing);return false;}
    private void detail(ScheduleData.Item item){
        card(()->{eventHeader(item);divider();field(R.string.event_date,time(item));field(R.string.filter_course,item.courseId()==null?getString(R.string.no_course):item.courseId().toUpperCase(Locale.ROOT));field(R.string.event_source,getString(item.personal()?R.string.event_source_personal:R.string.event_source_course));if(!item.enabledCourse())caption(getString(R.string.event_historical));if(item.note()!=null&&!item.note().isBlank()){divider();field(R.string.note,item.note());}});
        if(item.source()!=null)disclosure(R.string.sources,()->{caption(getString(R.string.source_status,item.revision(),item.sourceStatus()));for(CourseData.Source source:item.source().sourceRefs){CourseData c=app().courses().get(item.courseId());CourseData.Material m=c==null?null:c.material(source.materialId);if(m!=null&&source.pageNumber!=null)button(getString(R.string.source_format,m.title,source.pageNumber),()->{Bundle b=scope(item.courseId(),null,null);b.putString("materialId",m.id);b.putInt("page",source.pageNumber);go(R.id.reader,b);});}});
        if(item.courseId()!=null)button(R.string.enter_learning,()->go(R.id.study,scope(item.courseId(),null,null)));
        if(app().session().token().uid()==null){button(R.string.sign_in,()->requireLogin());return;}
        if(item.preference().conflict){label(R.string.conflict_time);button(R.string.use_source,()->{item.preference().hasTimeOverride=false;item.preference().conflict=false;savePreference(item);});button(R.string.keep_override,()->{item.preference().conflict=false;savePreference(item);});}
        if(!app().alarms().permitted()&&Build.VERSION.SDK_INT>=33)button(R.string.notification_permission,()->permission.launch(Manifest.permission.POST_NOTIFICATIONS));
        button(R.string.reminder,()->new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.reminder).setItems(new String[]{getString(R.string.reminder_off),getString(R.string.lead_15),getString(R.string.lead_60),getString(R.string.lead_1440)},(d,index)->{item.preference().reminderEnabled=index!=0;item.preference().leadMinutes=new int[]{0,15,60,1440}[index];savePreference(item);}).show());
        button(R.string.complete,()->setStatus(item,"completed"));button(R.string.cancel_event,()->setStatus(item,"cancelled"));
        if(item.personal()){
            button(R.string.edit,()->app().local().run(app().session().token(),db->db.dao().record("personalEvent",item.id()),record->{if(binding!=null&&record!=null)editPersonal(app().local().gson.fromJson(record.payload,ScheduleData.PersonalEvent.class));},this::error));
            button(R.string.delete,()->new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.delete).setMessage(item.title()).setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.delete,(d,w)->app().local().run(app().session().token(),db->{db.dao().deleteRecord("personalEvent",item.id());db.dao().deleteRecord("eventPreference",item.id());return true;},ok->{app().alarms().reconcile();if(binding!=null)back();},this::error)).show());
        } else button(R.string.override_time,()->pickTime(item.time(),value->{item.preference().hasTimeOverride=true;item.preference().overrideStartAt=value;item.preference().conflict=false;savePreference(item);}));
        if(item.source()!=null){button(R.string.edit_note,()->{EditText field=new EditText(requireContext());field.setHint(R.string.note);field.setText(item.preference().note);new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.edit_note).setView(field).setNegativeButton(R.string.cancel,null).setPositiveButton(R.string.save,(dialog,which)->{item.preference().note=field.getText().toString();savePreference(item);}).show();});button(R.string.feedback,()->{Bundle b=new Bundle();b.putString("targetKind","course_event");b.putString("targetId",item.id());b.putString("courseVersionId",item.courseVersionId());go(R.id.feedback,b);});}
        var t=app().session().token();app().local().run(t,db->db.dao().record("suggestion",item.id()),row->{if(binding==null||row==null)return;ScheduleData.LearningState s=app().local().gson.fromJson(row.payload,ScheduleData.LearningState.class);CourseData c=app().courses().get(item.courseId());CourseData.Node n=c==null?null:c.node(s.targetId);if(n==null)return;label(R.string.suggested_review);button(n.title,()->go(R.id.study,scope(c.course.id,n.lectureId,n.id)));button(R.string.dismiss_note,()->app().local().record(t,"ignoredNote",s.targetId,true,()->message(R.string.saved),this::error));},this::error);
        label(R.string.reminder_inexact);
    }
    private void savePreference(ScheduleData.Item item){item.preference().baseSourceRevision=item.revision();if(item.source()!=null)edu.xjtlu.csi301.fogmap.logic.schedule.ScheduleRules.acceptSource(item.source(),item.preference());app().schedule().savePreference(app().session().token(),item.preference(),this::load,this::error);}
    private void setStatus(ScheduleData.Item item,String status){if(item.personal())app().local().run(app().session().token(),db->{LocalRecord r=db.dao().record("personalEvent",item.id());ScheduleData.PersonalEvent e=app().local().gson.fromJson(r.payload,ScheduleData.PersonalEvent.class);e.status=status;e.revision++;db.dao().putRecord(new LocalRecord("personalEvent",e.id,app().local().gson.toJson(e)));return true;},ok->{app().alarms().reconcile();load();},this::error);else {item.preference().personalStatus=status;savePreference(item);}}
    private void editPersonal(ScheduleData.PersonalEvent existing){ScheduleData.PersonalEvent event=existing==null?new ScheduleData.PersonalEvent():app().local().gson.fromJson(app().local().gson.toJson(existing),ScheduleData.PersonalEvent.class);event.ownerUid=app().session().token().uid();
        LinearLayout old=content,form=new LinearLayout(requireContext());form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(16),0,dp(16),0);content=form;TextInputEditText title=input(R.string.title,event.title,false),note=input(R.string.note,event.note,true);
        List<CourseData> courses=app().courses().state().getValue().courses();List<String> labels=new ArrayList<>();labels.add(getString(R.string.no_course));courses.forEach(c->labels.add(c.course.code));Spinner course=new Spinner(requireContext());course.setAdapter(new ArrayAdapter<>(requireContext(),android.R.layout.simple_spinner_dropdown_item,labels));for(int i=0;i<courses.size();i++)if(Objects.equals(courses.get(i).course.id,event.courseId))course.setSelection(i+1);form.addView(course);
        TextView when=text(event.startAt==null?getString(R.string.no_time):Instant.ofEpochMilli(event.startAt).atZone(ZoneId.of(event.zoneId)).toString(),16);
        button(R.string.set_time,()->pickTime(event.startAt,value->{event.startAt=value;when.setText(Instant.ofEpochMilli(value).atZone(ZoneId.of(event.zoneId)).toString());}));button(R.string.clear_time,()->{event.startAt=null;when.setText(R.string.no_time);});content=old;
        ScrollView scroll=new ScrollView(requireContext());scroll.addView(form);var dialog=new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.new_event).setView(scroll).setPositiveButton(R.string.save,null).setNegativeButton(R.string.cancel,null).create();dialog.setOnShowListener(v->dialog.getButton(-1).setOnClickListener(w->{event.title=title.getText().toString().trim();event.note=note.getText().toString();if(event.title.isEmpty()){title.setError(getString(R.string.required_title));return;}int index=course.getSelectedItemPosition();event.courseId=index==0?null:courses.get(index-1).course.id;event.courseVersionId=index==0?null:courses.get(index-1).course.courseVersionId;event.revision++;event.updatedAt=System.currentTimeMillis();app().local().run(app().session().token(),db->{db.dao().putRecord(new LocalRecord("personalEvent",event.id,app().local().gson.toJson(event)));return true;},ok->{dialog.dismiss();app().alarms().reconcile();load();},this::error);}));dialog.show();
    }
    private void pickTime(Long initial,Consumer<Long> chosen){ZonedDateTime now=(initial==null?Instant.now():Instant.ofEpochMilli(initial)).atZone(ZoneId.of("Asia/Shanghai"));new DatePickerDialog(requireContext(),(date,y,m,d)->new TimePickerDialog(requireContext(),(clock,h,min)->chosen.accept(ZonedDateTime.of(y,m+1,d,h,min,0,0,ZoneId.of("Asia/Shanghai")).toInstant().toEpochMilli()),now.getHour(),now.getMinute(),true).show(),now.getYear(),now.getMonthValue()-1,now.getDayOfMonth()).show();}
}
