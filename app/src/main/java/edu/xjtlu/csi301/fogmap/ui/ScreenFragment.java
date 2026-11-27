package edu.xjtlu.csi301.fogmap.ui;

import android.os.Bundle;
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
    public ScreenFragment(){super(R.layout.fragment_screen);}
    @Override public void onAttach(@NonNull android.content.Context context){super.onAttach(context);application=(FogMapApp)context.getApplicationContext();}
    @Override public void onViewCreated(@NonNull View view,Bundle state){binding=FragmentScreenBinding.bind(view);content=binding.content;}
    protected FogMapApp app(){return application;}
    protected String arg(String key){return getArguments()==null?null:getArguments().getString(key);}
    protected void clear(){content.removeAllViews();}
    protected TextView text(CharSequence value,int sp){TextView t=new TextView(requireContext());t.setText(value);t.setTextSize(sp);t.setLineSpacing(dp(3),1.08f);t.setTextColor(0xff23374e);t.setPadding(0,dp(4),0,dp(8));t.setTextIsSelectable(true);content.addView(t);return t;}
    protected TextView heading(CharSequence value){TextView t=text(value,22);t.setTypeface(null,android.graphics.Typeface.BOLD);return t;}
    protected TextView label(int res){return text(getString(res),15);}
    protected TextView section(int res){TextView title=text(getString(res),17);title.setTypeface(null,android.graphics.Typeface.BOLD);title.setPadding(0,dp(12),0,dp(10));return title;}
    protected TextView caption(CharSequence value){TextView t=text(value,13);t.setTextColor(0xff617187);return t;}
    protected void divider(){View line=new View(requireContext());line.setBackgroundColor(0xffe4eaf2);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(1));lp.setMargins(0,dp(8),0,dp(8));content.addView(line,lp);}
    protected void card(Runnable render){LinearLayout parent=content;com.google.android.material.card.MaterialCardView card=new com.google.android.material.card.MaterialCardView(requireContext());card.setRadius(dp(16));card.setCardElevation(0);card.setStrokeWidth(dp(1));card.setStrokeColor(0xffdce4ef);card.setCardBackgroundColor(0xffffffff);LinearLayout body=new LinearLayout(requireContext());body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(16),dp(12),dp(16),dp(12));card.addView(body);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(4),0,dp(12));parent.addView(card,lp);content=body;try{render.run();}finally{content=parent;}}
    protected void field(int name,CharSequence value){caption(getString(name));text(value,15);}
    protected void disclosure(int title,Runnable render){LinearLayout parent=content;LinearLayout body=new LinearLayout(requireContext());body.setOrientation(LinearLayout.VERTICAL);MaterialButton toggle=button(getString(title)+"  +",()->{});toggle.setOnClickListener(v->{boolean expand=body.getVisibility()!=View.VISIBLE;body.setVisibility(expand?View.VISIBLE:View.GONE);toggle.setText(getString(title)+(expand?"  −":"  +"));});parent.addView(body);content=body;try{render.run();}finally{content=parent;}body.setVisibility(View.GONE);}

    protected MaterialButton button(int res,Runnable action){MaterialButton b=button(getString(res),action);if(res==R.string.save||res==R.string.publish||res==R.string.enter_learning||res==R.string.register||res==R.string.new_event){b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff275ba8));b.setTextColor(0xffffffff);}return b;}
    protected MaterialButton button(CharSequence title,Runnable action){MaterialButton b=new MaterialButton(requireContext(),null,com.google.android.material.R.attr.materialButtonOutlinedStyle);b.setText(title);b.setMinHeight(dp(48));b.setMaxLines(5);b.setTextSize(14);b.setCornerRadius(dp(12));b.setOnClickListener(v->action.run());LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(3),0,dp(5));content.addView(b,lp);return b;}
    protected void actions(int[] labels,Runnable... actions){LinearLayout row=new LinearLayout(requireContext());row.setOrientation(LinearLayout.HORIZONTAL);content.addView(row);for(int i=0;i<labels.length;i++){MaterialButton b=new MaterialButton(requireContext(),null,com.google.android.material.R.attr.materialButtonOutlinedStyle);b.setText(labels[i]);b.setMinHeight(dp(48));b.setTextSize(12);b.setPadding(dp(6),0,dp(6),0);b.setMaxLines(2);final Runnable action=actions[i];b.setOnClickListener(v->action.run());LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(2),0,dp(2),0);row.addView(b,lp);}}
    protected TextInputEditText input(int hint,String value,boolean multiline){
        TextInputLayout box=new TextInputLayout(requireContext());box.setHint(getString(hint));box.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        TextInputEditText e=new TextInputEditText(box.getContext());e.setText(value);e.setTextSize(16);e.setMinHeight(dp(56));
        e.setInputType(multiline?android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE:android.text.InputType.TYPE_CLASS_TEXT);
        if(multiline){e.setMinLines(3);e.setGravity(Gravity.TOP);}else e.setSingleLine(true);
        box.addView(e,new LinearLayout.LayoutParams(-1,-2));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(4),0,dp(12));content.addView(box,lp);return e;
    }
    protected void watch(EditText e,Consumer<String> consumer){e.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){consumer.accept(s.toString());}public void afterTextChanged(Editable e){}});}
    protected void go(int destination,Bundle args){((MainActivity)requireActivity()).navigate(destination,args);}
    protected void back(){NavHostFragment.findNavController(this).popBackStack();}
    protected Bundle scope(String courseId,String lectureId,String nodeId){Bundle b=new Bundle();b.putString("courseId",courseId);b.putString("lectureId",lectureId);b.putString("nodeId",nodeId);return b;}
    protected void message(int res){Toast.makeText(requireContext(),res,Toast.LENGTH_LONG).show();}
    protected void error(Throwable e){if(isAdded())text(getString(R.string.operation_error,e.getMessage()),16);}
    protected int dp(float value){return Math.round(value*getResources().getDisplayMetrics().density);}
    public record Row(String title,String detail,String metadata,Runnable action){public Row(String title,String detail,Runnable action){this(title,detail,"",action);}}
    protected RecyclerView rows(List<Row> data){
        RecyclerView list=new RecyclerView(requireContext());list.setLayoutManager(new LinearLayoutManager(requireContext()));list.setNestedScrollingEnabled(false);
        list.setAdapter(new RecyclerView.Adapter<RowHolder>(){
            @NonNull public RowHolder onCreateViewHolder(@NonNull ViewGroup p,int type){return new RowHolder(ItemRowBinding.inflate(getLayoutInflater(),p,false));}
            public void onBindViewHolder(@NonNull RowHolder h,int pos){Row row=data.get(pos);h.b.rowTitle.setText(row.title);h.b.rowDetail.setText(row.detail);h.b.rowDetail.setVisibility(row.detail==null||row.detail.isBlank()?View.GONE:View.VISIBLE);h.b.rowMeta.setText(row.metadata);h.b.rowMeta.setVisibility(row.metadata==null||row.metadata.isBlank()?View.GONE:View.VISIBLE);h.b.getRoot().setOnClickListener(v->row.action.run());h.b.getRoot().setFocusable(true);}
            public int getItemCount(){return data.size();}
        });content.addView(list,new LinearLayout.LayoutParams(-1,-2));return list;
    }
    private static class RowHolder extends RecyclerView.ViewHolder {final ItemRowBinding b;RowHolder(ItemRowBinding b){super(b.getRoot());this.b=b;}}
    @Override public void onDestroyView(){binding=null;content=null;super.onDestroyView();}
}
