package edu.xjtlu.csi301.fogmap.ui.graph;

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
        public final String id,title;
        public float x,y;
        public Item(String id,String title,float x,float y){this.id=id;this.title=title;this.x=x;this.y=y;}
    }
    public interface PositionListener {void moved(String id,float x,float y);}
    private List<Item> items=List.of();private List<GraphRules.Link> links=List.of();
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint textPaint=new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final ScaleGestureDetector detector;
    private float zoom=1,panX=14,panY=14,lastX,lastY,downX,downY;
    private String selected;private Item dragged;private boolean editing,moved,scaled;
    private Consumer<String> onSelect;private PositionListener onPosition;
    private final float density;
    private static final float WIDTH=168,HEIGHT=78;
    public GraphView(Context c){this(c,null);}
    public GraphView(Context c,AttributeSet a){super(c,a);density=getResources().getDisplayMetrics().density;setMinimumHeight((int)(260*density));setContentDescription(c.getString(R.string.graph_accessibility));
        detector=new ScaleGestureDetector(c,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
            @Override public boolean onScale(ScaleGestureDetector d){float old=zoom;zoom=Math.max(.3f,Math.min(3.5f,zoom*d.getScaleFactor()));float fx=d.getFocusX()/density,fy=d.getFocusY()/density;panX=fx-(fx-panX)*zoom/old;panY=fy-(fy-panY)*zoom/old;scaled=true;invalidate();return true;}
        });
    }
    public void setGraph(List<Item> items,List<GraphRules.Link> links,boolean keepPositions){
        this.items=items;this.links=links;
        if(!keepPositions){Map<String,Integer> layers=GraphRules.layers(items.stream().map(i->i.id).collect(Collectors.toList()),links);Map<Integer,Integer> columns=new HashMap<>();for(Item i:items){int layer=layers.get(i.id);int col=columns.getOrDefault(layer,0);i.x=col*(WIDTH+24);i.y=layer*(HEIGHT+48);columns.put(layer,col+1);}}
        invalidate();
    }
    public void setSelected(String id){selected=id;invalidate();}
    public void setOnSelect(Consumer<String> select){onSelect=select;}
    public void setEditing(boolean value,PositionListener listener){editing=value;onPosition=listener;}
    public void focus(){
        if(items.isEmpty())return;
        float minX=Float.MAX_VALUE,minY=Float.MAX_VALUE,maxX=-Float.MAX_VALUE,maxY=-Float.MAX_VALUE;
        for(Item i:items){minX=Math.min(minX,i.x);minY=Math.min(minY,i.y);maxX=Math.max(maxX,i.x+WIDTH);maxY=Math.max(maxY,i.y+HEIGHT);}
        zoom=Math.max(.3f,Math.min(1.1f,Math.min((getWidth()/density-28)/(maxX-minX),(getHeight()/density-28)/(maxY-minY))));
        panX=14-minX*zoom;panY=14-minY*zoom;invalidate();
    }
    public Bundle viewport(){Bundle b=new Bundle();b.putFloat("zoom",zoom);b.putFloat("x",panX);b.putFloat("y",panY);return b;}
    public void viewport(Bundle b){if(b!=null){zoom=b.getFloat("zoom",1);panX=b.getFloat("x",14);panY=b.getFloat("y",14);invalidate();}}
    @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);canvas.drawColor(0xffeef3fa);canvas.save();canvas.scale(density,density);canvas.translate(panX,panY);canvas.scale(zoom,zoom);
        Map<String,Item> byId=new HashMap<>();for(Item i:items)byId.put(i.id,i);
        paint.setStrokeWidth(1.6f);
        for(GraphRules.Link link:links){Item a=byId.get(link.from()),b=byId.get(link.to());if(a==null||b==null)continue;
            paint.setStyle(Paint.Style.STROKE);paint.setColor(0xff647996);paint.setPathEffect("related".equals(link.type())?new DashPathEffect(new float[]{6,5},0):"learning_order".equals(link.type())?new DashPathEffect(new float[]{12,4,2,4},0):null);
            float ax=a.x+WIDTH/2,ay=a.y+HEIGHT/2,bx=b.x+WIDTH/2,by=b.y+HEIGHT/2;
            float dx=bx-ax,dy=by-ay;float r=1/Math.max(Math.abs(dx)/(WIDTH/2),Math.abs(dy)/(HEIGHT/2));float ex=bx-dx*r,ey=by-dy*r;
            canvas.drawLine(ax,ay,ex,ey,paint);
            if(!"related".equals(link.type())) {paint.setPathEffect(null);double angle=Math.atan2(dy,dx);canvas.drawLine(ex,ey,ex-(float)Math.cos(angle-.5)*10,ey-(float)Math.sin(angle-.5)*10,paint);canvas.drawLine(ex,ey,ex-(float)Math.cos(angle+.5)*10,ey-(float)Math.sin(angle+.5)*10,paint);}
        }
        paint.setPathEffect(null);
        for(Item i:items){boolean active=i.id.equals(selected);RectF rect=new RectF(i.x,i.y,i.x+WIDTH,i.y+HEIGHT);paint.setStyle(Paint.Style.FILL);paint.setColor(active?0xff275ba8:0xffffffff);canvas.drawRoundRect(rect,12,12,paint);paint.setStyle(Paint.Style.STROKE);paint.setColor(active?0xff173d72:0xffacbdd4);canvas.drawRoundRect(rect,12,12,paint);
            textPaint.setColor(active?Color.WHITE:0xff173456);textPaint.setTextSize(14*getResources().getConfiguration().fontScale);textPaint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
            StaticLayout layout=StaticLayout.Builder.obtain(i.title,0,i.title.length(),textPaint,(int)WIDTH-20).setAlignment(Layout.Alignment.ALIGN_CENTER).setIncludePad(false).setMaxLines(3).setEllipsize(TextUtils.TruncateAt.END).build();
            canvas.save();canvas.translate(i.x+10,i.y+(HEIGHT-layout.getHeight())/2);layout.draw(canvas);canvas.restore();
        }canvas.restore();
    }
    private Item hit(float x,float y){float gx=(x/density-panX)/zoom,gy=(y/density-panY)/zoom;for(int n=items.size()-1;n>=0;n--){Item i=items.get(n);if(gx>=i.x&&gx<=i.x+WIDTH&&gy>=i.y&&gy<=i.y+HEIGHT)return i;}return null;}
    @Override public boolean onTouchEvent(android.view.MotionEvent e){detector.onTouchEvent(e);
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN -> {getParent().requestDisallowInterceptTouchEvent(true);lastX=downX=e.getX();lastY=downY=e.getY();dragged=editing?hit(e.getX(),e.getY()):null;moved=false;scaled=false;return true;}
            case MotionEvent.ACTION_MOVE -> {if(Math.hypot(e.getX()-downX,e.getY()-downY)>8*density)moved=true;if(!detector.isInProgress()&&e.getPointerCount()==1){float dx=(e.getX()-lastX)/density,dy=(e.getY()-lastY)/density;if(dragged!=null){dragged.x+=dx/zoom;dragged.y+=dy/zoom;}else{panX+=dx;panY+=dy;}invalidate();}lastX=e.getX();lastY=e.getY();return true;}
            case MotionEvent.ACTION_UP -> {if(dragged!=null&&moved&&onPosition!=null)onPosition.moved(dragged.id,dragged.x,dragged.y);if(!moved&&!scaled){Item i=hit(e.getX(),e.getY());if(i!=null&&onSelect!=null)onSelect.accept(i.id);performClick();}dragged=null;getParent().requestDisallowInterceptTouchEvent(false);return true;}
            case MotionEvent.ACTION_CANCEL -> {dragged=null;getParent().requestDisallowInterceptTouchEvent(false);return true;}
        }return true;
    }
    @Override public boolean performClick(){super.performClick();return true;}
}
