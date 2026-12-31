package com.wk.chart.module;

import android.graphics.Matrix;
import android.graphics.RectF;

import com.wk.chart.drawing.base.AbsDrawing;
import com.wk.chart.drawing.base.TagDrawing;
import com.wk.chart.entry.AbsEntry;
import com.wk.chart.entry.ValueEntry;
import com.wk.chart.enumeration.ClickDrawingID;
import com.wk.chart.enumeration.ModuleGroup;
import com.wk.chart.interfaces.IDrawingClickListener;
import com.wk.chart.render.AbsRender;

import java.util.ArrayList;
import java.util.Arrays;

/**
 * <p>组件base类</p>
 */

public abstract class AbsModule<T extends AbsEntry> {
    /** 独立分区或叠层共享的坐标体系。 */
    protected final ChartViewport viewport;
    /** 只有创建分区的模块负责写入坐标。 */
    private final boolean overlay;

    private final ArrayList<AbsDrawing<AbsRender<?, ?>, AbsModule<?>>> drawingList = new ArrayList<>();

    protected final ValueEntry maxEntry = new ValueEntry(-Double.MAX_VALUE); //最大值

    protected final ValueEntry minEntry = new ValueEntry(Double.MAX_VALUE); //最小值

    protected final float[] drawingMargin; //边距[left, top, right, bottom]

    protected final float[] drawingNonOverlapMargin; //非重叠边距[left, top, right, bottom]

    private boolean enable = false;//模块状态

    @ModuleGroup
    private final int moduleGroup;//模型分组

    protected ValueEntry maxY;// Y 轴上指标的最大值

    protected ValueEntry minY;// Y 轴上指标的最小值

    protected ValueEntry maxX;// X 轴上指标的最大值

    protected ValueEntry minX;// X 轴上指标的最小值

    protected float xScale = 0;// X 轴缩放因子

    protected float yScale = 0.04f;// Y 轴缩放因子

    protected AbsModule(@ModuleGroup int moduleGroupType) {
        this(moduleGroupType, null);
    }

    /** 叠层复用已有分区，其余模块独立创建坐标体系。 */
    protected AbsModule(@ModuleGroup int moduleGroupType, ChartViewport shared) {
        this.overlay = shared != null;
        this.viewport = overlay ? shared : new ChartViewport(moduleGroupType);
        this.moduleGroup = moduleGroupType;
        this.drawingMargin = new float[4];
        this.drawingNonOverlapMargin = new float[4];
        this.maxY = maxEntry;
        this.maxX = maxEntry;
        this.minX = minEntry;
        this.minY = minEntry;
    }

    public abstract void computeMinMax(T entry);

    public void onSizeChanged(float width, float height) {
        if (isOverlay()) return;
        viewport.width = width;
        viewport.height = height;
    }

    public void resetMinMax() {
        this.maxY = maxEntry;
        this.maxX = maxEntry;
        this.minX = minEntry;
        this.minY = minEntry;
    }

    /** 获取当前分区，供装配叠层时共享。 */
    public final ChartViewport getViewport() {
        return viewport;
    }

    /** 共享分区的叠层不参与测量和矩阵计算。 */
    public final boolean isOverlay() {
        return overlay;
    }

    public Matrix getMatrix() {
        return viewport.matrix;
    }

    public RectF getRect() {
        return viewport.rect;
    }

    public void setRect(float left, float top, float right, float bottom) {
        if (!isOverlay()) viewport.rect.set(left, top, right, bottom);
    }

    public void setRect(RectF rect) {
        if (!isOverlay()) viewport.rect.set(rect);
    }

    /**
     * 重置组件
     */
    public void resetDrawing() {
        Arrays.fill(drawingMargin, 0);
        Arrays.fill(drawingNonOverlapMargin, 0);
        for (AbsDrawing<?, ?> drawing : getDrawingList()) {
            drawing.resetInit();
        }
    }

    /**
     * 初始化组件
     *
     * @param render 渲染工厂
     */
    public void initDrawing(AbsRender<?, ?> render) {
        boolean tagHost = this instanceof TagModule;
        for (AbsDrawing<AbsRender<?, ?>, AbsModule<?>> drawing : getDrawingList()) {
            if (!tagHost && TagDrawing.class.isInstance(drawing)) continue;
            if (!drawing.isInit()) {
                drawing.onInit(render, this);
            }
            drawing.onInitConfig();
        }
    }

    /**
     * 初始化组件的边距
     */
    public void initDrawingMargin(float viewWidth, float viewHeight) {
        Arrays.fill(drawingMargin, 0);
        Arrays.fill(drawingNonOverlapMargin, 0);
        for (AbsDrawing<?, ?> drawing : getDrawingList()) {
            if (!drawing.isInit()) {
                continue;
            }
            float[] margins = drawing.onInitMargin(viewWidth, viewHeight);
            if (drawing.marginOverlap()) {
                if (margins[0] > drawingMargin[0]) {
                    drawingMargin[0] = margins[0];
                }
                if (margins[1] > drawingMargin[1]) {
                    drawingMargin[1] = margins[1];
                }
                if (margins[2] > drawingMargin[2]) {
                    drawingMargin[2] = margins[2];
                }
                if (margins[3] > drawingMargin[3]) {
                    drawingMargin[3] = margins[3];
                }
            } else {
                drawingNonOverlapMargin[0] += margins[0];
                drawingNonOverlapMargin[1] += margins[1];
                drawingNonOverlapMargin[2] += margins[2];
                drawingNonOverlapMargin[3] += margins[3];
            }
        }
        drawingMargin[0] += drawingNonOverlapMargin[0];
        drawingMargin[1] += drawingNonOverlapMargin[1];
        drawingMargin[2] += drawingNonOverlapMargin[2];
        drawingMargin[3] += drawingNonOverlapMargin[3];
    }

    public ArrayList<AbsDrawing<AbsRender<?, ?>, AbsModule<?>>> getDrawingList() {
        return drawingList;
    }

    public void addDrawing(AbsDrawing<? extends AbsRender<?, ?>, ? extends AbsModule<?>> drawing) {
        drawingList.add((AbsDrawing<AbsRender<?, ?>, AbsModule<?>>) drawing);
    }

    public boolean removeDrawing(Class<? extends AbsDrawing<?, ?>> drawing) {
        for (int i = 0; i < drawingList.size(); i++) {
            AbsDrawing<AbsRender<?, ?>, AbsModule<?>> item = drawingList.get(i);
            if (item.getClass().isAssignableFrom(drawing)) {
                drawingList.remove(i);
                return true;
            }
        }
        return false;
    }

    public boolean isEnable() {
        return enable;
    }

    @ModuleGroup
    public int getModuleGroup() {
        return moduleGroup;
    }

    public void setEnable(boolean enable) {
        this.enable = enable;
    }

    public void setXScale(float xScale) {
        this.xScale = xScale;
    }

    public void setYScale(float yScale) {
        this.yScale = yScale;
    }

    public ValueEntry getMaxY() {
        return maxY;
    }

    protected void setMaxY(ValueEntry maxY) {
        if (maxY.value > this.maxY.value) {
            this.maxY = maxY;
        }
    }

    public ValueEntry getMinY() {
        return minY;
    }

    protected void setMinY(ValueEntry minY) {
        if (minY.value < this.minY.value) {
            this.minY = minY;
        }
    }

    public ValueEntry getMaxX() {
        return maxX;
    }

    protected void setMaxX(ValueEntry maxX) {
        if (maxX.value > this.maxX.value) {
            this.maxX = maxX;
        }
    }

    public ValueEntry getMinX() {
        return minX;
    }

    protected void setMinX(ValueEntry minX) {
        if (minX.value < this.minX.value) {
            this.minX = minX;
        }
    }

    public float getIncrementMinX() {
        return (float) (minX.value - (maxX.value - minX.value) * xScale);
    }

    public float getIncrementMaxX() {
        return (float) (maxX.value + (maxX.value - minX.value) * xScale);
    }

    public float getIncrementMinY() {
        return (float) (minY.value - (maxY.value - minY.value) * yScale);
    }

    public float getIncrementMaxY() {
        return (float) (maxY.value + (maxY.value - minY.value) * yScale);
    }

    public float getWidth() {
        return viewport.width;
    }

    public float getHeight() {
        return viewport.height;
    }

    public float[] getDrawingMargin() {
        return drawingMargin;
    }

    public float[] getDrawingNonOverlapMargin() {
        return drawingNonOverlapMargin;
    }

    /**
     * 布局完成
     */
    public void onLayoutComplete() {
        for (AbsDrawing<AbsRender<?, ?>, AbsModule<?>> drawing : getDrawingList()) {
            if (drawing.isInit()) {
                drawing.onLayoutComplete();
            }
        }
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
        if (!isEnable() || !getRect().contains(x, y)) {
            return null;
        }
        for (int i = 0; i < drawingList.size(); i++) {
            AbsDrawing<?, ?> drawing = drawingList.get(i);
            if (drawing instanceof IDrawingClickListener listener && listener.onDrawingClick(x, y)) {
                return drawing;
            }
        }
        return null;
    }

}
