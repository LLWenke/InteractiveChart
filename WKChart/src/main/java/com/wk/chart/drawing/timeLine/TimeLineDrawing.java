
package com.wk.chart.drawing.timeLine;


import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;

import androidx.annotation.Nullable;

import com.wk.chart.compat.Utils;
import com.wk.chart.compat.attribute.CandleAttribute;
import com.wk.chart.drawing.base.IndexDrawing;
import com.wk.chart.drawing.base.IndexedPathGeometry;
import com.wk.chart.drawing.base.PolygonGeometry;
import com.wk.chart.drawing.candle.CandleGeometry;
import com.wk.chart.enumeration.IndexType;
import com.wk.chart.interfaces.DrawingOutlineProvider;
import com.wk.chart.module.MainModule;
import com.wk.chart.render.CandleRender;

/**
 * <p>分时图组件</p>
 */

public class TimeLineDrawing extends IndexDrawing<CandleRender, MainModule> implements DrawingOutlineProvider {
    private CandleAttribute attribute;//配置文件
    // 分时折线画笔(绘制path 尽量不开抗锯齿)
    private final Paint timelinePaint = new Paint();
    // 分时阴影画笔(绘制path 尽量不开抗锯齿)
    private final Paint timeShaderPaint = new Paint();
    // 分时折线绘制路径
    private final Path timelinePath = new Path();
    // 分时阴影绘制路径
    private final Path timeShaderPath = new Path();
    private IndexedPathGeometry query;
    private Path queryFill;
    private PolygonGeometry polygons;
    private float[] vertices;
    private float strokeWidth, miterLimit;

    public TimeLineDrawing() {
        super(IndexType.TIME_LINE);
    }

    @Override
    public void onInit(CandleRender render, MainModule chartModule) {
        super.onInit(render, chartModule);
        attribute = render.getAttribute();

        timelinePaint.setStrokeWidth(attribute.timeLineWidth);
        strokeWidth = timelinePaint.getStrokeWidth();
        miterLimit = timelinePaint.getStrokeMiter();
        timelinePaint.setColor(attribute.timeLineColor);
        timelinePaint.setStyle(Paint.Style.STROKE);
    }

    @Override
    public void computeEntries(int begin, int end, float[] extremum) {
        appendRuns(timelinePath, timeShaderPath, begin, end, begin, end);
    }

    private int mapVertices(int begin, int end) {
        vertices = CandleGeometry.ensurePointCapacity(vertices, (end - begin + 1) * 2);
        return CandleGeometry.mapCloses(render, chartModule, begin, end, vertices);
    }

    /** 绘制和查询共用首尾延伸规则；行情缺口处不延伸。 */
    private int setEndpoints(int begin, int end, int visibleBegin, int visibleEnd) {
        int count = (end - begin + 1) * 2;
        vertices[0] = begin == visibleBegin && begin != 0 ? viewRect.left : vertices[2];
        vertices[1] = vertices[3];
        if (end == visibleEnd && end != render.getAdapter().getCount()) vertices[count - 2] = viewRect.right;
        return count;
    }

    private void appendRuns(Path line, Path fill, int begin, int end, int visibleBegin, int visibleEnd) {
        for (int start = begin; start < end; ) {
            int stop = mapVertices(start, end);
            if (stop > start) appendPaths(line, fill, setEndpoints(start, stop, visibleBegin, visibleEnd));
            start = stop + 1;
        }
    }

    private void appendPaths(Path line, Path fill, int count) {
        line.moveTo(vertices[0], vertices[1]);
        fill.moveTo(vertices[0], viewRect.bottom);
        fill.lineTo(vertices[0], vertices[1]);
        for (int i = 2; i < count; i += 2) {
            line.lineTo(vertices[i], vertices[i + 1]);
            fill.lineTo(vertices[i], vertices[i + 1]);
        }
        fill.lineTo(vertices[count - 2], viewRect.bottom);
    }

    @Override
    public boolean visitGeometry(@Nullable RectF area, Visitor visitor) {
        if (!hasGeometryInputs() || (polygons != null && polygons.isVisiting())) return true;
        int begin = render.getBegin();
        int end = render.getEnd();
        if (query == null) {
            query = new IndexedPathGeometry();
            queryFill = new Path();
        }
        // 包含描边的斜接和零宽描边。
        if (!query.prepareContinuous(render, chartModule, viewRect, area, begin, end,
                Math.max(1f, strokeWidth))) return true;
        int stop = mapVertices(query.begin, query.end);
        int count = stop > query.begin ? setEndpoints(query.begin, stop, begin, end) : 0;
        if (stop == query.end && area != null && visitor instanceof PolygonVisitor polygon
                && PolygonGeometry.isForwardBand(vertices, count, viewRect.bottom)) {
            if (polygons == null) polygons = new PolygonGeometry();
            return polygons.visitBand(vertices, count, viewRect.bottom, (strokeWidth == 0f ? 0.5f : strokeWidth * 0.5f),
                    miterLimit, viewRect, area, polygon);
        }
        query.path.rewind();
        queryFill.rewind();
        if (count != 0) appendPaths(query.path, queryFill, count);
        if (stop < query.end) appendRuns(query.path, queryFill, stop + 1, query.end, begin, end);
        return query.visit(viewRect, area, timelinePaint, visitor)
                && query.visit(viewRect, area, queryFill, null, visitor);
    }

    @Override
    public void onDraw(Canvas canvas, int begin, int end, float[] extremum) {
        canvas.save();
        canvas.clipRect(viewRect);
        canvas.drawPath(timelinePath, timelinePaint);
        canvas.drawPath(timeShaderPath, timeShaderPaint);
        timelinePath.rewind();
        timeShaderPath.rewind();
        canvas.restore();
    }

    @Override
    public void onLayoutComplete() {
        super.onLayoutComplete();
        timeShaderPaint.setShader(
                new LinearGradient(0, viewRect.top, 0, viewRect.bottom,
                        new int[]{Utils.getColorWithAlpha(
                                attribute.timeLineColor,
                                attribute.shaderBeginColorAlpha
                        )
                                , Utils.getColorWithAlpha(
                                attribute.timeLineColor,
                                attribute.shaderEndColorAlpha
                        )},
                        null, Shader.TileMode.REPEAT
                ));
    }
}
