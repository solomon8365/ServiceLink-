package com.servicelink.app.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.servicelink.app.R;
import com.servicelink.app.models.ProviderAnalyticsResponse;

import java.util.ArrayList;
import java.util.List;

/**
 * Lightweight Canvas bar chart rendering total vs completed booking trends in Modern Forest colors.
 */
public class AnalyticsBarChartView extends View {

    private final List<ProviderAnalyticsResponse.TrendPoint> points = new ArrayList<>();
    private final Paint totalPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint completedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint axisPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    public AnalyticsBarChartView(Context context) {
        super(context);
        init(context);
    }

    public AnalyticsBarChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public AnalyticsBarChartView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        totalPaint.setColor(ContextCompat.getColor(context, R.color.forest_sage));
        completedPaint.setColor(ContextCompat.getColor(context, R.color.brand_teal));
        axisPaint.setColor(ContextCompat.getColor(context, R.color.border_subtle));
        axisPaint.setStrokeWidth(2f);
        labelPaint.setColor(ContextCompat.getColor(context, R.color.text_secondary));
        labelPaint.setTextSize(26f);
        labelPaint.setTextAlign(Paint.Align.CENTER);
    }

    public void setData(List<ProviderAnalyticsResponse.TrendPoint> items) {
        points.clear();
        if (items != null) {
            int start = Math.max(0, items.size() - 10);
            points.addAll(items.subList(start, items.size()));
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }

        float bottomPad = 44f;
        float topPad = 24f;
        float chartH = Math.max(20f, h - bottomPad - topPad);
        canvas.drawLine(16f, topPad + chartH, w - 16f, topPad + chartH, axisPaint);

        if (points.isEmpty()) {
            canvas.drawText("No trend data", w / 2f, topPad + chartH / 2f, labelPaint);
            return;
        }

        int maxVal = 1;
        for (ProviderAnalyticsResponse.TrendPoint p : points) {
            if (p.getTotal() > maxVal) {
                maxVal = p.getTotal();
            }
        }

        int n = points.size();
        float slotW = (w - 32f) / n;
        float barW = Math.min(28f, slotW * 0.34f);

        for (int i = 0; i < n; i++) {
            ProviderAnalyticsResponse.TrendPoint p = points.get(i);
            float cx = 16f + slotW * i + slotW / 2f;

            float totalH = (p.getTotal() / (float) maxVal) * chartH;
            rect.set(cx - barW - 2f, topPad + chartH - totalH, cx - 2f, topPad + chartH);
            canvas.drawRoundRect(rect, 6f, 6f, totalPaint);

            float compH = (p.getCompleted() / (float) maxVal) * chartH;
            rect.set(cx + 2f, topPad + chartH - compH, cx + barW + 2f, topPad + chartH);
            canvas.drawRoundRect(rect, 6f, 6f, completedPaint);

            String raw = p.getBucketLabel();
            String shortLabel = raw.length() >= 10 ? raw.substring(5, 10) : raw;
            canvas.drawText(shortLabel, cx, h - 10f, labelPaint);
        }
    }
}
