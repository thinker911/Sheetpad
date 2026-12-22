package com.nless.mypdf.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

/**
 * v1.0.26：批注面板里那两条「粗细 / 字号」滑条。
 *
 * <p>系统 SeekBar 有两个毛病：一是只有按到滑块附近才算按下，手指按在轨道空白处不动；
 * 二是滑块的圆尺寸固定，看不出「现在的笔有多粗」。
 *
 * <p>这个自绘版本：整条高度都算命中区、按哪儿直接跳到哪儿再跟手拖；滑块画成实心圆，
 * 半径随当前值线性变化，拖到多粗就显示多大，等于把线宽直接画出来。
 */
public class BrushSizeSlider extends View {

    public interface OnValueChangedListener {
        void onValueChanged(int value);
    }

    private static final int TRACK_HEIGHT_DP = 3;
    private static final int THUMB_MIN_RADIUS_DP = 5;
    private static final int THUMB_MAX_RADIUS_DP = 13;

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thumbRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private int max = 30;
    private int value = 5;
    private int accentColor = 0xFF1FA8E4;
    private int trackBackColor = 0x381FA8E4;

    private OnValueChangedListener listener;
    private boolean dragging;

    public BrushSizeSlider(Context context) {
        this(context, null);
    }

    public BrushSizeSlider(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public BrushSizeSlider(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        trackPaint.setStrokeCap(Paint.Cap.ROUND);
        thumbRingPaint.setStyle(Paint.Style.STROKE);
        thumbRingPaint.setStrokeWidth(dp(1.5f));
        thumbRingPaint.setColor(0x66FFFFFF);
        setClickable(true);
    }

    public void setMax(int max) {
        this.max = Math.max(1, max);
        setValue(value);
    }

    public int getMax() {
        return max;
    }

    public void setValue(int value) {
        int clamped = Math.max(0, Math.min(max, value));
        if (this.value == clamped) {
            invalidate();
            return;
        }
        this.value = clamped;
        invalidate();
        if (listener != null) listener.onValueChanged(this.value);
    }

    public int getValue() {
        return value;
    }

    public void setOnValueChangedListener(OnValueChangedListener listener) {
        this.listener = listener;
    }

    /** 一次把主色和浅轨色都定下来：浅轨 = 主色 22% 透明度 */
    public void setColors(int accentColor) {
        this.accentColor = accentColor;
        this.trackBackColor = (accentColor & 0x00FFFFFF) | 0x38000000;
        invalidate();
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    private float thumbRadius() {
        float ratio = max <= 0 ? 0f : (float) value / (float) max;
        return dp(THUMB_MIN_RADIUS_DP) + (dp(THUMB_MAX_RADIUS_DP) - dp(THUMB_MIN_RADIUS_DP)) * ratio;
    }

    /** 轨道两端按最大半径留白，这样滑块变大变小时中心位置不会跟着漂 */
    private float trackStartX() {
        return dp(THUMB_MAX_RADIUS_DP) + dp(2);
    }

    private float trackEndX() {
        return getWidth() - dp(THUMB_MAX_RADIUS_DP) - dp(2);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int height = (int) dp(44);
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float cy = getHeight() / 2f;
        float startX = trackStartX();
        float endX = Math.max(startX + dp(1), trackEndX());
        float ratio = max <= 0 ? 0f : (float) value / (float) max;
        float cx = startX + (endX - startX) * ratio;
        float r = thumbRadius();

        trackPaint.setStrokeWidth(dp(TRACK_HEIGHT_DP));

        // 未达部分：始终可见的浅轨
        trackPaint.setColor(trackBackColor);
        canvas.drawLine(startX, cy, endX, cy, trackPaint);

        // 已达部分
        trackPaint.setColor(accentColor);
        canvas.drawLine(startX, cy, cx, cy, trackPaint);

        // 滑块：实心圆，大小 = 当前笔宽
        thumbPaint.setStyle(Paint.Style.FILL);
        thumbPaint.setColor(accentColor);
        canvas.drawCircle(cx, cy, r, thumbPaint);

        // 一圈很淡的白边，压在浅色纸上也能看出圆在哪
        canvas.drawCircle(cx, cy, r, thumbRingPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                dragging = true;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                updateFromX(event.getX());
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragging) updateFromX(event.getX());
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    private void updateFromX(float x) {
        float startX = trackStartX();
        float endX = Math.max(startX + dp(1), trackEndX());
        float ratio = (x - startX) / (endX - startX);
        if (ratio < 0f) ratio = 0f;
        if (ratio > 1f) ratio = 1f;
        setValue(Math.round(ratio * max));
    }
}
