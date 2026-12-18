package com.ironpulse.app.ui.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

import com.ironpulse.app.logic.PoseFrame;

/**
 * Draws the detected skeleton on top of a FIT_CENTER camera preview.
 * Landmarks arrive in rotated image pixels; front-camera coordinates are mirrored
 * so the overlay matches the mirrored preview.
 */
public class PoseOverlayView extends View {
    private static final int[][] BONES = {
            {PoseFrame.LEFT_SHOULDER, PoseFrame.RIGHT_SHOULDER},
            {PoseFrame.LEFT_SHOULDER, PoseFrame.LEFT_ELBOW},
            {PoseFrame.LEFT_ELBOW, PoseFrame.LEFT_WRIST},
            {PoseFrame.RIGHT_SHOULDER, PoseFrame.RIGHT_ELBOW},
            {PoseFrame.RIGHT_ELBOW, PoseFrame.RIGHT_WRIST},
            {PoseFrame.LEFT_SHOULDER, PoseFrame.LEFT_HIP},
            {PoseFrame.RIGHT_SHOULDER, PoseFrame.RIGHT_HIP},
            {PoseFrame.LEFT_HIP, PoseFrame.RIGHT_HIP},
            {PoseFrame.LEFT_HIP, PoseFrame.LEFT_KNEE},
            {PoseFrame.LEFT_KNEE, PoseFrame.LEFT_ANKLE},
            {PoseFrame.RIGHT_HIP, PoseFrame.RIGHT_KNEE},
            {PoseFrame.RIGHT_KNEE, PoseFrame.RIGHT_ANKLE}
    };

    private final Paint bonePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint jointPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint jointCorePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    @Nullable
    private PoseFrame frame;
    private boolean mirrored;

    public PoseOverlayView(Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        init(context);
    }

    public PoseOverlayView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        density = context.getResources().getDisplayMetrics().density;
        init(context);
    }

    private void init(Context context) {
        bonePaint.setStyle(Paint.Style.STROKE);
        bonePaint.setStrokeCap(Paint.Cap.ROUND);
        bonePaint.setStrokeJoin(Paint.Join.ROUND);
        bonePaint.setStrokeWidth(3f * density);
        bonePaint.setColor(context.getColor(com.ironpulse.app.R.color.teal));
        bonePaint.setAlpha(215);

        jointPaint.setStyle(Paint.Style.FILL);
        jointPaint.setColor(context.getColor(com.ironpulse.app.R.color.accent));

        jointCorePaint.setStyle(Paint.Style.FILL);
        jointCorePaint.setColor(context.getColor(com.ironpulse.app.R.color.bg_deep));
        setClickable(false);
        setFocusable(false);
    }

    public void setPose(@Nullable PoseFrame newFrame, boolean mirror) {
        frame = newFrame;
        mirrored = mirror;
        invalidate();
    }

    public void clearPose() {
        frame = null;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        PoseFrame current = frame;
        if (current == null || !current.hasPose || current.imageWidth <= 0 || current.imageHeight <= 0) {
            return;
        }
        int width = getWidth();
        int height = getHeight();
        if (width == 0 || height == 0) {
            return;
        }
        float scale = Math.min(width / (float) current.imageWidth, height / (float) current.imageHeight);
        float offsetX = (width - current.imageWidth * scale) / 2f;
        float offsetY = (height - current.imageHeight * scale) / 2f;

        for (int[] bone : BONES) {
            int a = bone[0];
            int b = bone[1];
            if (current.visible(a, 0.35f) && current.visible(b, 0.35f)) {
                canvas.drawLine(mapX(current, a, scale, offsetX, width), mapY(current, a, scale, offsetY),
                        mapX(current, b, scale, offsetX, width), mapY(current, b, scale, offsetY), bonePaint);
            }
        }
        for (int i = 0; i < PoseFrame.LANDMARK_COUNT; i++) {
            if (current.visible(i, 0.45f)) {
                float px = mapX(current, i, scale, offsetX, width);
                float py = mapY(current, i, scale, offsetY);
                canvas.drawCircle(px, py, 5f * density, jointPaint);
                canvas.drawCircle(px, py, 2f * density, jointCorePaint);
            }
        }
    }

    private float mapX(PoseFrame current, int index, float scale, float offsetX, int viewWidth) {
        float px = offsetX + current.x[index] * scale;
        return mirrored ? viewWidth - px : px;
    }

    private float mapY(PoseFrame current, int index, float scale, float offsetY) {
        return offsetY + current.y[index] * scale;
    }
}
