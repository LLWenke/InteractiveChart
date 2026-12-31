package com.wk.chart.drawing;


import android.annotation.SuppressLint;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import com.wk.chart.interfaces.DrawingOutlineProvider;
import com.wk.chart.drawing.base.PathGeometry;

import com.wk.chart.compat.attribute.CandleAttribute;
import com.wk.chart.drawing.base.AbsDrawing;
import com.wk.chart.drawing.child.AxisTextMarker;
import com.wk.chart.drawing.child.GridTextMarker;
import com.wk.chart.entry.CandleEntry;
import com.wk.chart.entry.ValueEntry;
import com.wk.chart.enumeration.HighLightStyle;
import com.wk.chart.enumeration.IndexType;
import com.wk.chart.module.AbsModule;
import com.wk.chart.module.FloatModule;
import com.wk.chart.module.IndexModule;
import com.wk.chart.module.MainModule;
import com.wk.chart.render.CandleRender;

/**
 * <p>HighlightDrawing</p>
 */

public class HighlightDrawing extends AbsDrawing<CandleRender, FloatModule> implements DrawingOutlineProvider {
    private static final String TAG = "HighlightDrawing";
    private CandleAttribute attribute;//配置文件
    private final AxisTextMarker axisTextMarker;//axis标签
    private final GridTextMarker gridTextMarker;//grid标签
    private final Paint axisHighlightPaint = new Paint(); //axis高亮线条画笔
    private final Paint gridHighlightPaint = new Paint(); //grid高亮线条画笔
    private PathGeometry geometry;
    private final Path highlightPath = new Path();//高亮线绘制路径
    private final float[] highlightPoint = new float[2];//高亮线条x，y

    public HighlightDrawing(AxisTextMarker axisTextMarker, GridTextMarker gridTextMarker) {
        this.axisTextMarker = axisTextMarker;
        this.gridTextMarker = gridTextMarker;
    }

    @Override
    public void onInit(CandleRender render, FloatModule chartModule) {
        super.onInit(render, chartModule);
        attribute = render.getAttribute();
        axisHighlightPaint.setStyle(Paint.Style.STROKE);
        axisHighlightPaint.setColor(attribute.axisHighlightColor);
        gridHighlightPaint.setStyle(Paint.Style.STROKE);
        gridHighlightPaint.setColor(attribute.gridHighlightColor);
        if (attribute.highLightStyle == HighLightStyle.DOTTED) {
            DashPathEffect dashPathEffect = new DashPathEffect(new float[]{10f, 5f}, 0);
            axisHighlightPaint.setPathEffect(dashPathEffect);
            gridHighlightPaint.setPathEffect(dashPathEffect);
        }
        if (null != axisTextMarker) {
            axisTextMarker.onInit(render, chartModule);
        }
        if (null != gridTextMarker) {
            gridTextMarker.onInit(render, chartModule);
        }
    }

    @Override
    public float[] onInitMargin(float viewWidth, float viewHeight) {
        if (null != axisTextMarker) {
            float[] markerMargin = axisTextMarker.onInitMargin(viewWidth, viewHeight);
            margin[0] = Math.max(margin[0], markerMargin[0]);
            margin[1] = Math.max(margin[1], markerMargin[1]);
            margin[2] = Math.max(margin[2], markerMargin[2]);
            margin[3] = Math.max(margin[3], markerMargin[3]);
        }
        if (null != gridTextMarker) {
            float[] markerMargin = gridTextMarker.onInitMargin(viewWidth, viewHeight);
            margin[0] = Math.max(margin[0], markerMargin[0]);
            margin[1] = Math.max(margin[1], markerMargin[1]);
            margin[2] = Math.max(margin[2], markerMargin[2]);
            margin[3] = Math.max(margin[3], markerMargin[3]);
        }
        return margin;
    }

    @SuppressLint("SwitchIntDef")
    @Override
    public void drawOver(Canvas canvas) {
        drawHighlight(canvas, null, null);
    }

    @Override
    public boolean visitGeometry(RectF area, Visitor visitor) {
        return !hasGeometryInputs() || drawHighlight(null, area, visitor);
    }

    private boolean drawHighlight(Canvas canvas, RectF area, Visitor visitor) {
        if (!render.hasHighlightEntry()) return true;
        float left, top, right, bottom;
        String axisMarkerText, gridMarkerText;
        float[] axisMarkerBuffer, gridMarkerBuffer;
        float highlightX = render.getHighlightPoint()[0];
        float highlightY = render.getHighlightPoint()[1];
        CandleEntry entry = render.getAdapter().getItem(render.getHighlightIndex());
        //获取当前焦点区域内的图表模型
        AbsModule<?> focusModule = attribute.axisHighlightLabelAutoSelect ?
                render.getFocusModule() : render.getMainModule();
        if (canvas == null && !render.hasGeometryInputs(focusModule)) return true;
        boolean main = focusModule instanceof MainModule;
        ValueEntry value = main ? entry.findCloseValue()
                : focusModule instanceof IndexModule<?> index && index.getPrimaryIndexType() == IndexType.VOLUME
                ? entry.getIndexValue(IndexType.VOLUME, 0) : null;
        if (value != null) {
            highlightPoint[0] = 0f;
            highlightPoint[1] = (float) value.value;
            render.mapPoints(focusModule.getMatrix(), highlightPoint);
            axisMarkerText = value.valueFormat;
        } else {
            highlightPoint[0] = highlightX;
            highlightPoint[1] = highlightY;
            render.invertMapPoints(focusModule.getMatrix(), highlightPoint);
            axisMarkerText = render.getAdapter().getValueFormatter().formatFixed(
                    highlightPoint[1], render.getAdapter().getScale().getQuoteScale());
            highlightPoint[1] = highlightY;
        }
        gridMarkerText = entry.getTimeText();
        highlightPoint[0] = highlightX;
        //axis标签位置区域计算
        float[] drawingNonOverlapMargin = focusModule.getDrawingNonOverlapMargin();
        RectF rect = focusModule.getRect();
        if (null == axisTextMarker) {
            left = rect.left;
            right = rect.right;
        } else {
            axisMarkerBuffer = axisTextMarker.onMeasureChildView(rect,
                    drawingNonOverlapMargin,
                    highlightPoint[0],
                    highlightPoint[1],
                    axisMarkerText,
                    !main
            );
            if (axisMarkerBuffer[0] < (rect.left + rect.width() / 2f)) {
                left = axisMarkerBuffer[2];
                right = rect.right;
            } else {
                left = rect.left;
                right = axisMarkerBuffer[0];
            }
        }
        //grid标签位置区域计算
        drawingNonOverlapMargin = chartModule.getDrawingNonOverlapMargin();
        rect = viewRect;
        if (null == gridTextMarker) {
            top = rect.top;
            bottom = rect.bottom;
        } else {
            gridMarkerBuffer = gridTextMarker.onMeasureChildView(rect,
                    drawingNonOverlapMargin,
                    highlightPoint[0],
                    highlightPoint[1],
                    gridMarkerText,
                    true
            );
            if (gridMarkerBuffer[1] < (rect.top + rect.height() / 2f)) {
                top = gridMarkerBuffer[3];
                bottom = rect.bottom;
            } else {
                top = rect.top;
                bottom = gridMarkerBuffer[1];
            }
        }
        //绘制高亮线
        if (attribute.highLightStyle != HighLightStyle.NONE) {
            //设置高亮线宽度
            float pointWidth = render.getSubtractSpacePointWidth();
            setStrokeWidth(axisHighlightPaint, attribute.axisHighlightAutoWidth ? pointWidth : attribute.lineWidth);
            setStrokeWidth(gridHighlightPaint, attribute.gridHighlightAutoWidth ? pointWidth : attribute.lineWidth);
            //绘制axis高亮线
            highlightPath.moveTo(left, highlightPoint[1]);
            highlightPath.lineTo(right, highlightPoint[1]);
            if (!drawPath(canvas, area, visitor, axisHighlightPaint)) return false;
            //绘制grid高亮线
            highlightPath.moveTo(highlightPoint[0], top);
            highlightPath.lineTo(highlightPoint[0], bottom);
            if (!drawPath(canvas, area, visitor, gridHighlightPaint)) return false;
        }
        //绘制标签
        if (null != axisTextMarker) {
            if (canvas != null) axisTextMarker.onChildViewDraw(canvas, axisMarkerText);
            else if (!axisTextMarker.visitGeometry(axisMarkerText, area, visitor)) return false;
        }
        if (null != gridTextMarker) {
            if (canvas != null) gridTextMarker.onChildViewDraw(canvas, gridMarkerText);
            else return gridTextMarker.visitGeometry(gridMarkerText, area, visitor);
        }
        return true;
    }

    private boolean drawPath(Canvas canvas, RectF area, Visitor visitor, Paint paint) {
        try {
            if (canvas != null) {
                canvas.drawPath(highlightPath, paint);
                return true;
            }
            if (geometry == null) geometry = new PathGeometry();
            return geometry.visit(highlightPath, paint, null, area, visitor);
        } finally {
            highlightPath.rewind();
        }
    }

    private static void setStrokeWidth(Paint paint, float width) {
        if (paint.getStrokeWidth() != width) paint.setStrokeWidth(width);
    }
}
