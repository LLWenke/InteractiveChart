
package com.wk.chart.drawing;


import android.annotation.SuppressLint;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import com.wk.chart.compat.attribute.CandleAttribute;
import com.wk.chart.drawing.base.IndexDrawing;
import com.wk.chart.drawing.base.IndexedPathGeometry;
import com.wk.chart.interfaces.DrawingOutlineProvider;
import com.wk.chart.entry.IndexConfigEntry;
import com.wk.chart.entry.ValueEntry;
import com.wk.chart.enumeration.IndexType;
import com.wk.chart.module.IndexModule;
import com.wk.chart.render.CandleRender;

/**
 * <p>指标线组件</p>
 */

public class IndexLineDrawing extends IndexDrawing<CandleRender, IndexModule<?>> implements DrawingOutlineProvider {
    private CandleAttribute attribute;//配置文件
    private final Paint centerLinePaint = new Paint(); //中心线画笔
    private final float[] pathPts = new float[2]; // 折线路径位置信息
    private final float[] gridBuffer = new float[2]; //grid轴坐标
    private IndexedPathGeometry query;
    private Paint[] paints;//画笔数组
    private Path[] paths;//绘制路径数组

    public IndexLineDrawing(int indexType) {
        super(indexType);
    }

    @Override
    public void onInit(CandleRender render, IndexModule<?> chartModule) {
        super.onInit(render, chartModule);
        attribute = render.getAttribute();

        centerLinePaint.setColor(attribute.centerLineColor);
        centerLinePaint.setStrokeWidth(attribute.lineWidth);
        centerLinePaint.setStyle(Paint.Style.FILL);
    }

    @Override
    public void onInitConfig() {
        IndexConfigEntry indexTag = render.getAdapter().getBuildConfig().getIndexTags(indexType);
        if (null == indexTag) {
            return;
        }
        //重置指标线画笔/路径等资源
        if (null == paints || paints.length != indexTag.getFlagEntries().length) {
            paints = new Paint[indexTag.getFlagEntries().length];
            paths = new Path[indexTag.getFlagEntries().length];
            for (int i = 0; i < indexTag.getFlagEntries().length; i++) {
                Paint linePaint = new Paint();
                linePaint.setStyle(Paint.Style.STROKE);
                linePaint.setStrokeWidth(attribute.lineWidth);
                linePaint.setColor(indexTag.getFlagEntries()[i].getColor());
                paints[i] = linePaint;
                paths[i] = new Path();
            }
        }
    }

    @Override
    public void onComputation(int begin, int end, int current, float[] extremum) {
        ValueEntry[] values = render.getAdapter().getItem(current).getIndex(indexType);
        if (null == values || null == paths) {
            return;
        }
        //取最小单位绘制指标线路径
        int count = Math.min(values.length, paths.length);
        for (int i = 0; i < count; i++) {
            ValueEntry entry = values[i];
            if (null == entry) {
                continue;
            }
            append(paths[i], entry, current);
        }
    }

    private void append(Path path, ValueEntry entry, int index) {
        pathPts[0] = index + 0.5f;
        pathPts[1] = (float) entry.value;
        render.mapPoints(chartModule.getMatrix(), pathPts);
        if (path.isEmpty()) path.moveTo(pathPts[0], pathPts[1]);
        else path.lineTo(pathPts[0], pathPts[1]);
    }

    private ValueEntry getValue(int index, int series) {
        ValueEntry[] values = render.getAdapter().getItem(index).getIndex(indexType);
        return values != null && series < values.length ? values[series] : null;
    }

    private boolean hasCenterLine() {
        return indexType == IndexType.WR || indexType == IndexType.RSI || indexType == IndexType.KDJ;
    }

    private float mapCenterY(float min, float max) {
        gridBuffer[0] = 0;
        gridBuffer[1] = (min + max) / 2f;
        render.mapPoints(chartModule.getMatrix(), gridBuffer);
        return gridBuffer[1];
    }

    @Override
    public boolean visitGeometry(RectF area, Visitor visitor) {
        if (!hasGeometryInputs() || paints == null) return true;
        if (query == null) query = new IndexedPathGeometry();
        int begin = render.getBegin(), end = render.getEnd();
        if (!query.prepare(render, chartModule, viewRect, area, begin, end, attribute.lineWidth)) return true;
        if (hasCenterLine()) {
            float[] extremum = chartModule.getViewport().getExtremum();
            float y = mapCenterY(extremum[1], extremum[3]);
            float half = Math.max(centerLinePaint.getStrokeWidth(), 1f) / 2f;
            if (!DrawingOutlineProvider.visitRect(area, visitor, viewRect.left, Math.max(viewRect.top, y - half),
                    viewRect.right, Math.min(viewRect.bottom, y + half))) return false;
        }
        for (int series = 0; series < paints.length; series++) {
            query.path.rewind();
            // 跨缺值的线段也可能横穿查询区，取两端最近的有效点。
            for (int i = query.begin - 1; i >= begin; i--) {
                ValueEntry value = getValue(i, series);
                if (value == null) continue;
                append(query.path, value, i);
                break;
            }
            for (int i = query.begin; i < end; i++) {
                ValueEntry value = getValue(i, series);
                if (value == null) continue;
                append(query.path, value, i);
                if (i >= query.end) break;
            }
            if (!query.visit(viewRect, area, paints[series], visitor)) return false;
        }
        return true;
    }

    @SuppressLint("SwitchIntDef")
    @Override
    public void onDraw(Canvas canvas, int begin, int end, float[] extremum) {
        if (null == paints) {
            return;
        }
        canvas.save();
        canvas.clipRect(viewRect);
        //为指定的指标绘制中心线
        if (hasCenterLine()) {
            float y = mapCenterY(extremum[1], extremum[3]);
            canvas.drawLine(viewRect.left, y, viewRect.right, y, centerLinePaint);
        }
        //绘制指标线
        for (int i = 0; i < paints.length; i++) {
            canvas.drawPath(paths[i], paints[i]);
            paths[i].rewind();
        }
        canvas.restore();
    }
}