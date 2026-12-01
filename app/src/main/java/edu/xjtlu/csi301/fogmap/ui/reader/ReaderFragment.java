package edu.xjtlu.csi301.fogmap.ui.reader;

import android.os.Bundle;
import android.view.View;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.lifecycle.ViewModelProvider;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import edu.xjtlu.csi301.fogmap.R;
import edu.xjtlu.csi301.fogmap.data.model.CourseData;
import edu.xjtlu.csi301.fogmap.data.model.LearningPosition;
import edu.xjtlu.csi301.fogmap.data.remote.AccountSession;
import edu.xjtlu.csi301.fogmap.ui.ScreenFragment;
import java.util.*;

public final class ReaderFragment extends ScreenFragment {
    private ReaderViewModel model;private PdfPageView pdf;private TextView pageLabel;private LinearLayout pageNodes;private CourseData data;private android.view.View retry;
    private AccountSession.Token account;
    @Override public void onViewCreated(@NonNull View view,Bundle state){super.onViewCreated(view,state);model=new ViewModelProvider(this).get(ReaderViewModel.class);
        account=app().session().token();
        if(!model.saved.contains("viewport")&&getArguments()!=null&&getArguments().containsKey("viewport"))model.saved.set("viewport",getArguments().getBundle("viewport"));
        app().courses().state().observe(getViewLifecycleOwner(),s->{data=app().courses().get(arg("courseId"));if(data==null)return;CourseData.Material m=data.material(arg("materialId"));if(m==null){clear();label(R.string.missing_content);return;}
            clear();featureHeader(m.title,R.string.style_reader_intro,false);pageLabel=label(R.string.loading);pageLabel.setId(R.id.page_label);pdf=new PdfPageView(requireContext());pdf.setId(R.id.pdf_view);pdf.viewport(model.saved.get("viewport"));android.content.res.Configuration configuration=getResources().getConfiguration();int height=Math.max(140,Math.min(380,(int)(configuration.screenHeightDp-300*configuration.fontScale)));content.addView(pdf,new LinearLayout.LayoutParams(-1,dp(height)));
            actions(new int[]{R.string.previous,R.string.jump,R.string.next},()->turn(-1),this::jump,()->turn(1));actions(new int[]{R.string.zoom_out,R.string.reset_zoom,R.string.zoom_in},()->pdf.zoom(1/1.5f),pdf::fit,()->pdf.zoom(1.5f));
            label(R.string.page_nodes);pageNodes=new LinearLayout(requireContext());pageNodes.setOrientation(LinearLayout.VERTICAL);content.addView(pageNodes);
            model.open(data,m,getArguments().getInt("page",1));
        });
        model.page.observe(getViewLifecycleOwner(),p->{if(pdf==null)return;if(retry!=null){content.removeView(retry);retry=null;}if(p.error()!=null){pageLabel.setText(getString(R.string.pdf_error,p.error()));retry=button(R.string.retry,()->model.open(data,data.material(arg("materialId")),p.number()));return;}pdf.bitmap(p.bitmap());pageLabel.setText(getString(R.string.page_format,p.number(),p.count()));pageNodes.removeAllViews();LinearLayout old=content;content=pageNodes;List<Row> rows=new ArrayList<>();for(CourseData.Node n:data.nodes)for(CourseData.Source src:n.sources)if(Objects.equals(src.materialId,arg("materialId"))&&Objects.equals(src.pageNumber,p.number())){rows.add(new Row(n.title,n.summary,()->go(R.id.study,scope(data.course.id,n.lectureId,n.id))));break;}rows(rows);content=old;});
    }
    private void turn(int delta){ReaderViewModel.Page p=model.page.getValue();if(p!=null&&p.error()==null&&p.number()+delta>=1&&p.number()+delta<=p.count()){pdf.fit();model.render(p.number()+delta);}}
    private void jump(){ReaderViewModel.Page p=model.page.getValue();if(p==null||p.count()==0)return;EditText field=new EditText(requireContext());field.setHint(R.string.page_number);field.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);field.setText(String.valueOf(p.number()));
        androidx.appcompat.app.AlertDialog d=new MaterialAlertDialogBuilder(requireContext()).setTitle(R.string.jump).setView(field).setPositiveButton(R.string.jump,null).setNegativeButton(R.string.cancel,null).create();d.setOnShowListener(v->d.getButton(-1).setOnClickListener(w->{try{int n=Integer.parseInt(field.getText().toString());if(n<1||n>p.count())throw new NumberFormatException();pdf.fit();model.render(n);d.dismiss();}catch(NumberFormatException e){field.setError(getString(R.string.invalid_page,p.count()));}}));d.show();}
    private void capture(){if(model!=null&&pdf!=null){model.saved.set("viewport",pdf.viewport());ReaderViewModel.Page page=model.page.getValue();if(data!=null&&page!=null&&page.error()==null&&account!=null&&account.uid()!=null){CourseData.Material m=data.material(arg("materialId"));LearningPosition p=new LearningPosition();p.ownerUid=account.uid();p.courseId=data.course.id;p.courseVersionId=data.course.courseVersionId;p.lectureId=arg("lectureId");p.nodeId=arg("nodeId");p.materialId=m.id;p.materialRevision=m.revision;p.pageNumber=page.number();p.viewport(pdf.viewport());app().local().record(account,"reading",p.courseVersionId+":"+p.materialId,p);}}}
    @Override public void onPause(){capture();super.onPause();}
    @Override public void onSaveInstanceState(@NonNull Bundle out){capture();super.onSaveInstanceState(out);}
    @Override public void onStop(){capture();super.onStop();}
    @Override public void onDestroyView(){capture();pdf=null;pageNodes=null;super.onDestroyView();}
}
