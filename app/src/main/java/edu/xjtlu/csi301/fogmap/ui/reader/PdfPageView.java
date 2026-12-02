package edu.xjtlu.csi301.fogmap.ui.reader;

import android.content.Context;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;
import edu.xjtlu.csi301.fogmap.R;

public final class PdfPageView extends View {
    private Bitmap bitmap;private float zoom=1,x,y,lastX,lastY;private final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
    private final ScaleGestureDetector scale;
    public PdfPageView(Context c){super(c);setBackgroundColor(c.getColor(R.color.fogmap_reader_canvas));scale=new ScaleGestureDetector(c,new ScaleGestureDetector.SimpleOnScaleGestureListener(){@Override public boolean onScale(ScaleGestureDetector d){zoom=Math.max(1,Math.min(5,zoom*d.getScaleFactor()));invalidate();return true;}});}
    public void bitmap(Bitmap b){bitmap=b;invalidate();}
    public void zoom(float factor){zoom=Math.max(1,Math.min(5,zoom*factor));invalidate();}
    public void fit(){zoom=1;x=y=0;invalidate();}
    public Bundle viewport(){Bundle b=new Bundle();b.putFloat("zoom",zoom);b.putFloat("x",x);b.putFloat("y",y);return b;}
    public void viewport(Bundle b){if(b!=null){zoom=b.getFloat("zoom",1);x=b.getFloat("x");y=b.getFloat("y");}}
    @Override protected void onDraw(Canvas c){super.onDraw(c);if(bitmap==null)return;float fit=Math.min((float)getWidth()/bitmap.getWidth(),(float)getHeight()/bitmap.getHeight());float s=fit*zoom;float w=bitmap.getWidth()*s,h=bitmap.getHeight()*s;c.drawBitmap(bitmap,null,new RectF((getWidth()-w)/2+x,(getHeight()-h)/2+y,(getWidth()+w)/2+x,(getHeight()+h)/2+y),paint);}
    @Override public boolean onTouchEvent(MotionEvent e){scale.onTouchEvent(e);switch(e.getActionMasked()){case MotionEvent.ACTION_DOWN:lastX=e.getX();lastY=e.getY();getParent().requestDisallowInterceptTouchEvent(true);return true;case MotionEvent.ACTION_MOVE:if(!scale.isInProgress()){x+=e.getX()-lastX;y+=e.getY()-lastY;invalidate();}lastX=e.getX();lastY=e.getY();return true;case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:getParent().requestDisallowInterceptTouchEvent(false);performClick();return true;default:return true;}}
    @Override public boolean performClick(){super.performClick();return true;}
}
