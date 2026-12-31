

package com.wk.chart.render;

import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.RectF;

import androidx.annotation.NonNull;

import com.wk.chart.adapter.AbsAdapter;
import com.wk.chart.compat.MeasureUtils;
import com.wk.chart.compat.attribute.BaseAttribute;
import com.wk.chart.compat.config.AbsBuildConfig;
import com.wk.chart.drawing.base.AbsDrawing;
import com.wk.chart.drawing.base.IndexDrawing;
import com.wk.chart.drawing.base.TagDrawing;
import com.wk.chart.entry.AbsEntry;
import com.wk.chart.enumeration.ClickDrawingID;
import com.wk.chart.enumeration.ModuleGroup;
import com.wk.chart.module.AbsModule;
import com.wk.chart.module.IndexModule;
import com.wk.chart.module.TagModule;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * <p>AbsRender</p>
 */

public abstract class AbsRender<T extends AbsAdapter<? extends AbsEntry, ? extends AbsBuildConfig>, A extends BaseAttribute> {
    private final MeasureUtils measureUtils;//计算工具类
    private final LinkedHashMap<Integer, List<AbsModule<AbsEntry>>> chartModules; //图表指标列表
    protected final Matrix matrixTouch = new Matrix(); // 缩放和平移矩阵
    protected final Matrix matrixOffset = new Matrix(); // 偏移矩阵
    protected final Matrix matrixInvert = new Matrix(); // 用于缓存反转矩阵
    private final float[] points = new float[2];//储存某个点的坐标系信息
    private final float[] touchPts = new float[2];//存储交互位置
    private final float[] touchValues = new float[9]; // 存储缩放和平移信息
    private final float[] highlightPoint = new float[2];//长按位置
    protected final RectF viewRect; // 整个的视图区域
    protected final A attribute; // 配置信息
    protected T adapter; // 数据适配器
    protected AbsModule<AbsEntry> mainModule;//主图模块
    protected AbsModule<AbsEntry> focusModule;//焦点图表模型
    private boolean highlight = false;//是否正在请求高亮
    private float highlightTouchX, highlightTouchY;//原始触点，独立于吸附后的坐标
    private int highlightIndex = -1;
    private boolean firstLoad = true;//首次加载
    private boolean isProrate = true;//是否按比例计算module大小
    private float minScrollOffset = 0; // 最小滚动量
    private float maxScrollOffset = 0; // 最大滚动量
    private float cacheMaxScrollOffset = 0; // 缓存最大滚动量
    private float cacheCurrentTransX = 0; // 缓存最大滚动量
    private float overScrollOffset = 0; // 超出边界的滚动量
    public float pointsMinWidth;//数据点最小宽度（包含两边的间隔）
    public float pointsWidth;//数据点默认宽度
    public float pointsSpace;//数据点间隔
    protected int begin;//开始位置索引
    protected int end;//结束位置索引

    /** 图表实例标识，分区校验时复用。 */
    private final Object renderKey = new Object();
    /** 当前渲染帧序号。 */
    private long frameId;
    private boolean frameDrawn;
    private boolean hitFrameDrawn;
    private long hitRevision;
    private AbsDrawing<?, ?>[] placementOrder;
    /** 布局分区的矩阵已就绪，允许绘制前查询轮廓。 */
    private boolean matricesReady;

    protected AbsRender(A attribute, RectF viewRect) {
        this.attribute = attribute;
        this.viewRect = viewRect;
        this.measureUtils = new MeasureUtils();
        this.chartModules = new LinkedHashMap<>();
        resetChartModules();
    }

    /**
     * 缩放
     *
     * @param x 在点(x, y)上缩放
     * @param y 在点(x, y)上缩放
     */
    public abstract void onZoom(float x, float y);

    /**
     * 获取数据适配器
     */
    public T getAdapter() {
        return adapter;
    }

    /**
     * 设置数据适配器
     */
    public void setAdapter(@NonNull T adapter) {
        if (this.adapter != adapter) {
            invalidateFrameGeometry();
            clearHighlight();
        }
        this.adapter = adapter;
    }

    /**
     * 获取配置信息
     */
    public A getAttribute() {
        return attribute;
    }

    /**
     * 根据位置获取长按区域内的信息
     */
    public void onHighlight(float x, float y) {
        if (!isReady()) {
            return;
        }
        invalidateFrameGeometry();
        highlightTouchX = x;
        highlightTouchY = y;
        highlightIndex = -1;
        highlight = true;
    }

    /**
     * 长按事件取消
     */
    public void onCancelHighlight() {
        if (highlight) invalidateFrameGeometry();
        clearHighlight();
    }

    private void clearHighlight() {
        highlight = false;
        highlightIndex = -1;
        highlightPoint[0] = -1;
        highlightPoint[1] = -1;
    }

    /**
     * 是否是长按状态
     */
    public boolean isHighlight() {
        return highlight;
    }

    public final int getHighlightIndex() {
        return highlightIndex;
    }

    public final boolean hasHighlightEntry() {
        return highlightIndex >= 0;
    }

    protected final void setResolvedHighlight(int index, float x, float y) {
        highlightIndex = index;
        highlightPoint[0] = x;
        highlightPoint[1] = y;
    }

    /**
     * 获取长按的位置
     */
    public float[] getHighlightPoint() {
        return highlightPoint;
    }

    /**
     * 获取焦点模型
     *
     * @return 焦点模型
     */
    public AbsModule<AbsEntry> getFocusModule() {
        return focusModule;
    }

    /**
     * 是否按比例计算module大小
     */
    public void setProrate(boolean prorate) {
        this.isProrate = prorate;
    }

    /**
     * 设置缓存最大滚动量
     *
     * @param cacheMaxScrollOffset 缓存最大滚动量
     */
    public void setCacheMaxScrollOffset(float cacheMaxScrollOffset) {
        this.cacheMaxScrollOffset = cacheMaxScrollOffset;
    }

    public void setCacheCurrentTransX(float cacheCurrentTransX) {
        this.cacheCurrentTransX = cacheCurrentTransX;
    }

    /**
     * 是否可以滚动
     */
    public boolean canScroll() {
        matrixTouch.getValues(touchValues);
        return touchValues[Matrix.MTRANS_X] > -maxScrollOffset && touchValues[Matrix.MTRANS_X] < minScrollOffset;
    }

    /**
     * 是否可以拖动
     */
    public boolean canDragging(float dx) {
        return 0 != dx;
    }

    /**
     * 获取超出边界滚动的距离
     */
    public float getOverScrollOffset() {
        return overScrollOffset;
    }

    /**
     * 设置超出边界滚动的距离
     */
    public void setOverScrollOffset(float overScrollOffset) {
        this.overScrollOffset = overScrollOffset;
    }

    /**
     * 更新超出边界滚动的距离
     *
     * @param dx 变化量
     */
    public void updateOverScrollOffset(float dx) {
        overScrollOffset -= dx;
    }

    /**
     * 获取最大滚动量
     */
    public float getMaxScrollOffset() {
        return maxScrollOffset;
    }

    /**
     * 初始化模块
     * tips:当View高度模式为WRAP_CONTENT时，可能会出现view的高度与模块实际所需的高度不相符，
     * 这时就需要返回false，通知view调用requestLayout()重新计算view的高度
     *
     * @return true:高度相符 false：高度不符
     */
    public boolean onModuleInit() {
        invalidateFrameGeometry();
        if (null == adapter) return true;
        float viewWidth = viewRect.width();
        float viewHeight = viewRect.height();
        initModuleDrawing(viewWidth, viewHeight);
        measureModuleSize();
        if (isProrate) return true;
        int measureHeight = measureViewHeight();
        return (int) viewHeight == measureHeight;
    }

    /**
     * 当ViewRect发生改变时，修改viewRectChange状态，用于重新定位和更新所需参数
     */
    public void onViewInit() {
        invalidateFrameGeometry();
        highlightIndex = -1;
        initBasicsAttr();
        layoutModule();
        if (isReady()) {
            resetPointsWidth();
            resetMatrix();
            layoutComplete();
        }
    }

    /**
     * 初始化模块中的绘图组件
     */
    public void initModuleDrawing(float viewWidth, float viewHeight) {
        for (Map.Entry<Integer, List<AbsModule<AbsEntry>>> item : chartModules.entrySet()) {
            for (AbsModule<AbsEntry> module : item.getValue()) {
                if (!module.isEnable()) {
                    continue;
                }
                module.initDrawing(this);
                module.initDrawingMargin(viewWidth, viewHeight);
            }
        }
    }

    /**
     * 初始化基础属性
     */
    private void initBasicsAttr() {
        this.pointsSpace = (attribute.pointSpace / attribute.pointWidth) / 2f;
        this.pointsMinWidth = attribute.pointBorderWidth + attribute.pointBorderWidth * (attribute.pointSpace / attribute.pointWidth * 2f);
    }

    /**
     * 布局组件
     */
    protected void layoutModule() {
        mainModule = null;
        focusModule = null;
        float left = viewRect.left, top = viewRect.top, maxMarginLeft = 0f;
        //浮动模块布局
        List<AbsModule<AbsEntry>> viewModules = chartModules.get(ModuleGroup.FLOAT);
        if (null != viewModules) {
            float[] maxMargin = measureUtils.getModuleMaxMargin(viewModules);
            left += maxMargin[0];
            top += maxMargin[1];
            for (AbsModule<AbsEntry> module : viewModules) {
                if (!module.isEnable()) continue;
                module.setRect(left, top, left + module.getWidth(), top + module.getHeight());
            }
        }
        //指标模块Left位置计算
        for (Map.Entry<Integer, List<AbsModule<AbsEntry>>> item : chartModules.entrySet()) {
            if (item.getKey() == ModuleGroup.FLOAT || item.getKey() == ModuleGroup.TAG) continue;
            for (AbsModule<AbsEntry> module : item.getValue()) {
                if (!module.isEnable()) continue;
                float[] margin = module.getDrawingMargin();
                maxMarginLeft = Math.max(maxMarginLeft, margin[0]);
            }
        }
        left += maxMarginLeft;
        //指标模块布局
        for (Map.Entry<Integer, List<AbsModule<AbsEntry>>> item : chartModules.entrySet()) {
            if (item.getKey() == ModuleGroup.FLOAT || item.getKey() == ModuleGroup.TAG) continue;
            for (AbsModule<AbsEntry> module : item.getValue()) {
                if (!module.isEnable()) continue;
                //更新主图模块
                if (module.getModuleGroup() == ModuleGroup.MAIN) {
                    this.mainModule = module;
                }
                //分配图表大小和位置
                float[] margin = module.getDrawingMargin();
                top += margin[1];
                module.setRect(left, top, left + module.getWidth(), top + module.getHeight());
                top = module.getRect().bottom + margin[3] + attribute.viewInterval;
            }
        }
    }

    /**
     * 初始化图表
     */
    public void resetChart() {
        invalidateFrameGeometry();
        firstLoad = true;
        cacheCurrentTransX = 0;
        cacheMaxScrollOffset = 0;
        setOverScrollOffset(0);
    }

    /**
     * 刷新缩放后的数据点宽度和显示数量
     */
    protected void resetPointsWidth() {
        if (attribute.canScroll) {
            pointsWidth = attribute.pointWidth * attribute.currentScale;
            if (pointsWidth < pointsMinWidth) {
                pointsWidth = pointsMinWidth;
                float minScale = pointsWidth / attribute.pointWidth;
                attribute.currentScale = minScale;
                attribute.minScale = minScale;
            }
            attribute.visibleCount = mainModule.getRect().width() / pointsWidth;
        } else {
            pointsMinWidth = pointsWidth = pointsSpace = 0;
            attribute.visibleCount = getAdapter().getCount();
        }
    }

    /**
     * 获取缩放后并且减去CandleSpace的CandleWidth
     */
    public float getSubtractSpacePointWidth() {
        return (attribute.pointWidth - attribute.pointSpace) * attribute.currentScale;
    }

    /**
     * 刷新Matrix
     */
    void resetMatrix() {
        float lastMaxScrollOffset = maxScrollOffset;
        float visibleScale = adapter.getCount() / attribute.visibleCount;
        float widthScale = mainModule.getRect().width() / adapter.getCount();
        computeScrollRange(mainModule.getRect(), visibleScale);
        postMatrixScale(matrixTouch, visibleScale, 1f);
        postMatrixScale(mainModule.getMatrix(), widthScale, 1f);
        postMatrixOffset(matrixOffset, mainModule.getRect().left, viewRect.top);
        postMatrixTranslate(matrixTouch, lastMaxScrollOffset);
        matrixTouch.getValues(touchValues);
    }

    /**
     * 布局完成
     */
    private void layoutComplete() {
        for (Map.Entry<Integer, List<AbsModule<AbsEntry>>> item : chartModules.entrySet()) {
            for (AbsModule<AbsEntry> module : item.getValue()) {
                if (module.isEnable()) {
                    module.onLayoutComplete();
                }
            }
        }
    }

    /**
     * 无边界检测地更新当前滚动量
     *
     * @param dx 变化量
     */
    public void updateCurrentTransX(float dx) {
        invalidateFrameGeometry();
        matrixTouch.getValues(touchValues);
        touchValues[Matrix.MTRANS_X] -= dx;
        matrixTouch.setValues(touchValues);
    }

    /**
     * 获取当前滚动量
     *
     * @return 当前滚动量
     */
    public float getCurrentTransX() {
        matrixTouch.getValues(touchValues);
        return touchValues[Matrix.MTRANS_X];
    }

    /**
     * 计算当前缩放下，X 轴方向的最小滚动值和最大滚动值
     *
     * @param rect   显示区域矩形
     * @param scaleX X 轴方向的缩放
     */
    protected void computeScrollRange(RectF rect, float scaleX) {
        minScrollOffset = attribute.leftScrollOffset;
        if (scaleX > 1f) {
            maxScrollOffset = rect.width() * (scaleX - 1f) + attribute.rightScrollOffset;
        } else {
            maxScrollOffset = attribute.rightScrollOffset;
        }
    }

    /**
     * 获取给定的 entryIndex 对应的当前试图区域的位置
     *
     * @param entryIndex entry 索引
     */
    public float getPointX(@NotNull Matrix matrix, float entryIndex) {
        points[0] = entryIndex;
        points[1] = 0;
        mapPoints(matrix, points);
        return points[0];
    }

    /**
     * 更新当前滚动量，当滚动到边界时将不能再滚动
     *
     * @param dx 变化量
     */
    public void scroll(float dx) {
        invalidateFrameGeometry();
        overScrollOffset = 0;
        matrixTouch.getValues(touchValues);
        float translate = touchValues[Matrix.MTRANS_X] - dx;
        touchValues[Matrix.MTRANS_X] = translate > minScrollOffset ? minScrollOffset : Math.max(translate, -maxScrollOffset);
        matrixTouch.setValues(touchValues);
    }

    /**
     * 缩放
     *
     * @param matrix       当前矩阵
     * @param contentRect  当前显示区域
     * @param visibleCount 当前显示区域的 X 轴方向上需要显示多少个 entry 值
     * @param x            在点(x, y)上缩放
     * @param y            在点(x, y)上缩放。由于 K 线图只会进行水平滚动，因此 y 值被忽略
     */
    protected void zoom(@NotNull Matrix matrix, RectF contentRect, float visibleCount, float x, float y) {
        invalidateFrameGeometry();
        int dataSize = adapter.getCount();
        float scaleX = dataSize / visibleCount;
        x = x < contentRect.left ? contentRect.left : Math.min(x, contentRect.right);
        touchPts[0] = x;
        touchPts[1] = 0;
        invertMapPoints(matrix, touchPts);
        computeScrollRange(contentRect, scaleX);
        float leftOffset = Math.max(0, getPointX(matrix, 0) - contentRect.left);
        float toMinVisibleIndex = visibleCount * (x - contentRect.left) / contentRect.width();
        float minVisibleIndex = touchPts[0] <= toMinVisibleIndex ? 0 : Math.abs(touchPts[0] - toMinVisibleIndex);
        float result = (maxScrollOffset - attribute.rightScrollOffset) * minVisibleIndex / (dataSize - visibleCount) - leftOffset;
        result = Math.min(maxScrollOffset, result);
        result = Math.max(-minScrollOffset, result);
        matrixTouch.getValues(touchValues);
        touchValues[Matrix.MSCALE_X] = scaleX;
        touchValues[Matrix.MTRANS_X] = -result + overScrollOffset;
        matrixTouch.setValues(touchValues);
    }

    /**
     * 坐标值校准(将矩阵计算出的屏幕像素坐标进行校准)
     *
     * @param pts 浮点数序列 [x0, y0, x1, y1, ...]
     */
    private void calibrationMapPoints(float[] pts, float xOffset, float yOffset) {
        int index;
        int increase = 1;
        if (xOffset != 0) {
            index = 0;
        } else if (yOffset != 0) {
            index = 1;
            increase += 1;
        } else {
            return;
        }
        for (int i = index; i < pts.length; i += increase) {
            if ((i & 1) == 1) {
                pts[i] += yOffset;
            } else {
                pts[i] += xOffset;
            }
        }
    }

    /**
     * 按给定矩阵将 entry 的值映射到屏幕像素上
     *
     * @param matrix 矩阵
     * @param pts    浮点数序列 [x0, y0, x1, y1, ...]
     */
    public void mapPoints(@NotNull Matrix matrix, float[] pts) {
        matrix.mapPoints(pts);
        matrixTouch.mapPoints(pts);
        matrixOffset.mapPoints(pts);
    }

    /** 批量映射缓冲中已写入的点，不处理预留容量。 */
    public void mapPointBatch(@NotNull Matrix matrix, float[] pts, int offset, int count) {
        matrix.mapPoints(pts, offset, pts, offset, count);
        matrixTouch.mapPoints(pts, offset, pts, offset, count);
        matrixOffset.mapPoints(pts, offset, pts, offset, count);
    }

    /**
     * 按给定矩阵将 entry 的值映射到屏幕像素上
     *
     * @param matrix 矩阵
     * @param pts    浮点数序列 [x0, y0, x1, y1, ...]
     */
    public void mapPoints(@NotNull Matrix matrix, float[] pts, float xOffset, float yOffset) {
        matrix.mapPoints(pts);
        matrixTouch.mapPoints(pts);
        matrixOffset.mapPoints(pts);
        calibrationMapPoints(pts, xOffset, -yOffset);
    }

    /**
     * 将基于屏幕像素的坐标反转成 entry 的值
     *
     * @param pts 浮点数序列 [x0, y0, x1, y1, ...]
     */
    public void invertMapPoints(@NotNull Matrix matrix, float[] pts) {
        matrixInvert.reset();

        matrixOffset.invert(matrixInvert);
        matrixInvert.mapPoints(pts);

        matrixTouch.invert(matrixInvert);
        matrixInvert.mapPoints(pts);

        matrix.invert(matrixInvert);
        matrixInvert.mapPoints(pts);
    }

    /** 合成当前坐标变换的逆矩阵，供同一帧的多次区域查询使用。 */
    public boolean invertTransform(@NotNull Matrix matrix, @NotNull Matrix out) {
        out.setConcat(matrixTouch, matrix);
        out.postConcat(matrixOffset);
        return out.invert(out);
    }

    /**
     * 值矩阵运算
     */
    protected void postMatrixValue(AbsModule<?> chartModule) {
        RectF rect = chartModule.getRect();//视图 rect
        Matrix matrix = chartModule.getMatrix();//视图 matrix
        float[] extremum = computeExtremumValue(chartModule);
        float deltaY = extremum[3] - extremum[1];
        if (deltaY == 0f) deltaY = 1f;
        float scaleX = rect.width() / extremum[2];
        float scaleY = rect.height() / deltaY;
        float translateY = rect.top + extremum[3] / deltaY * rect.height();
        matrix.reset();
        matrix.postScale(scaleX, -scaleY);
        matrix.postTranslate(0f, translateY);
    }

    /**
     * 偏移矩阵运算
     *
     * @param matrix  矩阵
     * @param offsetX 偏移量 X
     * @param offsetY 偏移量 Y
     */
    protected void postMatrixOffset(Matrix matrix, float offsetX, float offsetY) {
        matrix.reset();
        matrix.postTranslate(offsetX, offsetY);
    }

    /**
     * 滑动矩阵运算
     *
     * @param matrix              矩阵
     * @param lastMaxScrollOffset 上一次的最大滚动量
     */
    protected void postMatrixTranslate(Matrix matrix, float lastMaxScrollOffset) {
        float translate;
        if (firstLoad) {
            firstLoad = false;
            translate = cacheMaxScrollOffset > 0 ? cacheCurrentTransX + (cacheMaxScrollOffset - maxScrollOffset) : -maxScrollOffset;
        } else {
            translate = touchValues[Matrix.MTRANS_X] <= -lastMaxScrollOffset ? -maxScrollOffset : touchValues[Matrix.MTRANS_X] - (maxScrollOffset - lastMaxScrollOffset) - attribute.leftScrollOffset;
        }
        translate = Math.max(-maxScrollOffset, translate);
        translate = Math.min(minScrollOffset, translate);
        matrix.postTranslate(translate, 0f);
    }

    /**
     * 矩阵缩放运算
     *
     * @param matrix 矩阵
     * @param sx     x轴倍率
     * @param sy     y轴倍率
     */
    protected void postMatrixScale(Matrix matrix, float sx, float sy) {
        matrix.reset();
        matrix.postScale(sx, sy);
    }

    /**
     * 计算显示区域内 X,Y 轴的范围
     */
    protected float[] computeExtremumValue(AbsModule<?> module) {
        float[] extremum = module.getViewport().getExtremum();
        extremum[0] = 0f;
        extremum[2] = adapter.getCount();
        float minY = module.getIncrementMinY();
        float maxY = module.getIncrementMaxY();
        if (minY <= maxY && Float.isFinite(maxY - minY)) {
            extremum[1] = minY;
            extremum[3] = maxY;
        } else {
            extremum[1] = 0f;
            extremum[3] = 1f;
        }
        return extremum;
    }

    /**
     * 渲染Drawing
     */
    private void renderDrawing(Canvas canvas, AbsModule<AbsEntry> module) {
        float[] extremum = module.getViewport().getExtremum();
        var drawings = module.getDrawingList();
        for (int index = 0; index < drawings.size(); index++) {
            AbsDrawing<?, ?> drawing = drawings.get(index);
            if (checkDrawingState(drawing, module)) {
                drawing.readyComputation(canvas, begin, end, extremum);
            }
        }
        for (int index = 0; index < drawings.size(); index++) {
            AbsDrawing<?, ?> drawing = drawings.get(index);
            if (checkDrawingState(drawing, module)) {
                drawing.computeEntries(begin, end, extremum);
            }
        }
        for (int index = 0; index < drawings.size(); index++) {
            AbsDrawing<?, ?> drawing = drawings.get(index);
            if (checkDrawingState(drawing, module)) {
                drawing.onDraw(canvas, begin, end, extremum);
            }
        }
        for (int index = 0; index < drawings.size(); index++) {
            AbsDrawing<?, ?> drawing = drawings.get(index);
            if (checkDrawingState(drawing, module)) {
                drawing.drawOver(canvas);
            }
        }
    }

    /**
     * 检查绘制组件状态
     *
     * @return true:绘制  false:不绘制
     */
    private boolean checkDrawingState(AbsDrawing<?, ?> drawing, AbsModule<?> module) {
        if (!drawing.isInit()) {
            return false;
        }
        if (drawing instanceof IndexDrawing<?, ?> indexDrawing) {
            return module instanceof IndexModule<?> && ((IndexModule<?>) module).canRender(indexDrawing.getIndexType());
        }
        if (drawing instanceof TagDrawing<?> tagDrawing) {
            return module instanceof TagModule tagModule && tagModule.canRender(tagDrawing.getTagType());
        }
        return true;
    }

    /** 已绘制的几何随布局、数据或坐标变更失效。 */
    public void invalidateFrameGeometry() {
        frameDrawn = false;
        hitFrameDrawn = false;
        hitRevision++;
    }

    /** 实时数据已更新，但下一帧绘制前，屏幕仍显示上一帧的点击目标。 */
    public void invalidateDataGeometry() {
        if (isReady()) frameDrawn = false;
        else invalidateFrameGeometry();
    }

    public long getHitRevision() {
        return hitRevision;
    }

    public boolean isHitFrameDrawn(long id) {
        return hitFrameDrawn && frameId == id;
    }

    public long getFrameId() {
        return frameId;
    }

    public boolean isFrameDrawn(long id) {
        return frameDrawn && frameId == id;
    }

    /** 只开放当前图表本帧已计算的分区坐标。 */
    public boolean hasGeometryInputs(AbsModule<?> module) {
        return (matricesReady || frameDrawn) && module != null && module.getViewport().isReady(renderKey, frameId);
    }

    /** 组合时指定先摆放的实例，顺序与 Canvas 层级无关。 */
    public void setPlacementOrder(AbsDrawing<?, ?>... drawings) {
        if (drawings == null) return;
        placementOrder = drawings.length == 0 ? null : drawings.clone();
        invalidateFrameGeometry();
    }

    /** 被禁用或已移除的来源不参与查询。 */
    public boolean canQueryGeometry(AbsDrawing<?, ?> drawing, AbsModule<?> module) {
        return isReady() && drawing != null && checkDrawingState(drawing, module)
                && isActiveModule(module)
                && (!module.isOverlay() || isViewportActive(module))
                && containsInstance(module.getDrawingList(), drawing);
    }

    /** 直接移除或禁用布局模块后，叠层不可再命中上一帧的内容。 */
    private boolean isViewportActive(AbsModule<?> layer) {
        var viewport = layer.getViewport();
        var modules = chartModules.get(viewport.getGroup());
        if (modules == null) return false;
        for (int i = 0; i < modules.size(); i++) {
            var module = modules.get(i);
            if (module.getViewport() == viewport && !module.isOverlay()) return module.isEnable();
        }
        return false;
    }

    private boolean isActiveModule(AbsModule<?> module) {
        return module != null && module.isEnable() && containsInstance(chartModules.get(module.getModuleGroup()), module);
    }

    private static boolean containsInstance(List<?> list, Object instance) {
        if (list == null) return false;
        for (int i = 0, size = list.size(); i < size; i++) {
            if (list.get(i) == instance) return true;
        }
        return false;
    }

    /**
     * 测量模块占用高度（用于View高度模式为WRAP_CONTENT时）
     */
    public int measureViewHeight() {
        return measureUtils.measureViewHeight(attribute, chartModules);
    }

    /**
     * 测量模块大小
     */
    public void measureModuleSize() {
        measureUtils.measureModuleSize(attribute, viewRect, chartModules, isProrate);
    }

    /**
     * 重置图表组件
     */
    public void resetChartModules() {
        invalidateFrameGeometry();
        placementOrder = null;
        this.chartModules.clear();
        this.focusModule = null;
        this.mainModule = null;
        clearHighlight();
    }

    /**
     * 添加图表组件
     */
    public void addModule(AbsModule<? extends AbsEntry> module) {
        if (module == null) return;
        if (module instanceof TagModule tag) {
            String key = tag.getKey();
            if (key == null || key.isEmpty() || !tag.isOverlay()) return;
            var layers = chartModules.get(module.getModuleGroup());
            if (layers != null) {
                for (var item : layers) {
                    if (item instanceof TagModule existing && key.equals(existing.getKey())) return;
                }
            }
        }
        List<AbsModule<AbsEntry>> modules = chartModules.computeIfAbsent(module.getModuleGroup(), k -> new ArrayList<>());
        invalidateFrameGeometry();
        modules.add((AbsModule<AbsEntry>) module);
    }

    /**
     * 获取绘制区域
     *
     * @return 绘制区域
     */
    public RectF getViewRect() {
        return viewRect;
    }

    /**
     * 获取最小显示的位置
     */
    public int getBegin() {
        return begin;
    }

    /**
     * 获取最大显示的位置
     */
    public int getEnd() {
        return end;
    }

    /** 按分组查询已装配的模块，布局前也可使用。 */
    public List<AbsModule<AbsEntry>> getModules(@ModuleGroup int group) {
        var modules = chartModules.get(group);
        return modules == null ? Collections.emptyList() : modules;
    }

    /**
     * 获取所有模型
     */
    public LinkedHashMap<Integer, List<AbsModule<AbsEntry>>> getModules() {
        return chartModules;
    }

    /**
     * 根据当前可见的主图组件
     */
    public AbsModule<AbsEntry> getMainModule() {
        return mainModule;
    }

    /**
     * Click事件判定
     *
     * @return (返回响应事件的元素ID)
     */
    public int onClick(float x, float y) {
        AbsDrawing<?, ?> drawing = findClickDrawing(x, y);
        return drawing == null ? ClickDrawingID.ID_NONE : drawing.getId();
    }

    public AbsDrawing<?, ?> findClickDrawing(float x, float y) {
        for (List<AbsModule<AbsEntry>> modules : chartModules.values()) {
            for (int i = 0; i < modules.size(); i++) {
                AbsModule<?> module = modules.get(i);
                if (module.isOverlay() && !isViewportActive(module)) continue;
                AbsDrawing<?, ?> drawing = module.findClickDrawing(x, y);
                if (drawing != null && drawing.getId() != ClickDrawingID.ID_NONE) return drawing;
            }
        }
        return null;
    }

    /**
     * 重置x,y焦点的Module
     */
    public void resetFocusModule(float x, float y) {
        boolean active = isActiveModule(focusModule);
        if (active && focusModule.getRect().contains(x, y)) return;
        for (Map.Entry<Integer, List<AbsModule<AbsEntry>>> item : chartModules.entrySet()) {
            if (item.getKey() == ModuleGroup.FLOAT || item.getKey() == ModuleGroup.TAG) continue;
            for (AbsModule<AbsEntry> module : item.getValue()) {
                if (!module.isEnable()) continue;
                if (module.getRect().contains(x, y)) {
                    focusModule = module;
                    return;
                }
            }
        }
        if (!active) focusModule = mainModule;
    }

    /**
     * 开始渲染
     */
    public void render(Canvas canvas) {
        if (!isReady()) {
            invalidateFrameGeometry();
            return;
        }
        frameDrawn = hitFrameDrawn = false;
        frameId++;
        computeVisibleIndex();
        computeMinMax();
        highlightIndex = -1;
        if (highlight) {
            resetFocusModule(highlightTouchX, highlightTouchY);
            RectF rect = focusModule.getRect();
            highlightPoint[0] = Math.max(rect.left, Math.min(highlightTouchX, rect.right));
            highlightPoint[1] = Math.max(rect.top, Math.min(highlightTouchY, rect.bottom));
        }
        try {
            matricesReady = true;
            if (highlight && begin < end) resolveHighlight();
            if (placementOrder != null) {
                for (var drawing : placementOrder) {
                    if (drawing != null) drawing.preparePlacement(this, begin, end);
                }
            }
            for (var modules : chartModules.values()) {
                for (int i = 0; i < modules.size(); i++) {
                    var module = modules.get(i);
                    if (!module.isEnable()) continue;
                    if (!module.isOverlay()) {
                        renderDrawing(canvas, module);
                        continue;
                    }
                    if (!module.getViewport().isReady(renderKey, frameId)) continue;
                    int save = canvas.save();
                    try {
                        canvas.clipRect(module.getRect());
                        renderDrawing(canvas, module);
                    } finally {
                        canvas.restoreToCount(save);
                    }
                }
            }
            frameDrawn = hitFrameDrawn = true;
        } finally {
            matricesReady = false;
        }
    }

    /**
     * 主图矩阵就绪后，命中当前触点。
     */
    protected void resolveHighlight() {
    }

    /**
     * 每个独立分区统计一次可见极值并更新矩阵，叠层共享计算结果。
     */
    protected void computeMinMax() {
        for (var modules : chartModules.values()) {
            for (int index = 0; index < modules.size(); index++) {
                var module = modules.get(index);
                if (module.isEnable() && !module.isOverlay()) {
                    module.resetMinMax();
                    for (int i = begin; i < end; i++) {
                        module.computeMinMax(adapter.getItem(i));
                    }
                    postMatrixValue(module);
                    module.getViewport().markReady(renderKey, frameId);
                }
            }
        }
    }

    /**
     * 计算当前显示区域内的 X 轴范围
     */
    protected void computeVisibleIndex() {
        begin = 0;
        end = getAdapter().getCount();
    }

    /**
     * 配置文件更改回调
     */
    public void onAttributeChange() {
        for (Map.Entry<Integer, List<AbsModule<AbsEntry>>> item : chartModules.entrySet()) {
            for (AbsModule<AbsEntry> module : item.getValue()) {
                module.resetDrawing();
            }
        }
    }

    /**
     * 数据更改
     */
    public void onDataChange() {
        invalidateDataGeometry();
        highlightIndex = -1;
        if (isReady()) {
            resetPointsWidth();
            resetMatrix();
        }
    }

    /**
     * 是否已经就绪
     */
    public boolean isReady() {
        return isActiveModule(mainModule) && !viewRect.isEmpty() && null != adapter && adapter.getCount() > 0;
    }
}
