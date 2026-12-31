
package com.wk.chart.drawing;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.text.TextPaint;

import com.wk.chart.interfaces.DrawingOutlineProvider;

import static com.wk.chart.interfaces.DrawingOutlineProvider.drawOrVisitText;

import com.wk.chart.compat.FontStyle;
import com.wk.chart.compat.Utils;
import com.wk.chart.compat.attribute.BaseAttribute;
import com.wk.chart.drawing.base.AbsDrawing;
import com.wk.chart.module.FloatModule;
import com.wk.chart.render.CandleRender;

/**
 * Grid轴标签绘制组件
 * <p>GridLabelDrawing</p>
 */

public class GridLabelDrawing extends AbsDrawing<CandleRender, FloatModule> implements DrawingOutlineProvider {
    private static final String TAG = "GridLabelDrawing";
    private BaseAttribute attribute;//配置文件
    private final TextPaint gridLabelPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG); // Grid 轴标签的画笔
    private final float[] gridBuffer = new float[2];
    private final Rect rect = new Rect(); //用于测量文字的实际占用区域
    private float gridLabelY;//gridLabel的Y轴坐标
    private final Rect textBounds = new Rect();

    @Override
    public void onInit(CandleRender render, FloatModule chartModule) {
        super.onInit(render, chartModule);
        attribute = render.getAttribute();

        gridLabelPaint.setTypeface(FontStyle.typeFace);
        gridLabelPaint.setTextSize(attribute.labelSize);
        gridLabelPaint.setColor(attribute.labelColor);
        gridLabelPaint.setTextAlign(Paint.Align.CENTER);

        Utils.measureTextArea(gridLabelPaint, rect);
    }

    @Override
    public float[] onInitMargin(float viewWidth, float viewHeight) {
        margin[3] = (float) Math.ceil(attribute.gridLabelMarginVertical * 2f + rect.height());
        return margin;
    }

    @Override
    public void onDraw(Canvas canvas, int begin, int end, float[] extremum) {
        drawLabels(canvas, null, null, begin, end);
    }

    @Override
    public boolean visitGeometry(RectF area, Visitor visitor) {
        return !isGeometryReady() || !render.hasGeometryInputs(render.getMainModule()) || drawLabels(null, area, visitor, render.getBegin(), render.getEnd());
    }

    private boolean drawLabels(Canvas canvas, RectF area, Visitor visitor, int begin, int end) {
        int lastPosition = render.getAdapter().getLastPosition();
        int interval = (int) Math.max(1, attribute.visibleCount / attribute.gridCount);
        if (area != null && area.isEmpty()) return true;
        int first = Math.max(1, begin);
        for (int i = first + (interval - first % interval) % interval; i < end && i != lastPosition; i += interval) {
            //每隔特定个 entry，记录一个 X 轴label的位置信息和值
            gridBuffer[0] = i + 0.5f;
            render.mapPoints(render.getMainModule().getMatrix(), gridBuffer);
            String label = render.getAdapter().getItem(i).getShortTimeText();
            if (!drawOrVisitText(canvas, area, visitor, null, label, gridBuffer[0], gridLabelY, gridLabelPaint, textBounds)) return false;
        }
        return true;
    }

    @Override
    public void onLayoutComplete() {
        super.onLayoutComplete();
        float[] drawingNonOverlapMargin = chartModule.getDrawingNonOverlapMargin();//非重叠边距
        gridLabelY = viewRect.bottom
                + drawingNonOverlapMargin[3]
                + attribute.gridLabelMarginVertical
                + rect.height();
    }
}
