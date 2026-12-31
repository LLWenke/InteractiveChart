package com.wk.chart.interfaces;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;

import androidx.annotation.Nullable;

/**
 * 一个绘制来源的实时几何，坐标与 Canvas 一致。
 * 调用方选择来源和查询范围，自行比较收到的形状，决定避让、命中或重叠。
 * 来源只提供几何，不针对调用方返回投影或选位结果。
 */
public interface DrawingOutlineProvider {
    /**
     * 同步访问与查询区域相交的几何。area 为 null 时不限制区域。
     * 返回 false 表示访问者要求停止。连续图形可省略查询范围外的部分，范围内的覆盖形状须与绘制一致。
     * 回调期间不得递归查询同一来源或修改图表状态。
     */
    boolean visitGeometry(@Nullable RectF area, Visitor visitor);

    interface Visitor {
        /** 矩形几何直接传坐标，避免为矩形构造 Path。 */
        boolean onRect(float left, float top, float right, float bottom);

        /**
         * 外框用于初筛，path 表示实际覆盖形状。只可在回调内读取，不可修改或持有。
         */
        boolean onPath(float left, float top, float right, float bottom, Path path);
    }

    /**
     * 可直接消费凸多边形的访问者。每次回调报告轮廓中一个已按可见区及查询窗口裁剪的凸片；
     * 外框用于初筛，点按边界顺序排列，缓冲仅在回调期间有效。
     */
    interface PolygonVisitor extends Visitor {
        boolean onPolygon(float[] xy, int length, float left, float top, float right, float bottom);
    }

    static boolean visitRect(@Nullable RectF area, Visitor visitor,
                             float left, float top, float right, float bottom) {
        return !(left < right && top < bottom)
                || (area != null && (area.isEmpty() || left >= area.right || right <= area.left
                || top >= area.bottom || bottom <= area.top))
                || visitor.onRect(left, top, right, bottom);
    }

    static boolean visitClippedRect(@Nullable RectF area, Visitor visitor, RectF clip,
                                    float left, float top, float right, float bottom) {
        return visitRect(area, visitor, Math.max(left, clip.left), Math.max(top, clip.top),
                Math.min(right, clip.right), Math.min(bottom, clip.bottom));
    }

    /** 文字查询返回可见字形的紧外框；scratch 由调用方复用。 */
    static boolean visitText(@Nullable RectF area, Visitor visitor, @Nullable RectF clip,
                             Paint paint, String text, float x, float baseline, Rect scratch) {
        if (text.isEmpty()) return true;
        paint.getTextBounds(text, 0, text.length(), scratch);
        if (paint.getTextAlign() == Paint.Align.RIGHT) x -= paint.measureText(text);
        else if (paint.getTextAlign() == Paint.Align.CENTER) x -= paint.measureText(text) / 2f;
        return clip == null
                ? visitRect(area, visitor, x + scratch.left, baseline + scratch.top, x + scratch.right, baseline + scratch.bottom)
                : visitClippedRect(area, visitor, clip, x + scratch.left, baseline + scratch.top, x + scratch.right, baseline + scratch.bottom);
    }

    /** 共用文字排版；绘制时直接提交，查询时才测量字形外框。 */
    static boolean drawOrVisitText(@Nullable Canvas canvas, @Nullable RectF area, Visitor visitor,
                                   @Nullable RectF clip, String text, float x, float baseline,
                                   Paint paint, Rect scratch) {
        if (canvas == null) return visitText(area, visitor, clip, paint, text, x, baseline, scratch);
        canvas.drawText(text, x, baseline, paint);
        return true;
    }
}
