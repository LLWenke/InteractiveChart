
package com.wk.chart.drawing.depth;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.text.TextPaint;

import com.wk.chart.interfaces.DrawingOutlineProvider;

import static com.wk.chart.interfaces.DrawingOutlineProvider.drawOrVisitText;

import com.wk.chart.compat.FontStyle;
import com.wk.chart.compat.Utils;
import com.wk.chart.compat.attribute.DepthAttribute;
import com.wk.chart.drawing.base.IndexDrawing;
import com.wk.chart.entry.DepthEntry;
import com.wk.chart.entry.ValueEntry;
import com.wk.chart.enumeration.DepthGridStyle;
import com.wk.chart.enumeration.IndexType;
import com.wk.chart.module.DepthModule;
import com.wk.chart.render.DepthRender;

/**
 * <p>深度图grid轴组件</p>
 */

public class DepthGridDrawing extends IndexDrawing<DepthRender, DepthModule> implements DrawingOutlineProvider {
    //配置文件
    private DepthAttribute attribute;
    // Grid 轴标签的画笔
    private final TextPaint gridLabelPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    //用于测量文字的实际占用区域
    private final Rect rect = new Rect();
    //坐标点
    private final float[] pointCache = new float[2];
    //深度盘口的两条买卖的价格数据
    private final ValueEntry[] depthGap = new ValueEntry[2];
    //当前entry的类型
    private final Rect textBounds = new Rect();
    //区域宽度,gridLabel的 Grid 轴坐标
    private float regionWidth, gridLabelY;

    public DepthGridDrawing() {
        super(IndexType.DEPTH);
    }

    @Override
    public void onInit(DepthRender render, DepthModule chartModule) {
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
        margin[3] = (float) Math.ceil(attribute.axisLabelMarginVertical * 2f + rect.height());
        return margin;
    }

    @Override
    public void computeEntries(int begin, int end, float[] extremum) {
        if (attribute.depthGridStyle == DepthGridStyle.GAP_STYLE) computeGap(begin, end);
    }

    private void computeGap(int begin, int end) {
        int previousType = -1;
        depthGap[0] = depthGap[1] = null;
        for (int i = begin; i < end; i++) {
            DepthEntry entry = render.getAdapter().getItem(i);
            if (previousType != entry.getType()) {
                previousType = entry.getType();
                depthGap[previousType] = entry.getPrice();
            }
        }
    }

    @Override
    public void onDraw(Canvas canvas, int begin, int end, float[] extremum) {
        drawLabels(canvas, null, null, begin, end);
    }

    @Override
    public boolean visitGeometry(RectF area, Visitor visitor) {
        return !hasGeometryInputs() || drawLabels(null, area, visitor, render.getBegin(), render.getEnd());
    }

    private boolean drawLabels(Canvas canvas, RectF area, Visitor visitor, int begin, int end) {
        //绘制盘口价格或者刻度值（取决于depthGridStyle）
        if (attribute.depthGridStyle == DepthGridStyle.GAP_STYLE) {
            if (canvas == null) computeGap(begin, end);
            for (int i = 0; i < depthGap.length; i++) {
                if (depthGap[i] == null) continue;
                pointCache[0] = (float) depthGap[i].value;
                render.mapPoints(chartModule.getMatrix(), pointCache);
                float textCentre = gridLabelPaint.measureText(depthGap[i].valueFormat) / 2f;
                float left = viewRect.left + textCentre;
                float right = viewRect.right - textCentre;
                pointCache[0] += ((i & 1) == 0 ? -textCentre - chartModule.getXOffset()
                        : textCentre + chartModule.getXOffset());
                if (pointCache[0] < left) {
                    pointCache[0] = left;
                } else if (pointCache[0] > right) {
                    pointCache[0] = right;
                }
                if (!drawOrVisitText(canvas, area, visitor, null, depthGap[i].valueFormat, pointCache[0], gridLabelY, gridLabelPaint, textBounds)) return false;
            }
        } else {
            String value;
            //绘制最小值
            value = chartModule.getMinX().valueFormat;
            pointCache[0] = viewRect.left + gridLabelPaint.measureText(value) / 2f;
            if (!drawOrVisitText(canvas, area, visitor, null, value, pointCache[0], gridLabelY, gridLabelPaint, textBounds)) return false;
            //绘制最大值
            value = chartModule.getMaxX().valueFormat;
            pointCache[0] = viewRect.right - gridLabelPaint.measureText(value) / 2f;
            if (!drawOrVisitText(canvas, area, visitor, null, value, pointCache[0], gridLabelY, gridLabelPaint, textBounds)) return false;
            for (int i = 1; i < attribute.gridCount; i++) {
                float x = viewRect.left + i * regionWidth;
                pointCache[0] = x - (i > (attribute.gridCount >> 1) ? chartModule.getXOffset() :
                        -chartModule.getXOffset());
                render.invertMapPoints(render.getMainModule().getMatrix(), pointCache);
                value = render.getAdapter().getValueFormatter().formatFixed(pointCache[0],
                        render.getAdapter().getScale().getQuoteScale()
                );
                pointCache[0] = x;
                if (!drawOrVisitText(canvas, area, visitor, null, value, pointCache[0], gridLabelY, gridLabelPaint, textBounds)) return false;
            }
        }
        return true;
    }

    @Override
    public void onLayoutComplete() {
        super.onLayoutComplete();
        //非重叠边距
        float[] drawingNonOverlapMargin = chartModule.getDrawingNonOverlapMargin();
        regionWidth = viewRect.width() / (float) (attribute.gridCount - 1);
        gridLabelY =
                viewRect.bottom + rect.height() + drawingNonOverlapMargin[3] + attribute.axisLabelMarginVertical;
    }

}
