package com.ironpulse.app.ui.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

import com.ironpulse.app.R;
import com.ironpulse.app.logic.StatsCalculator;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Seven-day bar chart. Today carries the accent; earlier days sit in a quiet
 * neutral step so the current day reads first.
 */
public class BarChartView extends View {
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private List<StatsCalculator.DayTotal> days = Collections.emptyList();
    @Nullable
    private LocalDate today;
    private float density;
    private float scaledDensity;
    private int accent;
    private int chartBar;
    private int textColor;
    private int mutedColor;
    private int gridColor;

    public BarChartView(Context context) {
        super(context);
        init(context);
    }

    public BarChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    private void init(Context context) {
        density = context.getResources().getDisplayMetrics().density;
        scaledDensity = context.getResources().getDisplayMetrics().scaledDensity;
        accent = context.getColor(R.color.accent);
        chartBar = context.getColor(R.color.chart_bar);
        textColor = context.getColor(R.color.text);
        mutedColor = context.getColor(R.color.text_muted);
        gridColor = context.getColor(R.color.stroke_soft);

        Typeface figures = Typeface.create("sans-serif-medium", Typeface.NORMAL);
        barPaint.setStyle(Paint.Style.FILL);
        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setStrokeWidth(Math.max(1f, density));
        gridPaint.setColor(gridColor);
        valuePaint.setColor(textColor);
        valuePaint.setTextAlign(Paint.Align.CENTER);
        valuePaint.setTextSize(11f * scaledDensity);
        valuePaint.setTypeface(figures);
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTextSize(11f * scaledDensity);
        labelPaint.setTypeface(figures);
    }

    public void setData(List<StatsCalculator.DayTotal> newDays, LocalDate currentDay) {
        days = newDays == null ? Collections.emptyList() : new ArrayList<>(newDays);
        today = currentDay;
        StringBuilder description = new StringBuilder("Last seven days: ");
        for (StatsCalculator.DayTotal day : days) {
            description.append(day.shortDay()).append(" ").append(day.reps).append(" reps, ");
        }
        setContentDescription(description.toString());
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (days.isEmpty() || getWidth() == 0 || getHeight() == 0) {
            return;
        }
        float left = 8f * density;
        float right = getWidth() - 8f * density;
        float top = 24f * density;
        float bottom = 28f * density;
        float chartHeight = Math.max(1f, getHeight() - top - bottom);
        float baseY = getHeight() - bottom;

        int max = 1;
        for (StatsCalculator.DayTotal day : days) {
            max = Math.max(max, day.reps);
        }

        for (int i = 0; i <= 3; i++) {
            float y = baseY - chartHeight * (i / 3f);
            canvas.drawLine(left, y, right, y, gridPaint);
        }

        int count = days.size();
        float slot = (right - left) / count;
        float barWidth = Math.min(20f * density, slot * 0.44f);
        float baseline = 4f * density;

        for (int i = 0; i < count; i++) {
            StatsCalculator.DayTotal day = days.get(i);
            boolean isToday = today != null && today.equals(day.date);
            float centerX = left + slot * (i + 0.5f);
            float barHeight = day.reps <= 0 ? baseline : Math.max(8f * density, chartHeight * day.reps / max);
            float barTop = baseY - barHeight;
            float radius = Math.min(4f * density, barHeight / 2f);

            barPaint.setColor(day.reps <= 0 ? gridColor : (isToday ? accent : chartBar));
            barPaint.setAlpha(day.reps <= 0 ? 160 : 255);
            rect.set(centerX - barWidth / 2f, barTop, centerX + barWidth / 2f, baseY);
            canvas.drawRoundRect(rect, radius, radius, barPaint);

            if (day.reps > 0) {
                valuePaint.setColor(isToday ? accent : textColor);
                canvas.drawText(String.format(Locale.US, "%d", day.reps), centerX,
                        barTop - 8f * density, valuePaint);
            }

            labelPaint.setColor(isToday ? accent : mutedColor);
            canvas.drawText(day.shortDay(), centerX, getHeight() - 6f * density, labelPaint);
        }
    }
}
