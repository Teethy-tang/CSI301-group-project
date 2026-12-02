package edu.xjtlu.csi301.fogmap.ui.graph;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.os.Bundle;
import android.text.*;
import android.util.AttributeSet;
import android.view.*;
import edu.xjtlu.csi301.fogmap.R;
import edu.xjtlu.csi301.fogmap.logic.graph.GraphRules;
import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/** Shared deterministic Canvas graph, with no persistence or network work in drawing. */
public final class GraphView extends View {
    public static final class Item {
        public final String id,title,badge,topic;
        public float x,y;
        public Item(String id,String title,float x,float y){this(id,title,null,null);this.x=x;this.y=y;}
        public Item(String id,String title,String badge,String topic){this.id=id;this.title=title;this.badge=badge;this.topic=topic;}
    }
    public interface PositionListener {void moved(String id,float x,float y);}
    private List<Item> items=List.of();private List<GraphRules.Link> links=List.of();
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint textPaint=new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final ScaleGestureDetector detector;
    private float zoom=1,panX=14,panY=14,lastX,lastY,downX,downY;
    private ValueAnimator viewportAnimator;
    private float targetZoom;
    private String selected;private Item dragged;private boolean editing,moved,scaled;
    private Consumer<String> onSelect;private PositionListener onPosition;
    private Consumer<GraphRules.Link> onLinkSelect;
    private boolean lectureGraph,conceptOverview;
    private final Map<String,RectF> knowledgeGroups=new LinkedHashMap<>();
    private final Map<String,String> knowledgeGroupByNode=new HashMap<>();
    private final Map<String,StaticLayout> courseLabels=new HashMap<>();
    private final Map<String,Item> itemsById=new HashMap<>();
    private final float density, cornerRadius;
    private static final float WIDTH=168,HEIGHT=78;
    private float nodeWidth=WIDTH,nodeHeight=HEIGHT;
    private static final float LECTURE_WIDTH=132,LECTURE_HEIGHT=122,LECTURE_CENTER_Y=26;
    private static final float LECTURE_LABEL_MARGIN=8,LECTURE_LABEL_TOP=72;
    public GraphView(Context c){this(c,null);}
    public GraphView(Context c,AttributeSet a){super(c,a);density=getResources().getDisplayMetrics().density;setMinimumHeight((int)(260*density));setContentDescription(c.getString(R.string.graph_accessibility));
        cornerRadius = getResources().getDimension(R.dimen.fogmap_corner_radius) / density;
        setBackgroundColor(c.getColor(R.color.fogmap_graph_canvas));
        setOutlineProvider(new android.view.ViewOutlineProvider(){@Override public void getOutline(View view,Outline outline){outline.setRoundRect(0,0,view.getWidth(),view.getHeight(),cornerRadius*density);}});setClipToOutline(true);

        detector=new ScaleGestureDetector(c,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            @Override public boolean onScale(ScaleGestureDetector d){
                zoomAt(zoom*d.getScaleFactor(),d.getFocusX()/density,d.getFocusY()/density,false);
                scaled=true;
                return true;
            }
        });
    }
    public void setGraph(List<Item> items,List<GraphRules.Link> links,boolean keepPositions){
        lectureGraph=false;
        conceptOverview=false;
        nodeWidth=WIDTH;
        nodeHeight=HEIGHT;
        setItems(items,links);
        if(!keepPositions){Map<String,Integer> layers=GraphRules.layers(items.stream().map(i->i.id).collect(Collectors.toList()),links);Map<Integer,Integer> columns=new HashMap<>();for(Item i:items){int layer=layers.get(i.id);int col=columns.getOrDefault(layer,0);i.x=col*(WIDTH+24);i.y=layer*(HEIGHT+48);columns.put(layer,col+1);}}
        invalidate();
    }
    public void setCourseKnowledgeGraph(List<Item> items,List<GraphRules.Link> links,Map<String,List<Item>> groups){
        lectureGraph=false;
        conceptOverview=true;
        nodeWidth=116;
        nodeHeight=Math.max(62,54*getResources().getConfiguration().fontScale);
        setItems(items,links);
        float x=0,y=0,rowHeight=0;
        int column=0;
        for(Map.Entry<String,List<Item>> group:groups.entrySet()){
            List<Item> members=group.getValue();
            int rows=(members.size()+1)/2;
            float width=2*nodeWidth+36,height=50+rows*(nodeHeight+16);
            knowledgeGroups.put(group.getKey(),new RectF(x,y,x+width,y+height));
            for(int i=0;i<members.size();i++){
                Item item=members.get(i);
                knowledgeGroupByNode.put(item.id,group.getKey());
                item.x=x+12+i%2*(nodeWidth+12);
                item.y=y+42+i/2*(nodeHeight+16);
            }
            x+=width+28;
            rowHeight=Math.max(rowHeight,height);
            if(++column==3){
                column=0;
                x=0;
                y+=rowHeight+28;
                rowHeight=0;
            }
        }
        setContentDescription(getContext().getString(R.string.full_knowledge_map_accessibility));
        invalidate();
    }
    public void setConceptOverview(List<Item> items,List<GraphRules.Link> links){
        lectureGraph=false;
        conceptOverview=true;
        nodeWidth=110;
        nodeHeight=Math.max(58,52*getResources().getConfiguration().fontScale);
        setItems(items,links);
        Map<String,Integer> levels=GraphRules.layers(items.stream().map(item->item.id).collect(Collectors.toList()),links);
        Map<Integer,List<Item>> rows=new TreeMap<>();
        for(Item item:items)rows.computeIfAbsent(levels.get(item.id),ignored->new ArrayList<>()).add(item);
        float y=0;
        for(List<Item> layer:rows.values()){
            for(int start=0;start<layer.size();start+=3){
                int count=Math.min(3,layer.size()-start);
                float inset=start==0?(3-count)*(nodeWidth+16)/2:0;
                for(int col=0;col<count;col++){
                    Item item=layer.get(start+col);
                    item.x=inset+col*(nodeWidth+16);
                    item.y=y;
                }
                y+=nodeHeight+28;
            }
        }
        setContentDescription(getContext().getString(R.string.concept_map_accessibility));
        invalidate();
    }
    public void setLectureGraph(List<Item> items,List<GraphRules.Link> links){
        lectureGraph=true;
        setItems(items,links);
        float radius=items.size()==1?0:Math.max(116,items.size()*160f/(2*(float)Math.PI));
        for(int i=0;i<items.size();i++){
            double angle=items.size()==2?i*Math.PI:2*Math.PI*i/items.size()-Math.PI/2;
            Item item=items.get(i);
            item.x=(float)Math.cos(angle)*radius;
            item.y=(float)Math.sin(angle)*radius;
        }
        setContentDescription(getContext().getString(R.string.lecture_graph_accessibility));
        invalidate();
    }
    private void setItems(List<Item> items,List<GraphRules.Link> links){
        this.items=items;
        this.links=links;
        itemsById.clear();
        knowledgeGroups.clear();
        knowledgeGroupByNode.clear();
        courseLabels.clear();
        for(Item item:items)itemsById.put(item.id,item);
    }
    public void setSelected(String id){selected=id;invalidate();}
    public void setOnSelect(Consumer<String> select){onSelect=select;}
    public void setOnLinkSelect(Consumer<GraphRules.Link> select){onLinkSelect=select;}
    public void setEditing(boolean value,PositionListener listener){editing=value;onPosition=listener;}
    public void focus(){fitToGraph(false);}
    public void animateFocus(){fitToGraph(true);}
    private void fitToGraph(boolean animate){
        if(items.isEmpty())return;
        float minX=Float.MAX_VALUE,minY=Float.MAX_VALUE,maxX=-Float.MAX_VALUE,maxY=-Float.MAX_VALUE;
        float width=lectureGraph?LECTURE_WIDTH:nodeWidth,height=lectureGraph?LECTURE_HEIGHT:nodeHeight;
        for(Item i:items){
            float horizontalMargin=lectureGraph?LECTURE_LABEL_MARGIN:0;
            minX=Math.min(minX,i.x-horizontalMargin);
            minY=Math.min(minY,lectureGraph&&labelAbove(i)?i.y-LECTURE_LABEL_TOP:i.y);
            maxX=Math.max(maxX,i.x+width+horizontalMargin);
            maxY=Math.max(maxY,i.y+height);
        }
        for(RectF group:knowledgeGroups.values()){
            minX=Math.min(minX,group.left);minY=Math.min(minY,group.top);
            maxX=Math.max(maxX,group.right);maxY=Math.max(maxY,group.bottom);
        }
        float fit=Math.max(minimumZoom(),Math.min(1.1f,Math.min((getWidth()/density-28)/(maxX-minX),(getHeight()/density-28)/(maxY-minY))));
        if(lectureGraph||conceptOverview){
            moveViewport(fit,(getWidth()/density-(minX+maxX)*fit)/2,
                    (getHeight()/density-(minY+maxY)*fit)/2,animate);
        }else{
            moveViewport(fit,14-minX*fit,14-minY*fit,animate);
        }
    }
    public void zoomIn(){zoomFromButton(1.35f);}
    public void zoomOut(){zoomFromButton(1/1.35f);}
    private void zoomFromButton(float factor){
        float start=viewportAnimator!=null&&viewportAnimator.isRunning()?targetZoom:zoom;
        zoomAt(start*factor,getWidth()/(2*density),getHeight()/(2*density),true);
    }
    public void focusCourseForReading(){
        focus();
        if(knowledgeGroups.isEmpty()||zoom>=1)return;
        RectF firstGroup=knowledgeGroups.values().iterator().next();
        applyViewport(1,14-firstGroup.left,14-firstGroup.top);
    }
    private void zoomAt(float requestedZoom,float x,float y,boolean animate){
        float next=Math.max(minimumZoom(),Math.min(3.5f,requestedZoom));
        moveViewport(next,x-(x-panX)*next/zoom,y-(y-panY)*next/zoom,animate);
    }
    private void moveViewport(float nextZoom,float nextX,float nextY,boolean animate){
        stopViewportAnimation();
        if(!animate||!isAttachedToWindow()||!ValueAnimator.areAnimatorsEnabled()
                ||(zoom==nextZoom&&panX==nextX&&panY==nextY)){
            applyViewport(nextZoom,nextX,nextY);
            return;
        }
        float previousZoom=zoom,previousX=panX,previousY=panY;
        targetZoom=nextZoom;
        viewportAnimator=ValueAnimator.ofFloat(0f,1f);
        viewportAnimator.setDuration(190);
        viewportAnimator.setInterpolator(new android.view.animation.DecelerateInterpolator());
        viewportAnimator.addUpdateListener(animation->{
            float fraction=animation.getAnimatedFraction();
            applyViewport(previousZoom+(nextZoom-previousZoom)*fraction,
                    previousX+(nextX-previousX)*fraction,previousY+(nextY-previousY)*fraction);
        });
        viewportAnimator.start();
    }
    private void stopViewportAnimation(){
        if(viewportAnimator!=null){
            viewportAnimator.cancel();
            viewportAnimator=null;
        }
    }
    private void applyViewport(float scale,float x,float y){
        zoom=scale;
        panX=x;
        panY=y;
        invalidate();
    }
    private float minimumZoom(){return knowledgeGroups.isEmpty()?.3f:.1f;}
    public Bundle viewport(){
        Bundle b=new Bundle();
        b.putFloat("zoom",zoom);b.putFloat("x",panX);b.putFloat("y",panY);
        if(lectureGraph||conceptOverview){
            b.putFloat("width",getWidth()/density);
            b.putFloat("height",getHeight()/density);
        }
        return b;
    }
    public void viewport(Bundle b){
        if(b==null)return;
        stopViewportAnimation();
        zoom=b.getFloat("zoom",1);panX=b.getFloat("x",14);panY=b.getFloat("y",14);
        if((lectureGraph||conceptOverview)&&b.containsKey("width")&&getWidth()>0&&getHeight()>0){
            panX+=(getWidth()/density-b.getFloat("width"))/2;
            panY+=(getHeight()/density-b.getFloat("height"))/2;
        }
        invalidate();
    }
    @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);canvas.save();canvas.scale(density,density);canvas.translate(panX,panY);canvas.scale(zoom,zoom);
        if(lectureGraph){drawLectureGraph(canvas);canvas.restore();return;}
        drawKnowledgeGroups(canvas);
        paint.setStrokeWidth(1.6f);
        for(GraphRules.Link link:links){Item a=itemsById.get(link.from()),b=itemsById.get(link.to());if(a==null||b==null)continue;
            boolean differentGroups=!Objects.equals(knowledgeGroupByNode.get(link.from()),knowledgeGroupByNode.get(link.to()));
            paint.setStyle(Paint.Style.STROKE);paint.setColor(differentGroups?0x88647996:0xff647996);paint.setPathEffect("related".equals(link.type())?new DashPathEffect(new float[]{6,5},0):"learning_order".equals(link.type())?new DashPathEffect(new float[]{12,4,2,4},0):null);
            float ax=a.x+nodeWidth/2,ay=a.y+nodeHeight/2,bx=b.x+nodeWidth/2,by=b.y+nodeHeight/2;
            float dx=bx-ax,dy=by-ay;float r=1/Math.max(Math.abs(dx)/(nodeWidth/2),Math.abs(dy)/(nodeHeight/2));float ex=bx-dx*r,ey=by-dy*r;
            canvas.drawLine(ax,ay,ex,ey,paint);
            if(!"related".equals(link.type())) {paint.setPathEffect(null);double angle=Math.atan2(dy,dx);canvas.drawLine(ex,ey,ex-(float)Math.cos(angle-.5)*10,ey-(float)Math.sin(angle-.5)*10,paint);canvas.drawLine(ex,ey,ex-(float)Math.cos(angle+.5)*10,ey-(float)Math.sin(angle+.5)*10,paint);}
        }
        paint.setPathEffect(null);
        Rect clip=canvas.getClipBounds();
        RectF bounds=new RectF();
        for(Item i:items){boolean active=i.id.equals(selected);bounds.set(i.x,i.y,i.x+nodeWidth,i.y+nodeHeight);
            if(bounds.right<clip.left||bounds.left>clip.right||bounds.bottom<clip.top||bounds.top>clip.bottom)continue;
            paint.setStyle(Paint.Style.FILL);paint.setColor(active?0xff4568ab:0xffffffff);canvas.drawRoundRect(bounds,cornerRadius,cornerRadius,paint);paint.setStyle(Paint.Style.STROKE);paint.setColor(active?0xff173d72:0xffbec9da);canvas.drawRoundRect(bounds,cornerRadius,cornerRadius,paint);
            textPaint.setColor(active?Color.WHITE:0xff263449);textPaint.setTextSize((conceptOverview?13:14)*getResources().getConfiguration().fontScale);textPaint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
            String title=conceptOverview?i.topic:i.title;
            int padding=conceptOverview?5:10;
            int textWidth=(int)nodeWidth-2*padding;
            StaticLayout layout=knowledgeGroups.isEmpty()?nodeLabel(title,textPaint,textWidth)
                    :courseLabels.computeIfAbsent(i.id,ignored->nodeLabel(title,new TextPaint(textPaint),textWidth));
            canvas.save();canvas.translate(i.x+padding,i.y+(nodeHeight-layout.getHeight())/2);layout.draw(canvas);canvas.restore();
        }canvas.restore();
    }
    private StaticLayout nodeLabel(String title,TextPaint paint,int width){
        return StaticLayout.Builder.obtain(title,0,title.length(),paint,width)
                .setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(false)
                .setMaxLines(3).setEllipsize(TextUtils.TruncateAt.END).build();
    }
    private void drawKnowledgeGroups(Canvas canvas){
        paint.setPathEffect(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xffe3eaf9);
        textPaint.setTextSize(24*getResources().getConfiguration().fontScale);
        textPaint.setColor(0xff263449);
        textPaint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        for(Map.Entry<String,RectF> group:knowledgeGroups.entrySet()){
            RectF bounds=group.getValue();
            canvas.drawRoundRect(bounds,cornerRadius,cornerRadius,paint);
            canvas.drawText(group.getKey(),bounds.left+12,bounds.top+30,textPaint);
        }
    }
    private void drawLectureGraph(Canvas canvas){
        float radius=lectureRadius();
        float fontScale=getResources().getConfiguration().fontScale;
        paint.setPathEffect(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(2,1.15f/zoom));
        for(GraphRules.Link link:links){
            Item from=itemsById.get(link.from()),to=itemsById.get(link.to());
            if(from==null||to==null)continue;
            paint.setColor(link.from().equals(selected)||link.to().equals(selected)?0xff527fba:0xff8ba1c0);
            canvas.drawLine(from.x+LECTURE_WIDTH/2,from.y+LECTURE_CENTER_Y,
                    to.x+LECTURE_WIDTH/2,to.y+LECTURE_CENTER_Y,paint);
        }
        for(Item item:items){
            float x=item.x+LECTURE_WIDTH/2,y=item.y+LECTURE_CENTER_Y;
            boolean active=item.id.equals(selected);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(active?0xff4568ab:Color.WHITE);
            canvas.drawCircle(x,y,radius,paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(active?0xff173d72:0xff7891b3);
            canvas.drawCircle(x,y,radius,paint);
            textPaint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
            textPaint.setTextSize(Math.max(16,11/zoom)*fontScale);
            textPaint.setColor(active?Color.WHITE:0xff263449);
            canvas.drawText(item.badge,x-textPaint.measureText(item.badge)/2,
                    y-(textPaint.ascent()+textPaint.descent())/2,textPaint);
            textPaint.setColor(0xff263449);
            textPaint.setTextSize(Math.max(16,10/zoom)*fontScale);
            StaticLayout topic=StaticLayout.Builder.obtain(item.topic,0,item.topic.length(),textPaint,(int)(LECTURE_WIDTH+2*LECTURE_LABEL_MARGIN))
                    .setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(false)
                    .setMaxLines(2).setEllipsize(TextUtils.TruncateAt.END).build();
            canvas.save();
            canvas.translate(item.x-LECTURE_LABEL_MARGIN,labelAbove(item)?y-radius-6-topic.getHeight():y+radius+6);
            topic.draw(canvas);
            canvas.restore();
        }
    }
    private float lectureRadius(){
        return Math.min(LECTURE_WIDTH/3,Math.max(28,15/zoom));
    }
    private boolean labelAbove(Item item){
        return item.y<-1;
    }
    private Item hit(float x,float y){
        float gx=(x/density-panX)/zoom,gy=(y/density-panY)/zoom;
        for(int index=items.size()-1;index>=0;index--){
            Item item=items.get(index);
            if(lectureGraph){
                // Keep adjacent links selectable when a large lecture map is fitted to the phone.
                float radius=Math.min(LECTURE_WIDTH/3,Math.max(lectureRadius(),24/zoom));
                float circleY=item.y+LECTURE_CENTER_Y,circleRadius=lectureRadius();
                boolean onLabel=labelAbove(item)?gy>=item.y-LECTURE_LABEL_TOP&&gy<=circleY-circleRadius-6
                        :gy>=circleY+circleRadius+6&&gy<=item.y+LECTURE_HEIGHT;
                if(Math.hypot(gx-item.x-LECTURE_WIDTH/2,gy-item.y-LECTURE_CENTER_Y)<=radius
                        || (gx>=item.x-LECTURE_LABEL_MARGIN&&gx<=item.x+LECTURE_WIDTH+LECTURE_LABEL_MARGIN&&onLabel))return item;
            }else if(gx>=item.x&&gx<=item.x+nodeWidth&&gy>=item.y&&gy<=item.y+nodeHeight)return item;
        }
        return null;
    }
    private void selectLectureConnection(float x,float y){
        if(!lectureGraph||onLinkSelect==null)return;
        float gx=(x/density-panX)/zoom,gy=(y/density-panY)/zoom;
        float closest=16/zoom;
        GraphRules.Link selectedLink=null;
        for(GraphRules.Link link:links){
            Item from=itemsById.get(link.from()),to=itemsById.get(link.to());
            float dx=to.x-from.x,dy=to.y-from.y;
            float startX=from.x+LECTURE_WIDTH/2,startY=from.y+LECTURE_CENTER_Y;
            float fraction=Math.max(0,Math.min(1,((gx-startX)*dx+(gy-startY)*dy)/(dx*dx+dy*dy)));
            float distance=(float)Math.hypot(gx-startX-fraction*dx,gy-startY-fraction*dy);
            if(distance<closest){closest=distance;selectedLink=link;}
        }
        if(selectedLink!=null)onLinkSelect.accept(selectedLink);
    }
    @Override public boolean onTouchEvent(android.view.MotionEvent e){
        if(e.getActionMasked()==MotionEvent.ACTION_DOWN)stopViewportAnimation();
        detector.onTouchEvent(e);
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN -> {getParent().requestDisallowInterceptTouchEvent(true);lastX=downX=e.getX();lastY=downY=e.getY();dragged=editing?hit(e.getX(),e.getY()):null;moved=false;scaled=false;return true;}
            case MotionEvent.ACTION_MOVE -> {if(Math.hypot(e.getX()-downX,e.getY()-downY)>8*density)moved=true;if(!detector.isInProgress()&&e.getPointerCount()==1){float dx=(e.getX()-lastX)/density,dy=(e.getY()-lastY)/density;if(dragged!=null){dragged.x+=dx/zoom;dragged.y+=dy/zoom;}else{panX+=dx;panY+=dy;}invalidate();}lastX=e.getX();lastY=e.getY();return true;}
            case MotionEvent.ACTION_UP -> {if(dragged!=null&&moved&&onPosition!=null)onPosition.moved(dragged.id,dragged.x,dragged.y);if(!moved&&!scaled){Item i=hit(e.getX(),e.getY());if(i!=null&&onSelect!=null)onSelect.accept(i.id);else if(i==null)selectLectureConnection(e.getX(),e.getY());performClick();}dragged=null;getParent().requestDisallowInterceptTouchEvent(false);return true;}
            case MotionEvent.ACTION_CANCEL -> {dragged=null;getParent().requestDisallowInterceptTouchEvent(false);return true;}
        }return true;
    }
    @Override protected void onDetachedFromWindow(){
        stopViewportAnimation();
        super.onDetachedFromWindow();
    }
    @Override public boolean performClick(){super.performClick();return true;}
}
