package edu.xjtlu.csi301.fogmap.ui.reader;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Bundle;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import edu.xjtlu.csi301.fogmap.R;

final class PdfPageView extends View {
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF bounds = new RectF();
    private final ScaleGestureDetector scale;
    private Bitmap bitmap;
    private float ratio = 1f;
    private float zoom = 1f, x, y, lastX, lastY;
    private boolean scaled;

    PdfPageView(Context context) {
        super(context);
        setBackgroundColor(context.getColor(R.color.fogmap_surface));
        scale = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector gesture) {
                resize(zoom * gesture.getScaleFactor(), gesture.getFocusX(), gesture.getFocusY());
                return true;
            }
        });
    }

    void reset(float ratio) {
        this.ratio = ratio;
        bitmap = null;
        fit();
        requestLayout();
    }

    void bitmap(Bitmap bitmap) {
        this.bitmap = bitmap;
        invalidate();
    }

    Bundle viewport() {
        Bundle state = new Bundle();
        state.putFloat("zoom", zoom);
        state.putFloat("x", x);
        state.putFloat("y", y);
        return state;
    }

    void viewport(Bundle state) {
        if (state == null) return;
        zoom = Math.max(1f, Math.min(state.getFloat("zoom", 1f), 5f));
        x = state.getFloat("x");
        y = state.getFloat("y");
        if (getWidth() > 0) constrain();
        invalidate();
    }

    void zoom(float factor) { resize(zoom * factor, getWidth() / 2f, getHeight() / 2f); }
    void fit() { zoom = 1f; x = y = 0; invalidate(); }
    boolean zoomed() { return zoom > 1.01f; }

    private void resize(float zoomTo, float focusX, float focusY) {
        float next = Math.max(1f, Math.min(5f, zoomTo));
        float localX = focusX - getWidth() / 2f, localY = focusY - getHeight() / 2f;
        x = localX - (localX - x) * next / zoom;
        y = localY - (localY - y) * next / zoom;
        zoom = next;
        constrain();
        invalidate();
    }

    private void constrain() {
        float maxX = getWidth() * (zoom - 1f) / 2f;
        float maxY = getHeight() * (zoom - 1f) / 2f;
        x = Math.max(-maxX, Math.min(maxX, x));
        y = Math.max(-maxY, Math.min(maxY, y));
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        setMeasuredDimension(width, Math.max(1, Math.round(width * ratio)));
    }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) { constrain(); }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (bitmap == null) return;
        float halfWidth = getWidth() * zoom / 2f, halfHeight = getHeight() * zoom / 2f;
        float centerX = getWidth() / 2f + x, centerY = getHeight() / 2f + y;
        bounds.set(centerX - halfWidth, centerY - halfHeight, centerX + halfWidth, centerY + halfHeight);
        canvas.drawBitmap(bitmap, null, bounds, paint);
    }

    // Page gestures only change the viewport. The same zoom controls are available in the toolbar.
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) scaled = false;
        if (action == MotionEvent.ACTION_POINTER_DOWN) {
            scaled = true;
            getParent().requestDisallowInterceptTouchEvent(true);
        }
        scale.onTouchEvent(event);
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
            if (action == MotionEvent.ACTION_DOWN && zoomed()) getParent().requestDisallowInterceptTouchEvent(true);
            if (action == MotionEvent.ACTION_MOVE && zoomed() && !scaled) {
                x += event.getX() - lastX;
                y += event.getY() - lastY;
                constrain();
                invalidate();
            }
            lastX = event.getX();
            lastY = event.getY();
        }
        if (action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_UP) {
            getParent().requestDisallowInterceptTouchEvent(false);
        }
        return true;
    }
}
