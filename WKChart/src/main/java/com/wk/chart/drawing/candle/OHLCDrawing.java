package com.wk.chart.drawing.candle;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

import androidx.annotation.Nullable;

import java.util.Arrays;

import com.wk.chart.compat.attribute.CandleAttribute;
import com.wk.chart.drawing.base.IndexDrawing;
import com.wk.chart.drawing.base.IndexedPathGeometry;
import com.wk.chart.entry.CandleEntry;
import com.wk.chart.enumeration.IndexType;
import com.wk.chart.interfaces.DrawingOutlineProvider;
import com.wk.chart.interfaces.IndexedOutlineProvider;
import com.wk.chart.module.MainModule;
import com.wk.chart.render.CandleRender;

/**
 * <p>美国线组件</p>
 */
public class OHLCDrawing extends IndexDrawing<CandleRender, MainModule> implements IndexedOutlineProvider {
    private IndexedPathGeometry geometryQuery;
    private final Paint increasingPaint = new Paint();
    private final Paint decreasingPaint = new Paint();
    private float[] increasingLines = new float[0], decreasingLines = new float[0];
    private int increasingCount, decreasingCount;
    private final float[] points = new float[8];
    private float halfStroke;

    public OHLCDrawing() {
        super(IndexType.OHLC);
    }

    @Override
    public void onInit(CandleRender render, MainModule chartModule) {
        super.onInit(render, chartModule);
        CandleAttribute attribute = render.getAttribute();

        increasingPaint.setStyle(Paint.Style.STROKE);
        increasingPaint.setStrokeWidth(attribute.pointBorderWidth);
        increasingPaint.setColor(attribute.increasingColor);
        float width = increasingPaint.getStrokeWidth();
        halfStroke = width == 0f ? 0.5f : width * 0.5f;

        decreasingPaint.setStyle(Paint.Style.STROKE);
        decreasingPaint.setStrokeWidth(attribute.pointBorderWidth);
        decreasingPaint.setColor(attribute.decreasingColor);
    }

    @Override
    public void onComputation(int begin, int end, int current, float[] extremum) {
        CandleEntry entry = render.getAdapter().getItem(current);
        int direction = CandleGeometry.mapBody(render, chartModule, entry, current, points);
        if (direction == CandleGeometry.MISSING) return;
        if (direction == CandleGeometry.DECREASING) {
            if (decreasingCount == decreasingLines.length) decreasingLines = grow(decreasingLines);
            trace(decreasingLines, decreasingCount, true, null, null);
            decreasingCount += 12;
        } else {
            if (increasingCount == increasingLines.length) increasingLines = grow(increasingLines);
            trace(increasingLines, increasingCount, false, null, null);
            increasingCount += 12;
        }
    }

    private static float[] grow(float[] lines) {
        return Arrays.copyOf(lines, Math.max(192, lines.length * 2));
    }

    /** 三条独立线段使用平头描边，几何就是各自的描边矩形。 */
    private boolean trace(float[] lines, int offset, boolean decreasing, RectF area, Visitor visitor) {
        float left = points[0], right = points[2], center = left + (right - left) / 2f;
        float high = points[1], low = points[3];
        float open = points[decreasing ? 5 : 7], close = points[decreasing ? 7 : 5];
        if (lines == null) {
            return visitBar(area, visitor, center - halfStroke, Math.min(high, low), center + halfStroke, Math.max(high, low))
                    && visitBar(area, visitor, Math.min(left, center), open - halfStroke, Math.max(left, center), open + halfStroke)
                    && visitBar(area, visitor, Math.min(center, right), close - halfStroke, Math.max(center, right), close + halfStroke);
        }
        lines[offset] = center;
        lines[offset + 1] = high;
        lines[offset + 2] = center;
        lines[offset + 3] = low;
        lines[offset + 4] = left;
        lines[offset + 5] = open;
        lines[offset + 6] = center;
        lines[offset + 7] = open;
        lines[offset + 8] = center;
        lines[offset + 9] = close;
        lines[offset + 10] = right;
        lines[offset + 11] = close;
        return true;
    }

    private boolean visitBar(RectF area, Visitor visitor, float left, float top, float right, float bottom) {
        return DrawingOutlineProvider.visitClippedRect(area, visitor, viewRect, left, top, right, bottom);
    }

    @Override
    public boolean visitGeometry(int begin, int end, @Nullable RectF area, Visitor visitor) {
        if (!hasGeometryInputs()) return true;
        if (geometryQuery == null) geometryQuery = new IndexedPathGeometry();
        if (!geometryQuery.prepare(render, chartModule, viewRect, area, begin, end, halfStroke)) return true;
        var adapter = render.getAdapter();
        for (int index = geometryQuery.begin; index < geometryQuery.end; index++) {
            int direction = CandleGeometry.mapBody(render, chartModule, adapter.getItem(index), index, points);
            if (direction == CandleGeometry.MISSING) continue;
            if (!trace(null, 0, direction == CandleGeometry.DECREASING, area, visitor)) return false;
        }
        return true;
    }

    @Override
    public void onDraw(Canvas canvas, int begin, int end, float[] extremum) {
        canvas.save();
        canvas.clipRect(viewRect);
        if (decreasingCount != 0) canvas.drawLines(decreasingLines, 0, decreasingCount, decreasingPaint);
        if (increasingCount != 0) canvas.drawLines(increasingLines, 0, increasingCount, increasingPaint);
        decreasingCount = increasingCount = 0;
        canvas.restore();
    }
}
