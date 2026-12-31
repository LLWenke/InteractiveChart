
package com.wk.chart.drawing;


import android.annotation.SuppressLint;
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
import com.wk.chart.entry.ValueEntry;
import com.wk.chart.enumeration.IndexType;
import com.wk.chart.module.MainModule;
import com.wk.chart.render.CandleRender;

/**
 * <p>SAR指标组件</p>
 */

public class SARDrawing extends IndexDrawing<CandleRender, MainModule> implements IndexedOutlineProvider {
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
    //数据点大小偏移量
    private float pointSizeOffset;

    public SARDrawing() {
        super(IndexType.SAR);
    }

    @Override
    public void onInit(CandleRender render, MainModule chartModule) {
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
        pointSizeOffset = attribute.pointSize / 2f;
    }

    @Override
    public void onComputation(int begin, int end, int current, float[] extremum) {
        CandleEntry entry = render.getAdapter().getItem(current);
        ValueEntry[] values = entry.getIndex(indexType);
        if (values == null || values.length == 0 || values[0] == null) return;
        boolean decreasing = entry.getCloseValue().value < values[0].value;
        append(decreasing ? decreasingPath : increasingPath, values[0], current, decreasing);
    }

    private void append(Path path, ValueEntry value, int current, boolean decreasing) {
        boolean isStroke = (decreasing ? decreasingPaint : increasingPaint).getStyle() == Paint.Style.STROKE;
        //计算SAR指标点的矩形坐标
        rectBuffer[0] = current + 0.5f;
        rectBuffer[1] = (float) value.value;
        rectBuffer[2] = current + 0.5f;
        rectBuffer[3] = rectBuffer[1];
        render.mapPoints(chartModule.getMatrix(), rectBuffer);
        rectBuffer[0] -= pointSizeOffset;
        rectBuffer[1] -= pointSizeOffset;
        rectBuffer[2] += pointSizeOffset;
        rectBuffer[3] += pointSizeOffset;
        //边框偏移量修正
        if (isStroke) {
            rectBuffer[0] += pointBorderOffset;
            rectBuffer[2] -= pointBorderOffset;
            rectBuffer[1] += pointBorderOffset;
            rectBuffer[3] -= pointBorderOffset;
        }
        path.addRect(rectBuffer[0], rectBuffer[1], rectBuffer[2], rectBuffer[3], Path.Direction.CW);
    }

    @Override
    public boolean visitGeometry(int begin, int end, RectF area, Visitor visitor) {
        if (!hasGeometryInputs()) return true;
        if (geometryQuery == null) geometryQuery = new IndexedPathGeometry();
        if (!geometryQuery.prepare(render, chartModule, viewRect, area, begin, end, attribute.pointBorderWidth + pointSizeOffset)) return true;
        for (int i = geometryQuery.begin; i < geometryQuery.end; i++) {
            CandleEntry entry = render.getAdapter().getItem(i);
            ValueEntry[] values = entry.getIndex(indexType);
            if (values == null || values.length == 0 || values[0] == null) continue;
            boolean decreasing = entry.getCloseValue().value < values[0].value;
            geometryQuery.path.rewind();
            append(geometryQuery.path, values[0], i, decreasing);
            if (!geometryQuery.visit(viewRect, area, decreasing ? decreasingPaint : increasingPaint, visitor)) return false;
        }
        return true;
    }

    @SuppressLint("SwitchIntDef")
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