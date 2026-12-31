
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
import com.wk.chart.entry.IndexConfigEntry;
import com.wk.chart.entry.ValueEntry;
import com.wk.chart.enumeration.IndexType;
import com.wk.chart.interfaces.DrawingOutlineProvider;
import com.wk.chart.module.IndexModule;
import com.wk.chart.render.CandleRender;

/**
 * <p>MACD 指标组件</p>
 */

public class MACDDrawing extends IndexDrawing<CandleRender, IndexModule<?>> implements IndexedOutlineProvider {
    private static final String TAG = "MACDDrawing";
    private CandleAttribute attribute;//配置文件

    private final Paint centerLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG); //中心线画笔

    private final Paint deaPaint = new Paint();
    private final Paint diffPaint = new Paint();
    // 上涨蜡烛图画笔
    private final Paint increasingPaint = new Paint();
    // 下跌蜡烛图画笔
    private final Paint decreasingPaint = new Paint();
    // 上涨路径
    private final Path increasingPath = new Path();
    // 下跌路径
    private final Path decreasingPath = new Path();
    // dea绘制路径
    private final Path deaPath = new Path();
    // diff绘制路径
    private final Path diffPath = new Path();
    // 折线路径位置信息
    private final float[] pathPts = new float[4];

    private final float[] gridBuffer = new float[2];

    private final float[] rectBuffer = new float[4];

    private IndexedPathGeometry query;
    private float borderOffset;//边框偏移量

    public MACDDrawing() {
        super(IndexType.MACD);
    }

    @Override
    public void onInit(CandleRender render, IndexModule<?> chartModule) {
        super.onInit(render, chartModule);
        attribute = render.getAttribute();

        centerLinePaint.setColor(attribute.centerLineColor);
        centerLinePaint.setStrokeWidth(attribute.lineWidth);
        centerLinePaint.setStyle(Paint.Style.FILL);

        diffPaint.setStyle(Paint.Style.STROKE);
        diffPaint.setStrokeWidth(attribute.lineWidth);

        deaPaint.setStyle(Paint.Style.STROKE);
        deaPaint.setStrokeWidth(attribute.lineWidth);

        increasingPaint.setStyle(attribute.increasingStyle);
        increasingPaint.setStrokeWidth(attribute.pointBorderWidth);
        increasingPaint.setColor(Utils.getColorWithAlpha(attribute.increasingColor
                , attribute.darkColorAlpha));

        decreasingPaint.setStyle(attribute.decreasingStyle);
        decreasingPaint.setStrokeWidth(attribute.pointBorderWidth);
        decreasingPaint.setColor(Utils.getColorWithAlpha(attribute.decreasingColor
                , attribute.darkColorAlpha));

        borderOffset = attribute.pointBorderWidth / 2;
    }

    @Override
    public void onInitConfig() {
        IndexConfigEntry indexTag = render.getAdapter().getBuildConfig().getIndexTags(indexType);
        if (null == indexTag || indexTag.getFlagEntries().length < 3) {
            return;
        }
        diffPaint.setColor(indexTag.getFlagEntries()[0].getColor());
        deaPaint.setColor(indexTag.getFlagEntries()[1].getColor());
    }

    @Override
    public void onComputation(int begin, int end, int current, float[] extremum) {
        ValueEntry[] values = render.getAdapter().getItem(current).getIndex(indexType);
        if (null == values || values.length < 3) {
            return;
        }
        boolean isComputationDiffPath = null != values[0];
        boolean isComputationDeaPath = null != values[1];
        pathPts[0] = pathPts[2] = current + 0.5f;
        if (isComputationDiffPath) {
            pathPts[3] = (float) values[0].value;
        }
        if (isComputationDeaPath) {
            pathPts[1] = (float) values[1].value;
        }
        render.mapPoints(chartModule.getMatrix(), pathPts);
        if (isComputationDiffPath) {
            appendPoint(diffPath, pathPts[2], pathPts[3]);
        }
        if (isComputationDeaPath) {
            appendPoint(deaPath, pathPts[0], pathPts[1]);
        }
        //计算MACD矩形路径
        ValueEntry macd = values[2];
        if (macd != null) appendBar(macd.value >= 0f ? increasingPath : decreasingPath, macd, current);
    }

    private static void appendPoint(Path path, float x, float y) {
        if (path.isEmpty()) path.moveTo(x, y);
        else path.lineTo(x, y);
    }

    private void appendBar(Path path, ValueEntry macd, int current) {
        boolean isStroke;
        if (macd.value >= 0f) {
            isStroke = attribute.increasingStyle == Paint.Style.STROKE;
            rectBuffer[1] = (float) macd.value;
            rectBuffer[3] = 0;
        } else {
            isStroke = attribute.decreasingStyle == Paint.Style.STROKE;
            rectBuffer[1] = 0;
            rectBuffer[3] = (float) macd.value;
        }
        rectBuffer[0] = current + render.pointsSpace;
        rectBuffer[2] = current + 1 - render.pointsSpace;
        render.mapPoints(chartModule.getMatrix(), rectBuffer);
        //边框偏移量修正
        if (isStroke) {
            rectBuffer[0] += borderOffset;
            rectBuffer[2] -= borderOffset;
            rectBuffer[1] += borderOffset;
            rectBuffer[3] -= borderOffset;
        }
        // 涨停、跌停、或不涨不跌的一字板
        if (rectBuffer[3] - rectBuffer[1] < attribute.pointBorderWidth) {
            if (macd.value >= 0f) {
                rectBuffer[1] = rectBuffer[3];
                rectBuffer[1] -= attribute.pointBorderWidth;
            } else {
                rectBuffer[3] = rectBuffer[1];
                rectBuffer[3] += attribute.pointBorderWidth;
            }
        }
        path.moveTo(rectBuffer[0], rectBuffer[1]);
        path.addRect(rectBuffer[0], rectBuffer[1], rectBuffer[2], rectBuffer[3], Path.Direction.CW);
    }

    @Override
    public void onDraw(Canvas canvas, int begin, int end, float[] extremum) {
        canvas.save();
        canvas.clipRect(viewRect);
        float y = centerY();
        canvas.drawLine(viewRect.left, y, viewRect.right, y, centerLinePaint);
        //绘制MACD矩形
        decreasingPath.close();
        increasingPath.close();
        canvas.drawPath(decreasingPath, decreasingPaint);
        canvas.drawPath(increasingPath, increasingPaint);
        decreasingPath.rewind();
        increasingPath.rewind();
        //绘制MACD指标线
        canvas.drawPath(deaPath, deaPaint);
        canvas.drawPath(diffPath, diffPaint);
        deaPath.rewind();
        diffPath.rewind();
        canvas.restore();
    }
    private float centerY() {
        gridBuffer[0] = gridBuffer[1] = 0;
        render.mapPoints(chartModule.getMatrix(), gridBuffer);
        return gridBuffer[1];
    }

    private ValueEntry getValue(int index, int series) {
        ValueEntry[] values = render.getAdapter().getItem(index).getIndex(indexType);
        return values != null && values.length >= 3 ? values[series] : null;
    }

    @Override
    public boolean visitGeometry(RectF area, Visitor visitor) {
        if (!hasGeometryInputs()) return true;
        int begin = render.getBegin(), end = render.getEnd();
        if (!visitGeometry(begin, end, area, visitor)) return false;
        float half = Math.max(1f, centerLinePaint.getStrokeWidth()) / 2f;
        float y = centerY();
        if (!DrawingOutlineProvider.visitClippedRect(area, visitor, viewRect, viewRect.left, y - half, viewRect.right, y + half)) return false;
        if (!query.prepare(render, chartModule, viewRect, area, begin, end, attribute.lineWidth)) return true;
        for (int series = 1; series >= 0; series--) {
            query.path.rewind();
            for (int i = query.begin - 1; i >= begin; i--) {
                if (appendSeries(i, series)) break;
            }
            for (int i = query.begin; i < end; i++) {
                if (appendSeries(i, series) && i >= query.end) break;
            }
            if (!query.visit(viewRect, area, series == 0 ? diffPaint : deaPaint, visitor)) return false;
        }
        return true;
    }

    private boolean appendSeries(int index, int series) {
        ValueEntry value = getValue(index, series);
        if (value == null) return false;
        gridBuffer[0] = index + 0.5f;
        gridBuffer[1] = (float) value.value;
        render.mapPoints(chartModule.getMatrix(), gridBuffer);
        appendPoint(query.path, gridBuffer[0], gridBuffer[1]);
        return true;
    }

    /** 索引查询访问独立的柱；连续的 DIF/DEA 线及中线通过区域查询访问。 */
    @Override
    public boolean visitGeometry(int begin, int end, RectF area, Visitor visitor) {
        if (!hasGeometryInputs()) return true;
        if (query == null) query = new IndexedPathGeometry();
        if (!query.prepare(render, chartModule, viewRect, area, begin, end, attribute.pointBorderWidth)) return true;
        for (int i = query.begin; i < query.end; i++) {
            ValueEntry bar = getValue(i, 2);
            if (bar == null) continue;
            query.path.rewind();
            appendBar(query.path, bar, i);
            query.path.close();
            if (!query.visit(viewRect, area, bar.value >= 0f ? increasingPaint : decreasingPaint, visitor)) return false;
        }
        return true;
    }
}
