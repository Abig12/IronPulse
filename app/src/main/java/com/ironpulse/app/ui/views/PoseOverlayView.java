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
    private int previewWidth;
    private int previewHeight;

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
        bonePaint.setColor(context.getColor(com.ironpulse.app.R.color.camera_text));
        bonePaint.setAlpha(215);

        jointPaint.setStyle(Paint.Style.FILL);
        jointPaint.setColor(context.getColor(com.ironpulse.app.R.color.accent));

        jointCorePaint.setStyle(Paint.Style.FILL);
        jointCorePaint.setColor(context.getColor(com.ironpulse.app.R.color.camera_bg));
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

    /**
     * Sets the camera preview buffer size. The preview and analysis streams can pick
     * slightly different sizes, so the skeleton uses the preview's real screen shape.
     * Pass zero to fall back to the pose frame size.
     */
    public void setPreviewResolution(int width, int height) {
        previewWidth = Math.max(0, width);
        previewHeight = Math.max(0, height);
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
        // PreviewView uses fitCenter. Rebuild the same centered content box from the
        // preview aspect. The camera buffer can be stored landscape or portrait, so
        // use whichever orientation matches the pose frame.
        float frameAspect = current.imageWidth / (float) current.imageHeight;
        float contentAspect = resolveContentAspect(frameAspect);
        float contentWidth;
        float contentHeight;
        if (width / (float) height > contentAspect) {
            contentHeight = height;
            contentWidth = height * contentAspect;
        } else {
            contentWidth = width;
            contentHeight = width / contentAspect;
        }
        float offsetX = (width - contentWidth) / 2f;
        float offsetY = (height - contentHeight) / 2f;

        for (int[] bone : BONES) {
            int a = bone[0];
            int b = bone[1];
            if (current.visible(a, 0.35f) && current.visible(b, 0.35f)) {
                canvas.drawLine(mapX(current, a, contentWidth, offsetX, width),
                        mapY(current, a, contentHeight, offsetY),
                        mapX(current, b, contentWidth, offsetX, width),
                        mapY(current, b, contentHeight, offsetY), bonePaint);
            }
        }
        for (int i = 0; i < PoseFrame.LANDMARK_COUNT; i++) {
            if (current.visible(i, 0.45f)) {
                float px = mapX(current, i, contentWidth, offsetX, width);
                float py = mapY(current, i, contentHeight, offsetY);
                canvas.drawCircle(px, py, 5f * density, jointPaint);
                canvas.drawCircle(px, py, 2f * density, jointCorePaint);
            }
        }
    }

    private float resolveContentAspect(float frameAspect) {
        if (previewWidth <= 0 || previewHeight <= 0) {
            return frameAspect;
        }
        float landscape = previewWidth / (float) previewHeight;
        float portrait = previewHeight / (float) previewWidth;
        double target = Math.log(frameAspect);
        return Math.abs(Math.log(landscape) - target) <= Math.abs(Math.log(portrait) - target)
                ? landscape : portrait;
    }

    private float mapX(PoseFrame current, int index, float contentWidth, float offsetX, int viewWidth) {
        float normalized = current.x[index] / current.imageWidth;
        float px = offsetX + normalized * contentWidth;
        return mirrored ? viewWidth - px : px;
    }

    private float mapY(PoseFrame current, int index, float contentHeight, float offsetY) {
        float normalized = current.y[index] / current.imageHeight;
        return offsetY + normalized * contentHeight;
    }
}
