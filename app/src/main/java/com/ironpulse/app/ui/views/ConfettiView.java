package com.ironpulse.app.ui.views;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.LinearInterpolator;

import androidx.annotation.Nullable;

import com.ironpulse.app.R;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Lightweight confetti for milestone celebrations.
 */
public class ConfettiView extends View {
    private static final class Piece {
        float x;
        float y;
        float vx;
        float vy;
        float rotation;
        float rotationSpeed;
        float size;
        float age;
        float life;
        int color;
    }

    private final List<Piece> pieces = new ArrayList<>();
    private final Random random = new Random();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private final int[] colors;
    @Nullable
    private ValueAnimator animator;
    private long lastFrameTime;

    public ConfettiView(Context context) {
        super(context);
        density = context.getResources().getDisplayMetrics().density;
        colors = new int[]{
                context.getColor(R.color.accent),
                context.getColor(R.color.accent_dark),
                context.getColor(R.color.gold),
                context.getColor(R.color.camera_text),
                context.getColor(R.color.chart_bar)
        };
        setClickable(false);
        setFocusable(false);
    }

    public ConfettiView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        density = context.getResources().getDisplayMetrics().density;
        colors = new int[]{
                context.getColor(R.color.accent),
                context.getColor(R.color.accent_dark),
                context.getColor(R.color.gold),
                context.getColor(R.color.camera_text),
                context.getColor(R.color.chart_bar)
        };
        setClickable(false);
        setFocusable(false);
    }

    public void burst() {
        int width = getWidth();
        int height = getHeight();
        if (width <= 0 || height <= 0) {
            return;
        }
        if (animator != null) {
            animator.cancel();
        }
        pieces.clear();
        float safeHeight = Math.max(height, (int) (260f * density));
        for (int i = 0; i < 70; i++) {
            Piece piece = new Piece();
            piece.x = random.nextFloat() * width;
            piece.y = -random.nextFloat() * safeHeight * 0.35f - 4f * density;
            piece.vx = (random.nextFloat() - 0.5f) * 260f * density;
            piece.vy = (40f + random.nextFloat() * 190f) * density;
            piece.rotation = random.nextFloat() * 360f;
            piece.rotationSpeed = (random.nextFloat() - 0.5f) * 720f;
            piece.size = (4f + random.nextFloat() * 5f) * density;
            piece.age = 0f;
            piece.life = 1.05f + random.nextFloat() * 0.65f;
            piece.color = colors[random.nextInt(colors.length)];
            pieces.add(piece);
        }
        lastFrameTime = System.nanoTime();
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(1900L);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(animation -> {
            long now = System.nanoTime();
            float dt = Math.min(0.05f, (now - lastFrameTime) / 1_000_000_000f);
            lastFrameTime = now;
            boolean anyAlive = false;
            for (Piece piece : pieces) {
                piece.age += dt;
                if (piece.age >= piece.life) {
                    continue;
                }
                anyAlive = true;
                piece.vy += 420f * density * dt;
                piece.x += piece.vx * dt;
                piece.y += piece.vy * dt;
                piece.rotation += piece.rotationSpeed * dt;
            }
            if (!anyAlive) {
                pieces.clear();
            }
            invalidate();
        });
        animator.start();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        for (Piece piece : pieces) {
            float remaining = 1f - piece.age / piece.life;
            if (remaining <= 0f) {
                continue;
            }
            paint.setColor(piece.color);
            paint.setAlpha((int) (255 * Math.min(1f, remaining * 2.2f)));
            canvas.save();
            canvas.rotate(piece.rotation, piece.x, piece.y);
            canvas.drawRect(piece.x - piece.size * 0.5f, piece.y - piece.size * 0.28f,
                    piece.x + piece.size * 0.5f, piece.y + piece.size * 0.28f, paint);
            canvas.restore();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        super.onDetachedFromWindow();
    }
}
