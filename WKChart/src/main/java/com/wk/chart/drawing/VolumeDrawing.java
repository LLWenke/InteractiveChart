package com.wk.chart.drawing;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import com.wk.chart.compat.Utils;
import com.wk.chart.compat.attribute.CandleAttribute;
import com.wk.chart.drawing.base.IndexDrawing;
import com.wk.chart.drawing.base.IndexedPathGeometry;
import com.wk.chart.interfaces.IndexedOutlineProvider;
import com.wk.chart.entry.CandleEntry;
import com.wk.chart.entry.IndexEntry;
import com.wk.chart.enumeration.IndexType;
import com.wk.chart.module.IndexModule;
import com.wk.chart.render.CandleRender;

/**
 * <p>交易量组件</p>
 */

public class VolumeDrawing extends IndexDrawing<CandleRender, IndexModule<IndexEntry>> implements IndexedOutlineProvider {
    private static final String TAG = "VolumeDrawing";
    private CandleAttribute attribute;//配置文件
    // 上涨画笔
    private final Paint increasingPaint = new Paint();
    // 下跌画笔
    private final Paint decreasingPaint = new Paint();
    // 上涨路径
    private final Path increasingPath = new Path();
    // 下跌路径
    private final Path decreasingPath = new Path();
    //数据点矩形坐标
    private IndexedPathGeometry geometryQuery;
    private final float[] rectBuffer = new float[4];
    //数据点矩形边框线偏移量
    private float pointBorderOffset;

    public VolumeDrawing() {
        super(IndexType.VOLUME);
    }

    @Override
    public void onInit(CandleRender render, IndexModule<IndexEntry> chartModule) {
        super.onInit(render, chartModule);
        attribute = render.getAttribute();

        increasingPaint.setStyle(attribute.increasingStyle);
        increasingPaint.setStrokeWidth(attribute.pointBorderWidth);
        increasingPaint.setColor(Utils.getColorWithAlpha(attribute.increasingColor
                , attribute.darkColorAlpha));

        decreasingPaint.setStyle(attribute.decreasingStyle);
        decreasingPaint.setStrokeWidth(attribute.pointBorderWidth);
        decreasingPaint.setColor(Utils.getColorWithAlpha(attribute.decreasingColor
                , attribute.darkColorAlpha));

        pointBorderOffset = attribute.pointBorderWidth / 2f;
    }

    @Override
    public void onComputation(int begin, int end, int current, float[] extremum) {
        CandleEntry entry = render.getAdapter().getItem(current);
        var volume = entry.getIndexValue(IndexType.VOLUME, 0);
        if (volume == null) return;
        boolean decreasing = isDecreasing(entry);
        append(decreasing ? decreasingPath : increasingPath, current, (float) volume.value, extremum[1], decreasing);
    }

    private static boolean isDecreasing(CandleEntry entry) {
        var values = entry.getOhlcValues();
        return values != null && values[3].value < values[0].value;
    }

    private void append(Path path, int current, float volume, float bottom, boolean decreasing) {
        boolean isStroke = (decreasing ? decreasingPaint : increasingPaint).getStyle() == Paint.Style.STROKE;
        // 计算 成交量的矩形坐标
        rectBuffer[0] = current + render.pointsSpace;
        rectBuffer[1] = volume;
        rectBuffer[2] = current + 1 - render.pointsSpace;
        rectBuffer[3] = bottom;
        render.mapPoints(chartModule.getMatrix(), rectBuffer);
        //边框偏移量修正
        if (isStroke) {
            rectBuffer[0] += pointBorderOffset;
            rectBuffer[2] -= pointBorderOffset;
            rectBuffer[1] += pointBorderOffset;
            rectBuffer[3] -= pointBorderOffset;
        }
        //无成交量的一字板
        if (rectBuffer[3] - rectBuffer[1] < attribute.pointBorderWidth) {
            rectBuffer[1] = rectBuffer[3];
            rectBuffer[1] -= attribute.pointBorderWidth;
        }
        path.addRect(rectBuffer[0], rectBuffer[1], rectBuffer[2], rectBuffer[3], Path.Direction.CW);
    }

    @Override
    public boolean visitGeometry(int begin, int end, RectF area, Visitor visitor) {
        if (!hasGeometryInputs()) return true;
        if (geometryQuery == null) geometryQuery = new IndexedPathGeometry();
        if (!geometryQuery.prepare(render, chartModule, viewRect, area, begin, end, attribute.pointBorderWidth)) return true;
        float bottom = chartModule.getViewport().getExtremum()[1];
        for (int i = geometryQuery.begin; i < geometryQuery.end; i++) {
            CandleEntry entry = render.getAdapter().getItem(i);
            var volume = entry.getIndexValue(IndexType.VOLUME, 0);
            if (volume == null) continue;
            boolean decreasing = isDecreasing(entry);
            geometryQuery.path.rewind();
            append(geometryQuery.path, i, (float) volume.value, bottom, decreasing);
            if (!geometryQuery.visit(viewRect, area, decreasing ? decreasingPaint : increasingPaint, visitor)) return false;
        }
        return true;
    }

    @Override
    public void onDraw(Canvas canvas, int begin, int end, float[] extremum) {
        canvas.save();
        canvas.clipRect(viewRect);
        decreasingPath.close();
        increasingPath.close();
        canvas.drawPath(decreasingPath, decreasingPaint);
        canvas.drawPath(increasingPath, increasingPaint);
        decreasingPath.rewind();
        increasingPath.rewind();
        canvas.restore();
    }
}
