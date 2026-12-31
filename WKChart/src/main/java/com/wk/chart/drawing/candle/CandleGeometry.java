package com.wk.chart.drawing.candle;

import com.wk.chart.entry.CandleEntry;
import com.wk.chart.entry.ValueEntry;
import com.wk.chart.module.MainModule;
import com.wk.chart.render.CandleRender;

/**
 * 主图数据坐标推导；输出由调用方复用。
 */
public final class CandleGeometry {
    static final int MISSING = -1;
    static final int INCREASING = 0;
    static final int DECREASING = 1;

    private CandleGeometry() {
    }

    /**
     * 行情列和实体的上下边，供蜡烛图和美国线批量绘制。
     */
    static int mapBody(CandleRender render, MainModule module, CandleEntry entry, int index, float[] points) {
        int direction = writeBody(render, entry, index, points, 0);
        if (direction != MISSING) render.mapPoints(module.getMatrix(), points);
        return direction;
    }

    static int writeBody(CandleRender render, CandleEntry entry, int index, float[] points, int offset) {
        ValueEntry[] values = entry.getOhlcValues();
        if (values == null) return MISSING;
        double open = values[0].value, close = values[3].value;
        boolean decreasing = close < open;
        points[offset] = index + render.pointsSpace;
        points[offset + 2] = index + 1 - render.pointsSpace;
        points[offset + 1] = (float) values[1].value;
        points[offset + 3] = (float) values[2].value;
        points[offset + 4] = points[offset + 6] = index;
        points[offset + 5] = (float) (decreasing ? open : close);
        points[offset + 7] = (float) (decreasing ? close : open);
        return decreasing ? DECREASING : INCREASING;
    }

    public static float[] ensurePointCapacity(float[] points, int capacity) {
        if (points == null || points.length < capacity) {
            points = new float[Math.max(capacity, points == null ? 32 : points.length * 2)];
        }
        return points;
    }

    /**
     * 映射到首个缺项或 end 并返回截止下标；首尾留给调用方写端点。
     */
    public static int mapCloses(CandleRender render, MainModule module, int begin, int end, float[] points) {
        var adapter = render.getAdapter();
        int offset = 2;
        int i = begin;
        for (; i < end; i++) {
            ValueEntry close = adapter.getItem(i).findCloseValue();
            if (close == null) break;
            points[offset++] = i + 0.5f;
            points[offset++] = (float) close.value;
        }
        if (i > begin) render.mapPointBatch(module.getMatrix(), points, 2, i - begin);
        return i;
    }
}
