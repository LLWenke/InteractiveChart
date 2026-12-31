
package com.wk.chart.drawing.candle;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import androidx.annotation.Nullable;

import com.wk.chart.adapter.CandleAdapter;
import com.wk.chart.compat.attribute.CandleAttribute;
import com.wk.chart.drawing.base.IndexDrawing;
import com.wk.chart.drawing.base.IndexedPathGeometry;
import com.wk.chart.enumeration.IndexType;
import com.wk.chart.interfaces.DrawingOutlineProvider;
import com.wk.chart.interfaces.IndexedOutlineProvider;
import com.wk.chart.module.MainModule;
import com.wk.chart.render.CandleRender;


/**
 * <p>蜡烛图组件</p>
 */
public class CandleDrawing extends IndexDrawing<CandleRender, MainModule> implements IndexedOutlineProvider {
    private IndexedPathGeometry geometryQuery;
    private static final String TAG = "CandleDrawing";
    private CandleAttribute attribute;//配置文件
    // 上涨画笔
    private final Paint increasingPaint = new Paint();
    // 下跌画笔
    private final Paint decreasingPaint = new Paint();
    // 上涨路径
    private final Path increasingPath = new Path();
    // 下跌路径
    private final Path decreasingPath = new Path();
    private final float[] rectBuffer = new float[8];
    private float[] bodyBatch;
    private boolean[] decreasingBatch;
    private float pointBorderOffset;//边框偏移量
    private Paint.Style increasingStyle, decreasingStyle;
    public CandleDrawing() {
        super(IndexType.CANDLE);
    }

    @Override
    public void onInit(CandleRender render, MainModule chartModule) {
        super.onInit(render, chartModule);
        attribute = render.getAttribute();

        increasingPaint.setStyle(attribute.increasingStyle);
        increasingPaint.setStrokeWidth(attribute.pointBorderWidth);
        increasingPaint.setColor(attribute.increasingColor);

        decreasingPaint.setStyle(attribute.decreasingStyle);
        decreasingPaint.setStrokeWidth(attribute.pointBorderWidth);
        decreasingPaint.setColor(attribute.decreasingColor);

        increasingStyle = increasingPaint.getStyle();
        decreasingStyle = decreasingPaint.getStyle();
        pointBorderOffset = attribute.pointBorderWidth / 2f;
    }

    @Override
    public void computeEntries(int begin, int end, float[] extremum) {
        int count = end - begin;
        if (count <= 0) return;
        if (decreasingBatch == null || decreasingBatch.length < count) {
            int capacity = Math.max(count, decreasingBatch == null ? 32 : decreasingBatch.length * 2);
            decreasingBatch = new boolean[capacity];
            bodyBatch = new float[capacity * 8];
        }
        CandleAdapter adapter = render.getAdapter();
        int validCount = 0;
        for (int index = begin; index < end; index++) {
            int direction = CandleGeometry.writeBody(render, adapter.getItem(index), index, bodyBatch, validCount * 8);
            if (direction != CandleGeometry.MISSING) decreasingBatch[validCount++] = direction == CandleGeometry.DECREASING;
        }
        if (validCount == 0) return;
        render.mapPointBatch(chartModule.getMatrix(), bodyBatch, 0, validCount * 4);
        for (int i = 0; i < validCount; i++) {
            System.arraycopy(bodyBatch, i * 8, rectBuffer, 0, 8);
            boolean decreasing = decreasingBatch[i];
            boolean stroke = candleStyle(decreasing) == Paint.Style.STROKE;
            correctBody(stroke);
            appendCandlePath(decreasing ? decreasingPath : increasingPath, stroke);
        }
    }

    private Paint.Style candleStyle(boolean decreasing) {
        return decreasing ? decreasingStyle : increasingStyle;
    }

    /** 批量绘制和查询共用实体修正。 */
    private void correctBody(boolean isStroke) {
        //边框偏移量修正
        if (isStroke) {
            rectBuffer[0] += pointBorderOffset;
            rectBuffer[2] -= pointBorderOffset;
            rectBuffer[5] += pointBorderOffset;
            rectBuffer[7] -= pointBorderOffset;
        }
        // 涨停、跌停、或不涨不跌的一字板
        if (rectBuffer[7] - rectBuffer[5] < attribute.pointBorderWidth) {
            rectBuffer[5] -= pointBorderOffset;
            rectBuffer[7] += pointBorderOffset;
        }
    }

    private float centerLine() {
        return rectBuffer[0] + (rectBuffer[2] - rectBuffer[0]) / 2f;
    }

    private void appendCandlePath(Path path, boolean isStroke) {
        float centerLine = centerLine();
        //添加影线路径
        if (isStroke) {
            //上影线路径
            path.moveTo(centerLine, rectBuffer[1]);
            path.lineTo(centerLine, rectBuffer[5]);
            //下影线路径
            path.moveTo(centerLine, rectBuffer[3]);
            path.lineTo(centerLine, rectBuffer[7]);
        } else {
            float lineLeft = centerLine - pointBorderOffset;
            float lineRight = centerLine + pointBorderOffset;
            //上影线路径
            path.addRect(lineLeft, rectBuffer[5], lineRight, rectBuffer[1], Path.Direction.CW);
            //下影线路径
            path.addRect(lineLeft, rectBuffer[3], lineRight, rectBuffer[7], Path.Direction.CW);
        }
        //添加矩形路径
        path.addRect(rectBuffer[0], rectBuffer[5], rectBuffer[2], rectBuffer[7], Path.Direction.CW);
    }

    @Override
    public boolean visitGeometry(int begin, int end, @Nullable RectF area, Visitor visitor) {
        if (!hasGeometryInputs()) return true;
        if (geometryQuery == null) geometryQuery = new IndexedPathGeometry();
        if (!geometryQuery.prepare(render, chartModule, viewRect, area, begin, end,
                2f * pointBorderOffset)) return true;
        CandleAdapter adapter = render.getAdapter();
        for (int index = geometryQuery.begin; index < geometryQuery.end; index++) {
            int direction = CandleGeometry.mapBody(render, chartModule, adapter.getItem(index), index, rectBuffer);
            if (direction == CandleGeometry.MISSING) continue;
            boolean decreasing = direction == CandleGeometry.DECREASING;
            Paint.Style style = candleStyle(decreasing);
            boolean stroke = style == Paint.Style.STROKE;
            correctBody(stroke);
            boolean keepVisiting = hasRectangularOutline(style, stroke)
                    ? visitCandleRects(area, visitor, stroke)
                    : visitCandlePath(area, visitor, decreasing, stroke);
            if (!keepVisiting) return false;
        }
        return true;
    }

    private boolean visitCandlePath(RectF area, Visitor visitor, boolean decreasing, boolean stroke) {
        geometryQuery.path.rewind();
        appendCandlePath(geometryQuery.path, stroke);
        return geometryQuery.visit(viewRect, area, decreasing ? decreasingPaint : increasingPaint, visitor);
    }

    /** 零宽描边、特殊样式和退化实体由实际 Path 提供轮廓。 */
    private boolean hasRectangularOutline(Paint.Style style, boolean stroke) {
        return pointBorderOffset > 0f
                && rectBuffer[0] < rectBuffer[2] && rectBuffer[5] < rectBuffer[7]
                && rectBuffer[1] <= rectBuffer[5] && rectBuffer[7] <= rectBuffer[3]
                && (stroke || style == Paint.Style.FILL);
    }

    private boolean visitCandleRects(RectF area, Visitor visitor, boolean stroke) {
        float left = rectBuffer[0], right = rectBuffer[2], top = rectBuffer[5], bottom = rectBuffer[7];
        float half = pointBorderOffset, center = centerLine();
        if (!visitRect(area, visitor, center - half, rectBuffer[1], center + half, top)
                || !visitRect(area, visitor, center - half, bottom, center + half, rectBuffer[3])) return false;
        if (!stroke) return visitRect(area, visitor, left, top, right, bottom);
        // 直角描边的四条边。边框盖住整个实体时，没有内部空隙。
        if (right - left <= 2 * half || bottom - top <= 2 * half) {
            return visitRect(area, visitor, left - half, top - half, right + half, bottom + half);
        }
        return visitRect(area, visitor, left - half, top - half, right + half, top + half)
                && visitRect(area, visitor, left - half, bottom - half, right + half, bottom + half)
                && visitRect(area, visitor, left - half, top + half, left + half, bottom - half)
                && visitRect(area, visitor, right - half, top + half, right + half, bottom - half);
    }

    private boolean visitRect(RectF area, Visitor visitor, float left, float top, float right, float bottom) {
        return DrawingOutlineProvider.visitClippedRect(area, visitor, viewRect, left, top, right, bottom);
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
