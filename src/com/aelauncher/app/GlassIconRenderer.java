package com.aelauncher.app;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * Renders translucent glass backplates around launcher icons with cached shaders.
 */
public final class GlassIconRenderer {

    private static final Paint sBackplatePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private static final Paint sStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint sGlossPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final Paint sShadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final RectF sTileRect = new RectF();
    private static final RectF sShadowRect = new RectF();
    private static final Rect sIconDstRect = new Rect();
    private static final Path sTilePath = new Path();

    private static float sCachedTileWidth = -1f;
    private static float sCachedTileHeight = -1f;
    private static String sCachedStyle = null;
    private static LinearGradient sCachedBackplateShader = null;
    private static LinearGradient sCachedStrokeShader = null;
    private static LinearGradient sCachedGlossShader = null;

    static {
        sStrokePaint.setStyle(Paint.Style.STROKE);
        sStrokePaint.setStrokeWidth(3.0f);
        sShadowPaint.setStyle(Paint.Style.FILL);
        sShadowPaint.setColor(0x33000000);
    }

    private GlassIconRenderer() {
    }

    private static void ensureShaders(float tileW, float tileH, float cornerRadius, String style) {
        if (tileW == sCachedTileWidth && tileH == sCachedTileHeight
                && style != null && style.equalsIgnoreCase(sCachedStyle)
                && sCachedBackplateShader != null) {
            return;
        }
        sCachedTileWidth = tileW;
        sCachedTileHeight = tileH;
        sCachedStyle = style;

        if ("crystal".equalsIgnoreCase(style)) {
            sCachedBackplateShader = new LinearGradient(
                    0f, 0f, tileW, tileH,
                    new int[]{0x66FFFFFF, 0x1AFFFFFF, 0x33FFFFFF},
                    new float[]{0f, 0.5f, 1f},
                    Shader.TileMode.CLAMP);
            sCachedStrokeShader = new LinearGradient(
                    0f, 0f, tileW, tileH,
                    new int[]{0xCCFFFFFF, 0x33FFFFFF, 0x88FFFFFF},
                    new float[]{0f, 0.6f, 1f},
                    Shader.TileMode.CLAMP);
        } else if ("tinted".equalsIgnoreCase(style)) {
            sCachedBackplateShader = new LinearGradient(
                    0f, 0f, tileW, tileH,
                    new int[]{0x501A73E8, 0x200B57D0, 0x3500E5FF},
                    null,
                    Shader.TileMode.CLAMP);
            sCachedStrokeShader = new LinearGradient(
                    0f, 0f, tileW, tileH,
                    new int[]{0xAAFFFFFF, 0x401A73E8, 0x80FFFFFF},
                    null,
                    Shader.TileMode.CLAMP);
        } else {
            sCachedBackplateShader = new LinearGradient(
                    0f, 0f, tileW, tileH,
                    new int[]{0x4DFFFFFF, 0x1FFFFFFF},
                    null,
                    Shader.TileMode.CLAMP);
            sCachedStrokeShader = new LinearGradient(
                    0f, 0f, tileW, tileH,
                    new int[]{0xB3FFFFFF, 0x26FFFFFF},
                    null,
                    Shader.TileMode.CLAMP);
        }

        sCachedGlossShader = new LinearGradient(
                0f, 0f, 0f, tileH * 0.45f,
                new int[]{0x44FFFFFF, 0x05FFFFFF},
                null,
                Shader.TileMode.CLAMP);

        sTilePath.reset();
        sTilePath.addRoundRect(0f, 0f, tileW, tileH, cornerRadius, cornerRadius, Path.Direction.CW);
    }

    public static void drawGlassIcon(Canvas canvas, Bitmap bitmap, Rect bounds, Paint iconPaint, Context context) {
        if (bitmap == null || bounds == null || bounds.isEmpty()) {
            return;
        }
        final int width = bounds.width();
        final float inset = width * 0.05f;
        final float cornerRadius = width * 0.23f;

        final float tileLeft = bounds.left + inset;
        final float tileTop = bounds.top + inset;
        final float tileW = bounds.right - inset - tileLeft;
        final float tileH = bounds.bottom - inset - tileTop;

        String style = AeSettings.getGlassStyle(context);
        if (style == null) {
            style = "frosted";
        }
        ensureShaders(tileW, tileH, cornerRadius, style);

        sBackplatePaint.setShader(sCachedBackplateShader);
        sStrokePaint.setShader(sCachedStrokeShader);
        sGlossPaint.setShader(sCachedGlossShader);

        final int iconPadding = (int) (width * 0.14f);
        sIconDstRect.set(
                bounds.left + iconPadding,
                bounds.top + iconPadding,
                bounds.right - iconPadding,
                bounds.bottom - iconPadding);

        sTileRect.set(0f, 0f, tileW, tileH);
        sShadowRect.set(0f, width * 0.03f, tileW, tileH + width * 0.03f);

        canvas.save();
        canvas.translate(tileLeft, tileTop);
        canvas.drawRoundRect(sShadowRect, cornerRadius, cornerRadius, sShadowPaint);
        canvas.drawRoundRect(sTileRect, cornerRadius, cornerRadius, sBackplatePaint);

        canvas.save();
        canvas.translate(-tileLeft, -tileTop);
        canvas.drawBitmap(bitmap, null, sIconDstRect, iconPaint);
        canvas.restore();

        canvas.save();
        canvas.clipPath(sTilePath);
        canvas.drawOval(-tileW * 0.2f, -tileH * 0.4f, tileW * 1.2f, tileH * 0.48f, sGlossPaint);
        canvas.restore();

        canvas.drawRoundRect(sTileRect, cornerRadius, cornerRadius, sStrokePaint);
        canvas.restore();
    }
}
