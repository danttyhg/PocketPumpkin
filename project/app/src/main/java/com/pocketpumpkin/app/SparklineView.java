package com.pocketpumpkin.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

/** Tiny rolling area sparkline graph (last 30 samples), zero external dependencies. */
final class SparklineView extends View {
    private static final int MAX_POINTS = 30;
    private final float[] data = new float[MAX_POINTS];
    private int count = 0;
    private int head = 0;
    private float maxScale = 100f;
    private int strokeColor = Color.rgb(249, 115, 22);
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path linePath = new Path();
    private final Path fillPath = new Path();

    SparklineView(Context context, int color, float maxScale) {
        super(context);
        this.maxScale = maxScale;
        setColor(color);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(context.getResources().getDisplayMetrics().density * 1.6f);
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        linePaint.setStrokeJoin(Paint.Join.ROUND);
        fillPaint.setStyle(Paint.Style.FILL);
    }

    void setColor(int color) {
        this.strokeColor = color;
        linePaint.setColor(color);
        fillPaint.setColor(Color.argb(52, Color.red(color), Color.green(color), Color.blue(color)));
        invalidate();
    }

    void setMaxScale(float maxScale) {
        this.maxScale = Math.max(1f, maxScale);
    }

    void push(float value) {
        if (Float.isNaN(value) || value < 0f) value = 0f;
        data[head] = value;
        head = (head + 1) % MAX_POINTS;
        if (count < MAX_POINTS) count++;
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        if (w <= 0 || h <= 0 || count < 2) return;

        float peak = maxScale;
        for (int i = 0; i < count; i++) {
            int idx = (head - count + i + MAX_POINTS) % MAX_POINTS;
            if (data[idx] > peak) peak = data[idx];
        }

        float padTop = 3f;
        float usableH = h - padTop - 2f;
        float stepX = w / (float) (MAX_POINTS - 1);
        float offsetX = (MAX_POINTS - count) * stepX;

        linePath.reset();
        fillPath.reset();
        for (int i = 0; i < count; i++) {
            int idx = (head - count + i + MAX_POINTS) % MAX_POINTS;
            float norm = Math.max(0f, Math.min(1f, data[idx] / peak));
            float x = offsetX + i * stepX;
            float y = padTop + usableH * (1f - norm);
            if (i == 0) {
                linePath.moveTo(x, y);
                fillPath.moveTo(x, h);
                fillPath.lineTo(x, y);
            } else {
                linePath.lineTo(x, y);
                fillPath.lineTo(x, y);
            }
            if (i == count - 1) {
                fillPath.lineTo(x, h);
                fillPath.close();
            }
        }
        canvas.drawPath(fillPath, fillPaint);
        canvas.drawPath(linePath, linePaint);
    }
}
