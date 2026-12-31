
package com.wk.chart.drawing.tag;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.text.TextPaint;

import com.wk.chart.compat.FontStyle;
import com.wk.chart.compat.Utils;
import com.wk.chart.compat.attribute.CandleAttribute;
import com.wk.chart.drawing.base.TagDrawing;
import com.wk.chart.entry.ValueEntry;
import com.wk.chart.enumeration.IndexType;
import com.wk.chart.enumeration.TagType;
import com.wk.chart.interfaces.IDrawingClickListener;
import com.wk.chart.interfaces.DrawingOutlineProvider;
import com.wk.chart.module.TagModule;
import com.wk.chart.render.CandleRender;

/**
 * <p>极值标签组件</p>
 */
public class ExtremumTagDrawing extends TagDrawing<CandleRender> implements
        IDrawingClickListener, DrawingOutlineProvider {
    // CandleAdapter.buildCandleData() 预先格式化的高、低价位置。
    private static final int HIGH = 1;
    private static final int LOW = 2;
    // 本帧最高、最低价对应的数据下标。
    private int visibleHighIndex, visibleLowIndex;
    // 本帧用于绘制和轮廓查询的最高、最低价。
    private ValueEntry visibleHigh, visibleLow;
    // 最近一次扫描极值的帧号。
    private long extremaFrame = -1;
    // 防止轮廓查询重入。
    private boolean visiting;
    private CandleAttribute attribute;//配置文件
    // 当前可见区域内的极值画笔
    private final TextPaint extremumPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint drawablePaint = new Paint(Paint.ANTI_ALIAS_FLAG);//极值标签drawable画笔
    private final Rect extremumRect = new Rect(); // 用于计算极值文字位置
    private final Rect maxDrawableRect = new Rect(); // MAX标签drawable位置区域
    private final Rect minDrawableRect = new Rect(); // MIN标签drawable位置区域
    private final float[] extremumBuffer = new float[4]; // 用于计算极值坐标
    private float drawableWidth, drawableHeight, expandWidth;//drawable的宽高,扩展宽度
    private Bitmap bitmap;//极值标签drawable转换成的Bitmap

    /** 创建带点击 ID 的极值标签。 */
    public ExtremumTagDrawing(int id) {
        super(id, TagType.EXTREMUM);
    }

    /** 初始化极值标签的画笔和图标。 */
    @Override
    public void onInit(CandleRender render, TagModule chartModule) {
        super.onInit(render, chartModule);
        attribute = render.getAttribute();
        extremaFrame = -1;

        extremumPaint.setStyle(Paint.Style.FILL);
        extremumPaint.setTypeface(FontStyle.typeFace);
        extremumPaint.setTextSize(attribute.extremumTagTextSize);
        extremumPaint.setColor(attribute.extremumTagTextColor);

        bitmap = Utils.drawableToBitmap(attribute.extremumTagDrawable);
    }

    /** 分时模式不显示 K 线高低价标签。 */
    private boolean showsExtrema() {
        int type = chartModule.getPrimaryIndexType();
        return type != IndexType.TIME_LINE && Utils.isPriceIndex(type);
    }

    /** 清除上一帧的图标点击位置。 */
    @Override
    public void readyComputation(Canvas canvas, int begin, int end, float[] extremum) {
        maxDrawableRect.setEmpty();
        minDrawableRect.setEmpty();
    }

    /** 每帧最多扫描一次可见 K 线。 */
    @Override
    public void computeEntries(int begin, int end, float[] extremum) {
        if (extremaFrame == render.getFrameId()) return;
        visibleHigh = visibleLow = null;
        if (showsExtrema()) super.computeEntries(begin, end, extremum);
        extremaFrame = render.getFrameId();
    }

    /** 比较当前 K 线的高低价，相同价格保留先出现的下标。 */
    @Override
    public void onComputation(int begin, int end, int current, float[] extremum) {
        ValueEntry[] prices = render.getAdapter().getItem(current).getIndex(IndexType.CANDLE);
        if (prices == null || prices.length <= LOW) {
            return;
        }
        ValueEntry high = prices[HIGH];
        ValueEntry low = prices[LOW];
        if (high != null && (visibleHigh == null || high.value > visibleHigh.value)) {
            visibleHigh = high;
            visibleHighIndex = current;
        }
        if (low != null && (visibleLow == null || low.value < visibleLow.value)) {
            visibleLow = low;
            visibleLowIndex = current;
        }
    }

    /** 绘制本帧的最高、最低价标签。 */
    @Override
    public void onDraw(Canvas canvas, int begin, int end, float[] extremum) {
        if (visibleHigh == null || visibleLow == null) return;
        drawLabels(canvas, null, null);
        markGeometryDrawn();
    }

    /** 在查询范围内访问当前可见标签的轮廓。 */
    @Override
    public boolean visitGeometry(RectF area, Visitor visitor) {
        if (visiting || !hasGeometryInputs() || !showsExtrema()
                || (area != null && (area.isEmpty() || !RectF.intersects(viewRect, area)))) return true;
        computeEntries(render.getBegin(), render.getEnd(), null);
        if (visibleHigh == null || visibleLow == null) return true;
        visiting = true;
        try {
            return drawLabels(null, area, visitor);
        } finally {
            visiting = false;
        }
    }

    /** 映射两处锚点并逐个绘制或查询标签。 */
    private boolean drawLabels(Canvas canvas, RectF area, Visitor visitor) {
        extremumBuffer[0] = visibleHighIndex + 0.5f;
        extremumBuffer[2] = visibleLowIndex + 0.5f;
        extremumBuffer[1] = (float) visibleHigh.value;
        extremumBuffer[3] = (float) visibleLow.value;
        render.mapPoints(chartModule.getMatrix(), extremumBuffer);
        return drawLabel(canvas, area, visitor, visibleHigh.valueFormat, extremumBuffer[0], extremumBuffer[1],
                CandleAttribute.EXTREMUM_MAX_VISIBLE, maxDrawableRect)
                && drawLabel(canvas, area, visitor, visibleLow.valueFormat, extremumBuffer[2], extremumBuffer[3],
                CandleAttribute.EXTREMUM_MIN_VISIBLE, minDrawableRect);
    }

    /** 计算文字和图标的位置，必要时将标签翻到锚点左侧。 */
    private boolean drawLabel(Canvas canvas, RectF area, Visitor visitor, String value, float x, float y,
                              int visibility, Rect hit) {
        String text = "← ".concat(value);
        Utils.measureTextArea(extremumPaint, extremumRect, text);
        float baseline = y + extremumRect.height() / 2f;
        float iconLeft = x + extremumRect.width() + attribute.extremumTagDrawableMarginHorizontal;
        float expand = (attribute.extremumTagDrawableVisible & visibility) == 0 ? 0 : expandWidth;
        if (x + extremumRect.width() + expand > viewRect.right) {
            text = value.concat(" →");
            x -= extremumRect.width();
            iconLeft = x - drawableWidth - attribute.extremumTagDrawableMarginHorizontal;
        }
        float iconTop = baseline - drawableHeight + (drawableHeight - extremumRect.height()) / 2f;
        if (canvas != null) canvas.drawText(text, x, baseline, extremumPaint);
        else if (!DrawingOutlineProvider.visitText(area, visitor, viewRect, extremumPaint, text, x, baseline, extremumRect)) {
            return false;
        }
        if (bitmap == null || expand <= 0) return true;
        int left = (int) iconLeft, top = (int) iconTop;
        int right = (int) (iconLeft + drawableWidth), bottom = (int) (iconTop + drawableHeight);
        if (canvas == null) return DrawingOutlineProvider.visitClippedRect(area, visitor, viewRect, left, top, right, bottom);
        hit.set(left, top, right, bottom);
        canvas.drawBitmap(bitmap, null, hit, drawablePaint);
        float size = attribute.extremumTagTextSize;
        hit.set((int) (left - size), (int) (top - size), (int) (right + size), (int) (bottom + size));
        return true;
    }

    /** 更新图标尺寸和文字翻边所需的宽度。 */
    @Override
    public void onLayoutComplete() {
        super.onLayoutComplete();
        if (null == bitmap) return;
        drawableWidth =
                attribute.extremumTagDrawableWidth == 0 ? bitmap.getWidth() : attribute.extremumTagDrawableWidth;
        drawableHeight =
                attribute.extremumTagDrawableHeight == 0 ? bitmap.getHeight() : attribute.extremumTagDrawableHeight;
        expandWidth = drawableWidth + attribute.extremumTagDrawableMarginHorizontal * 2f;
    }

    /** 只命中当前已绘制的图标区域及其扩大热区。 */
    @Override
    public boolean onDrawingClick(float x, float y) {
        return isDrawnHitReady() && showsExtrema() && (maxDrawableRect.contains((int) x, (int) y) || minDrawableRect.contains(
                (int) x,
                (int) y
        ));
    }
}
