
package com.wk.chart.drawing;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import androidx.annotation.Nullable;

import com.wk.chart.compat.attribute.BaseAttribute;
import com.wk.chart.drawing.base.AbsDrawing;
import com.wk.chart.entry.AbsEntry;
import com.wk.chart.enumeration.PositionType;
import com.wk.chart.interfaces.DrawingOutlineProvider;
import com.wk.chart.module.AbsModule;
import com.wk.chart.render.AbsRender;

/**
 * <p>边框组件</p>
 */

public class BorderDrawing extends AbsDrawing<AbsRender<?, ?>, AbsModule<AbsEntry>> implements DrawingOutlineProvider {
    private static final String TAG = "BorderDrawing";
    private BaseAttribute attribute;//配置文件
    private final int borderPosition;//边框位置
    private final Paint borderPaint = new Paint();//边框线画笔
    private final Path borderPath = new Path();//边框线绘制路径
    private float borderOffset;//边框偏移量

    public BorderDrawing() {
        this(PositionType.ALL);
    }

    public BorderDrawing(int positionType) {
        this.borderPosition = positionType;
    }

    @Override
    public void onInit(AbsRender<?, ?> render, AbsModule<AbsEntry> chartModule) {
        super.onInit(render, chartModule);
        attribute = render.getAttribute();

        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(attribute.borderWidth);
        borderPaint.setColor(attribute.borderColor);

        borderOffset = attribute.borderWidth / 2f;
    }

    @Override
    public float[] onInitMargin(float viewWidth, float viewHeight) {
        if (hasEdge(PositionType.START)) {
            margin[0] = attribute.borderWidth;
        }
        if (hasEdge(PositionType.TOP)) {
            margin[1] = attribute.borderWidth;
        }
        if (hasEdge(PositionType.END)) {
            margin[2] = attribute.borderWidth;
        }
        if (hasEdge(PositionType.BOTTOM)) {
            margin[3] = attribute.borderWidth;
        }
        return margin;
    }

    @Override
    public boolean marginOverlap() {
        return false;
    }

    @Override
    public void drawOver(Canvas canvas) {
        // 绘制外层边框线
        if (borderPath.isEmpty()) {
            return;
        }
        canvas.drawPath(borderPath, borderPaint);
    }

    @Override
    public void onLayoutComplete() {
        super.onLayoutComplete();
        borderPath.rewind();
        if (borderOffset <= 0f) return;
        float left = leftEdge(), top = topEdge(), right = rightEdge(), bottom = bottomEdge();
        if (hasEdge(PositionType.START)) {
            borderPath.moveTo(left, top);
            borderPath.lineTo(left, bottom);
        }
        if (hasEdge(PositionType.TOP)) {
            borderPath.moveTo(left, top);
            borderPath.lineTo(right, top);
        }
        if (hasEdge(PositionType.END)) {
            borderPath.moveTo(right, top);
            borderPath.lineTo(right, bottom);
        }
        if (hasEdge(PositionType.BOTTOM)) {
            borderPath.moveTo(left, bottom);
            borderPath.lineTo(right, bottom);
        }
    }

    @Override
    public boolean visitGeometry(@Nullable RectF area, Visitor visitor) {
        if (!isGeometryReady() || borderOffset <= 0f) return true;
        float left = leftEdge(), top = topEdge(), right = rightEdge(), bottom = bottomEdge();
        return (!hasEdge(PositionType.START)
                    || DrawingOutlineProvider.visitRect(area, visitor, left - borderOffset, top, left + borderOffset, bottom))
                && (!hasEdge(PositionType.TOP)
                    || DrawingOutlineProvider.visitRect(area, visitor, left, top - borderOffset, right, top + borderOffset))
                && (!hasEdge(PositionType.END)
                    || DrawingOutlineProvider.visitRect(area, visitor, right - borderOffset, top, right + borderOffset, bottom))
                && (!hasEdge(PositionType.BOTTOM)
                    || DrawingOutlineProvider.visitRect(area, visitor, left, bottom - borderOffset, right, bottom + borderOffset));
    }

    private boolean hasEdge(int edge) {
        return borderPosition == PositionType.ALL || (borderPosition & edge) != 0;
    }

    private float leftEdge() {
        return viewRect.left - borderOffset;
    }

    private float topEdge() {
        return viewRect.top - borderOffset;
    }

    private float rightEdge() {
        return viewRect.right + borderOffset;
    }

    private float bottomEdge() {
        return viewRect.bottom + borderOffset;
    }
}
