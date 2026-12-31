
package com.wk.chart.drawing;

import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.text.TextPaint;

import com.wk.chart.compat.FontStyle;
import com.wk.chart.compat.Utils;
import com.wk.chart.compat.attribute.CandleAttribute;
import com.wk.chart.drawing.base.TagDrawing;
import com.wk.chart.drawing.base.PathGeometry;
import com.wk.chart.interfaces.DrawingOutlineProvider;
import com.wk.chart.entry.CandleEntry;
import com.wk.chart.enumeration.TagType;
import com.wk.chart.interfaces.IDrawingClickListener;
import com.wk.chart.module.TagModule;
import com.wk.chart.render.CandleRender;


/**
 * <p>CursorDrawing</p>
 * 游标指示器组件
 */

public class CursorDrawing extends TagDrawing<CandleRender> implements IDrawingClickListener, DrawingOutlineProvider {
    private CandleAttribute attribute;//配置文件
    private final Paint foldedCursorLinePaint = new Paint();//（折叠时）游标线画笔
    private final TextPaint foldedCursorTextPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);//（折叠时）游标值画笔
    private final Paint spreadCursorLinePaint = new Paint();//（展开时）游标线画笔
    private final TextPaint spreadCursorTextPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);//展开时）游标值画笔
    private final Paint spreadCursorBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);//展开时）游标值容器边框画笔
    private final Paint cursorBackgroundPaint = new Paint();//游标值容器背景画笔
    private final Path cursorPath = new Path();//游标绘制路径
    private final RectF cursorRect = new RectF();//游标显示区域(不包含游标线)
    private final Path path = new Path();//游标线路径
    private final float[] cursorPoint = new float[2];//存放游标坐标
    private PathGeometry geometry; // 查询游标轮廓时复用的路径缓冲
    private boolean visiting; // 防止同一游标轮廓被重入查询
    private final RectF hitRect = new RectF(); // 上次完成绘制的展开游标热区
    private final Rect textBounds = new Rect(); // 查询时复用的文字边界
    private float foldedTextHeight;//（折叠时）游标单文字高度
    private float spreadTextHeight;//（展开时）游标单文字高度
    private float triangleHalfHeight = 0;//（展开时）三角半高

    /** 创建带点击 ID 的最新价标签。 */
    public CursorDrawing(int id) {
        super(id, TagType.LATEST_PRICE);
    }

    /** 初始化展开和折叠两种样式的画笔。 */
    @Override
    public void onInit(CandleRender render, TagModule chartModule) {
        super.onInit(render, chartModule);
        this.attribute = render.getAttribute();
        DashPathEffect dashPathEffect = new DashPathEffect(new float[]{10f, 5f}, 0);
        foldedCursorLinePaint.setStrokeWidth(attribute.lineWidth);
        foldedCursorLinePaint.setStyle(Paint.Style.STROKE);
        foldedCursorLinePaint.setColor(attribute.foldedCursorLineColor);
        foldedCursorLinePaint.setPathEffect(dashPathEffect);

        foldedCursorTextPaint.setStrokeWidth(attribute.lineWidth);
        foldedCursorTextPaint.setTextSize(attribute.labelSize);
        foldedCursorTextPaint.setColor(attribute.foldedCursorTextColor);
        foldedCursorTextPaint.setTypeface(FontStyle.typeFace);
        foldedCursorTextPaint.setTextAlign(Paint.Align.RIGHT);

        spreadCursorLinePaint.setStrokeWidth(attribute.lineWidth);
        spreadCursorLinePaint.setStyle(Paint.Style.STROKE);
        spreadCursorLinePaint.setColor(attribute.spreadCursorLineColor);
        spreadCursorLinePaint.setPathEffect(dashPathEffect);

        spreadCursorTextPaint.setStrokeWidth(attribute.lineWidth);
        spreadCursorTextPaint.setTextSize(attribute.labelSize);
        spreadCursorTextPaint.setColor(attribute.spreadCursorTextColor);
        spreadCursorTextPaint.setTypeface(FontStyle.typeFace);

        spreadCursorBorderPaint.setStrokeWidth(attribute.spreadCursorBorderWidth);
        spreadCursorBorderPaint.setStyle(Paint.Style.STROKE);
        spreadCursorBorderPaint.setColor(attribute.spreadCursorBorderColor);

        cursorBackgroundPaint.setStyle(Paint.Style.FILL);
        cursorBackgroundPaint.setColor(attribute.cursorBackgroundColor);

        triangleHalfHeight = attribute.spreadTriangleHeight / 2f;
        foldedTextHeight = Utils.measureTextArea(foldedCursorTextPaint, new Rect()).height();
        spreadTextHeight = Utils.measureTextArea(spreadCursorTextPaint, new Rect()).height();
    }

    /** 绘制最新价标签并记录当帧点击区域。 */
    @Override
    public void drawOver(Canvas canvas) {
        hitRect.setEmpty();
        drawCursor(canvas, null, null);
        markGeometryDrawn();
    }

    /** 查询当前最新价标签和游标线的轮廓。 */
    @Override
    public boolean visitGeometry(RectF area, Visitor visitor) {
        if (visiting || !hasGeometryInputs()) return true;
        if (geometry == null) geometry = new PathGeometry();
        visiting = true;
        try {
            return drawCursor(null, area, visitor);
        } finally {
            visiting = false;
        }
    }

    /** 使用同一套坐标绘制或查询当前展开或折叠的游标。 */
    private boolean drawCursor(Canvas canvas, RectF area, Visitor visitor) {
        path.rewind();
        CandleEntry last = render.getAdapter().getItem(render.getAdapter().getLastPosition());
        var close = last.findCloseValue();
        if (close == null) return true;
        cursorPoint[0] = render.getAdapter().getLastPosition() + 1;
        cursorPoint[1] = (float) close.value;
        render.mapPoints(chartModule.getMatrix(), cursorPoint);
        String value = close.valueFormat;
        //防止文字抖动现象
        float textWidth = foldedCursorTextPaint.measureText(value);
        float cursorRight = viewRect.right - attribute.axisLabelMarginHorizontal;
        float textLeft = cursorRight - textWidth;
        float textY;
        if (cursorPoint[0] < textLeft) {//折叠
            textY = cursorPoint[1] + foldedTextHeight / 2f;
            cursorRect.left = textLeft;
            cursorRect.top = textY - foldedTextHeight;
            cursorRect.right = cursorRight;
            cursorRect.bottom = textY;
            if (canvas != null) {
                canvas.drawRect(cursorRect, cursorBackgroundPaint);
                canvas.drawText(value, cursorRect.right, textY, foldedCursorTextPaint);
            } else if (!DrawingOutlineProvider.visitClippedRect(area, visitor, viewRect, cursorRect.left, cursorRect.top,
                    cursorRect.right, cursorRect.bottom)
                    || !DrawingOutlineProvider.visitText(area, visitor, viewRect, foldedCursorTextPaint,
                    value, cursorRect.right, textY, textBounds)) return false;
            //绘制游标线
            path.moveTo(cursorPoint[0], cursorPoint[1]);
            path.lineTo(textLeft, cursorPoint[1]);
            if (canvas != null) canvas.drawPath(path, foldedCursorLinePaint);
            else return geometry.visit(path, foldedCursorLinePaint, viewRect, area, visitor);
        } else {//展开
            //防止文字抖动现象
            textWidth = spreadCursorTextPaint.measureText(value);
            float spreadTextHalfHeight = spreadTextHeight / 2f;
            float spreadCursorHalfHeight = spreadTextHalfHeight + attribute.spreadCursorPaddingVertical + attribute.spreadCursorBorderWidth;
            float topLimit = viewRect.top + spreadCursorHalfHeight;
            float bottomLimit = viewRect.bottom - spreadCursorHalfHeight;
            if (cursorPoint[1] < topLimit) {
                cursorPoint[1] = topLimit;
            } else if (cursorPoint[1] > bottomLimit) {
                cursorPoint[1] = bottomLimit;
            }
            textY = cursorPoint[1] + spreadTextHalfHeight;
            cursorRight -= attribute.rightScrollOffset;
            textLeft = cursorRight - textWidth - attribute.spreadCursorBorderWidth - attribute.spreadCursorPaddingHorizontal - attribute.spreadTriangleWidth;
            cursorRect.left = textLeft - attribute.spreadCursorBorderWidth - attribute.spreadCursorPaddingHorizontal;
            cursorRect.top = cursorPoint[1] - spreadCursorHalfHeight;
            cursorRect.right = cursorRight - attribute.spreadTriangleWidth;
            cursorRect.bottom = cursorPoint[1] + spreadCursorHalfHeight;
            //绘制游标值区域背景
            cursorPath.rewind();
            cursorPath.moveTo(cursorRect.left + attribute.spreadCursorRadius, cursorRect.top);
            cursorPath.lineTo(cursorRect.right - attribute.spreadCursorRadius, cursorRect.top);
            cursorPath.quadTo(cursorRect.right, cursorRect.top, cursorRect.right, cursorRect.top + attribute.spreadCursorRadius);
            cursorPath.lineTo(cursorRect.right, cursorRect.top + spreadCursorHalfHeight - triangleHalfHeight);
            cursorPath.lineTo(cursorRect.right + attribute.spreadTriangleWidth, cursorRect.top + spreadCursorHalfHeight);
            cursorPath.lineTo(cursorRect.right, cursorRect.top + spreadCursorHalfHeight + triangleHalfHeight);
            cursorPath.lineTo(cursorRect.right, cursorRect.bottom - attribute.spreadCursorRadius);
            cursorPath.quadTo(cursorRect.right, cursorRect.bottom, cursorRect.right - attribute.spreadCursorRadius, cursorRect.bottom);
            cursorPath.lineTo(cursorRect.left + attribute.spreadCursorRadius, cursorRect.bottom);
            cursorPath.quadTo(cursorRect.left, cursorRect.bottom, cursorRect.left, cursorRect.bottom - attribute.spreadCursorRadius);
            cursorPath.lineTo(cursorRect.left, cursorRect.top + attribute.spreadCursorRadius);
            cursorPath.quadTo(cursorRect.left, cursorRect.top, cursorRect.left + attribute.spreadCursorRadius, cursorRect.top);
            if (canvas != null) {
                hitRect.set(cursorRect);
                canvas.drawPath(cursorPath, cursorBackgroundPaint);
                canvas.drawPath(cursorPath, spreadCursorBorderPaint);
                canvas.drawText(value, textLeft, textY, spreadCursorTextPaint);
            } else if (!geometry.visit(cursorPath, spreadCursorBorderPaint, viewRect, area, visitor)
                    || !geometry.visit(cursorPath, null, viewRect, area, visitor)
                    || !DrawingOutlineProvider.visitText(area, visitor, viewRect, spreadCursorTextPaint,
                    value, textLeft, textY, textBounds)) return false;
            //绘制游标线
            path.moveTo(viewRect.left, cursorPoint[1]);
            path.lineTo(cursorRect.left, cursorPoint[1]);
            path.moveTo(cursorRight, cursorPoint[1]);
            path.lineTo(viewRect.right, cursorPoint[1]);
            if (canvas != null) canvas.drawPath(path, spreadCursorLinePaint);
            else return geometry.visit(path, spreadCursorLinePaint, viewRect, area, visitor);
        }
        return true;
    }

    /** 只响应当前已绘制且展开的最新价标签。 */
    @Override
    public boolean onDrawingClick(float x, float y) {
        return isDrawnHitReady() && hitRect.contains(x, y);
    }
}
