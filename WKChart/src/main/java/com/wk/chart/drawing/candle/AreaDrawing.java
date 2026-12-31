package com.wk.chart.drawing.candle;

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
import com.wk.chart.enumeration.IndexType;
import com.wk.chart.interfaces.DrawingOutlineProvider;
import com.wk.chart.module.MainModule;
import com.wk.chart.render.CandleRender;

/**
 * <p>面积图组件</p>
 */
public class AreaDrawing extends IndexDrawing<CandleRender, MainModule> implements DrawingOutlineProvider {
    private final Paint paint = new Paint();
    private final Path path = new Path();
    private float[] vertices;
    private PolygonGeometry polygons;
    private IndexedPathGeometry query;

    public AreaDrawing() {
        super(IndexType.AREA);
    }

    @Override
    public void onLayoutComplete() {
        super.onLayoutComplete();
        CandleAttribute attribute = render.getAttribute();
        paint.setShader(new LinearGradient(0, viewRect.top, 0, viewRect.bottom,
                new int[]{
                        Utils.getColorWithAlpha(attribute.timeLineColor, attribute.shaderBeginColorAlpha),
                        Utils.getColorWithAlpha(attribute.timeLineColor, attribute.shaderEndColorAlpha)
                }, null, Shader.TileMode.CLAMP));
    }

    @Override
    public void computeEntries(int begin, int end, float[] extremum) {
        appendRuns(path, begin, end, begin, end);
    }

    private int mapVertices(int begin, int end) {
        vertices = CandleGeometry.ensurePointCapacity(vertices, (end - begin + 2) * 2);
        return CandleGeometry.mapCloses(render, chartModule, begin, end, vertices);
    }

    private int setEndpoints(int begin, int end, int visibleBegin, int visibleEnd) {
        int count = (end - begin + 2) * 2;
        vertices[0] = begin == visibleBegin && begin != 0 ? viewRect.left : vertices[2];
        vertices[1] = vertices[3];
        vertices[count - 2] = end == visibleEnd && end != render.getAdapter().getCount()
                ? viewRect.right : vertices[count - 4];
        vertices[count - 1] = vertices[count - 3];
        return count;
    }

    private void appendRuns(Path target, int begin, int end, int visibleBegin, int visibleEnd) {
        for (int start = begin; start < end; ) {
            int stop = mapVertices(start, end);
            if (stop > start) appendPath(target, setEndpoints(start, stop, visibleBegin, visibleEnd));
            start = stop + 1;
        }
    }

    private void appendPath(Path target, int count) {
        target.moveTo(vertices[0], viewRect.bottom);
        for (int i = 0; i < count; i += 2) target.lineTo(vertices[i], vertices[i + 1]);
        target.lineTo(vertices[count - 2], viewRect.bottom);
        target.close();
    }

    @Override
    public boolean visitGeometry(@Nullable RectF area, Visitor visitor) {
        if (!hasGeometryInputs() || (polygons != null && polygons.isVisiting())) return true;
        int begin = render.getBegin();
        int end = Math.min(render.getEnd(), render.getAdapter().getCount());
        if (query == null) query = new IndexedPathGeometry();
        if (!query.prepareContinuous(render, chartModule, viewRect, area, begin, end, 0f)) return true;
        int stop = mapVertices(query.begin, query.end);
        int count = stop > query.begin ? setEndpoints(query.begin, stop, begin, end) : 0;
        if (stop < query.end) {
            query.path.rewind();
            if (count != 0) appendPath(query.path, count);
            appendRuns(query.path, stop + 1, query.end, begin, end);
            return query.visit(viewRect, area, null, visitor);
        }
        if (area != null && visitor instanceof PolygonVisitor polygon
                && PolygonGeometry.isForwardBand(vertices, count, viewRect.bottom)) {
            if (polygons == null) polygons = new PolygonGeometry();
            return polygons.visitBand(vertices, count, viewRect.bottom, 0f, 1f, viewRect, area, polygon);
        }
        query.path.rewind();
        appendPath(query.path, count);
        return query.visit(viewRect, area, null, visitor);
    }

    @Override
    public void onDraw(Canvas canvas, int begin, int end, float[] extremum) {
        canvas.save();
        canvas.clipRect(viewRect);
        canvas.drawPath(path, paint);
        path.rewind();
        canvas.restore();
    }
}
