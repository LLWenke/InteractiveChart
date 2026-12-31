
package com.wk.chart.drawing.depth;


import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;

import com.wk.chart.adapter.DepthAdapter;
import com.wk.chart.compat.Utils;
import com.wk.chart.compat.attribute.DepthAttribute;
import com.wk.chart.drawing.base.IndexDrawing;
import com.wk.chart.drawing.base.PathGeometry;
import com.wk.chart.interfaces.DrawingOutlineProvider;
import com.wk.chart.entry.DepthEntry;
import com.wk.chart.enumeration.IndexType;
import com.wk.chart.module.DepthModule;
import com.wk.chart.render.DepthRender;

/**
 * <p>深度图组件</p>
 */

public class DepthDrawing extends IndexDrawing<DepthRender, DepthModule> implements DrawingOutlineProvider {
    private static final String TAG = "DepthDrawing";
    private DepthAttribute attribute;//配置文件
    // 买单折线画笔(绘制path 尽量不开抗锯齿)
    private final Paint bidPolylinePaint = new Paint();
    // 卖单折线画笔(绘制path 尽量不开抗锯齿)
    private final Paint askPolylinePaint = new Paint();
    // 买单阴影画笔(绘制path 尽量不开抗锯齿)
    private final Paint bidShaderPaint = new Paint();
    // 卖单阴影画笔(绘制path 尽量不开抗锯齿)
    private final Paint askShaderPaint = new Paint();
    // 买单绘制路径
    private final Path bidPath = new Path();
    // 卖单绘制路径
    private final Path askPath = new Path();
    private PathGeometry geometry;
    private Path queryPath;
    // 路径位置信息
    private final float[] pathPts = new float[2];
    // 当前entry的类型
    private int previousType = -1;
    //用于判断是否计算高亮元素
    private float left, right;
    //用于修正折线偏移量
    private float offset;

    public DepthDrawing() {
        super(IndexType.DEPTH);
    }

    @Override
    public void onInit(DepthRender render, DepthModule chartModule) {
        super.onInit(render, chartModule);
        attribute = render.getAttribute();

        bidPolylinePaint.setStrokeWidth(attribute.polylineWidth);
        bidPolylinePaint.setColor(attribute.increasingColor);
        bidPolylinePaint.setStyle(Paint.Style.STROKE);

        askPolylinePaint.setStrokeWidth(attribute.polylineWidth);
        askPolylinePaint.setColor(attribute.decreasingColor);
        askPolylinePaint.setStyle(Paint.Style.STROKE);
    }

    @Override
    public void readyComputation(Canvas canvas, int begin, int end, float[] extremum) {
        previousType = -1;
    }

    @Override
    public void onComputation(int begin, int end, int current, float[] extremum) {
        DepthEntry entry = render.getAdapter().getItem(current);
        int type = entry.getType();
        appendStep(type == DepthAdapter.BID ? bidPath : askPath, entry, current, end,
                type != previousType, render.isHighlight());
        previousType = type;
    }

    private void appendStep(Path path, DepthEntry entry, int current, int end, boolean first, boolean highlight) {
        int type = entry.getType();
        float xOffset = type == DepthAdapter.BID ? -offset : offset;
        pathPts[0] = (float) entry.getPrice().value;
        pathPts[1] = (float) entry.getTotalAmount().value;
        render.mapPoints(chartModule.getMatrix(), pathPts, xOffset, 0);
        float x0 = pathPts[0];
        if (first) path.moveTo(x0, viewRect.bottom);
        path.lineTo(x0, pathPts[1]);

        float x1 = right;
        if (current + 1 < end) {
            DepthEntry next = render.getAdapter().getItem(current + 1);
            if (next.getType() == type) {
                pathPts[0] = (float) next.getPrice().value;
                pathPts[1] = (float) entry.getTotalAmount().value;
                render.mapPoints(chartModule.getMatrix(), pathPts, xOffset, 0);
                x1 = pathPts[0];
                path.lineTo(x1, pathPts[1]);
                if (highlight) render.resolveHighlightSegment(current, x0, x1, pathPts[1]);
                return;
            }
            x1 = left;
        }
        path.lineTo(x1, pathPts[1]);
        path.lineTo(x1, viewRect.bottom);
        if (highlight) render.resolveHighlightSegment(current, x0, x1, pathPts[1]);
    }

    @Override
    public boolean visitGeometry(RectF area, Visitor visitor) {
        if (!hasGeometryInputs() || viewRect.isEmpty()
                || (area != null && (area.isEmpty() || !RectF.intersects(viewRect, area)))) return true;
        if (geometry == null) {
            geometry = new PathGeometry();
            queryPath = new Path();
        }
        if (geometry.isVisiting()) return true;
        return visitSide(DepthAdapter.BID, bidPolylinePaint, area, visitor)
                && visitSide(DepthAdapter.ASK, askPolylinePaint, area, visitor);
    }

    private boolean visitSide(int side, Paint stroke, RectF area, Visitor visitor) {
        buildSide(side);
        return geometry.visit(queryPath, stroke, viewRect, area, visitor)
                && geometry.visit(queryPath, null, viewRect, area, visitor);
    }

    private void buildSide(int side) {
        queryPath.rewind();
        boolean first = true;
        int end = render.getEnd();
        for (int i = render.getBegin(); i < end; i++) {
            DepthEntry entry = render.getAdapter().getItem(i);
            if (entry.getType() == side) {
                appendStep(queryPath, entry, i, end, first, false);
                first = false;
            } else {
                first = true;
            }
        }
    }

    @Override
    public void onDraw(Canvas canvas, int begin, int end, float[] extremum) {
        canvas.save();
        canvas.clipRect(viewRect);
        canvas.drawPath(bidPath, bidShaderPaint);
        canvas.drawPath(askPath, askShaderPaint);
        canvas.drawPath(bidPath, bidPolylinePaint);
        canvas.drawPath(askPath, askPolylinePaint);
        bidPath.rewind();
        askPath.rewind();
        canvas.restore();
    }

    @Override
    public void onLayoutComplete() {
        super.onLayoutComplete();
        offset = chartModule.getXOffset();
        left = viewRect.left - attribute.polylineWidth;
        right = viewRect.right + attribute.polylineWidth;

        bidShaderPaint.setShader(new LinearGradient(0, viewRect.top, 0, viewRect.bottom,
                new int[]{Utils.getColorWithAlpha(attribute.increasingColor, attribute.shaderBeginColorAlpha)
                        , Utils.getColorWithAlpha(attribute.increasingColor, attribute.shaderEndColorAlpha)},
                null, Shader.TileMode.REPEAT));
        askShaderPaint.setShader(new LinearGradient(0, viewRect.top, 0, viewRect.bottom,
                new int[]{Utils.getColorWithAlpha(attribute.decreasingColor, attribute.shaderBeginColorAlpha)
                        , Utils.getColorWithAlpha(attribute.decreasingColor, attribute.shaderEndColorAlpha)},
                null, Shader.TileMode.REPEAT));
    }
}
