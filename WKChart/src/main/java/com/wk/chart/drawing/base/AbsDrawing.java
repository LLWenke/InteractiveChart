
package com.wk.chart.drawing.base;

import android.graphics.Canvas;
import android.graphics.RectF;

import com.wk.chart.enumeration.ClickDrawingID;
import com.wk.chart.module.AbsModule;
import com.wk.chart.render.AbsRender;

import java.util.Arrays;

/**
 * <p>AbsDrawing</p>
 * 绘制组件基类
 */

public abstract class AbsDrawing<T extends AbsRender<?, ?>, A extends AbsModule<?>> {
    protected final float[] margin; //边距[left, top, right, bottom]
    protected final int id;//组件ID值
    private boolean initState = false;//是否初始化
    private boolean layoutReady;
    private long drawnFrameId = -1;
    protected RectF viewRect; // 绘制区域
    protected T render;//渲染工厂
    protected A chartModule;//模块

    protected AbsDrawing() {
        this(ClickDrawingID.ID_NONE);
    }

    protected AbsDrawing(int id) {
        this.id = id;
        this.margin = new float[4];
        this.viewRect = new RectF();
    }

    /**
     * 初始化
     *
     * @param render      渲染工厂
     * @param chartModule 模块
     */
    public void onInit(T render, A chartModule) {
        this.initState = true;
        this.layoutReady = false;
        this.drawnFrameId = -1;
        this.render = render;
        this.chartModule = chartModule;
        this.viewRect.set(chartModule.getRect());
        Arrays.fill(margin, 0);
    }

    /**
     * 准备计算
     *
     * @param begin    开始位置索引
     * @param end      结束位置索引
     * @param extremum 当前视图区域的 X,Y 轴的极值[x0, y0, x1, y1]
     */
    public void readyComputation(Canvas canvas, int begin, int end, float[] extremum) {
    }

    /** 可移动元素可在组合指定的顺序中先完成摆放。 */
    public void preparePlacement(int begin, int end) {
    }

    public final void preparePlacement(AbsRender<?, ?> owner, int begin, int end) {
        if (render == owner && hasGeometryInputs()) preparePlacement(begin, end);
    }

    /**
     * 坐标计算
     *
     * @param begin   开始位置索引
     * @param end     结束位置索引
     * @param current 当前循环中的 entry 索引
     */
    public void onComputation(int begin, int end, int current, float[] extremum) {
    }

    public void computeEntries(int begin, int end, float[] extremum) {
        for (int i = begin; i < end; i++) onComputation(begin, end, i, extremum);
    }

    /**
     * 计算结束，开始绘制
     *
     * @param canvas   canvas
     * @param begin    开始位置索引
     * @param end      结束位置索引
     * @param extremum 当前视图区域的 X,Y 轴的极值[x0, y0, x1, y1]
     */
    public void onDraw(Canvas canvas, int begin, int end, float[] extremum) {
    }

    /**
     * 绘制结束
     *
     * @param canvas canvas
     */
    public void drawOver(Canvas canvas) {
    }

    /**
     * 初始化配置信息
     */
    public void onInitConfig() {
    }

    /**
     * 视图布局完成，更新绘制区域
     */
    public void onLayoutComplete() {
        if (null == chartModule) return;
        viewRect.set(chartModule.getRect());
        drawnFrameId = -1;
        layoutReady = true;
    }

    protected final boolean isGeometryReady() {
        return layoutReady && render.canQueryGeometry(this, chartModule);
    }

    protected final boolean hasGeometryInputs() {
        return isGeometryReady() && render.hasGeometryInputs(chartModule);
    }

    protected final void markGeometryDrawn() {
        drawnFrameId = render.getFrameId();
    }

    protected final boolean isDrawnGeometryReady() {
        return isGeometryReady() && render.isFrameDrawn(drawnFrameId);
    }

    protected final boolean isDrawnHitReady() {
        return isGeometryReady() && render.isHitFrameDrawn(drawnFrameId);
    }

    public final AbsModule<?> getChartModule() {
        return chartModule;
    }

    /**
     * 是否初始化完成
     */
    public boolean isInit() {
        return initState;
    }

    /**
     * 重置初始化状态
     */
    public void resetInit() {
        this.initState = false;
        this.layoutReady = false;
        this.drawnFrameId = -1;
    }

    /**
     * 初始化边距
     */
    public float[] onInitMargin(float viewWidth, float viewHeight) {
        return margin;
    }

    /**
     * 边距重叠
     *
     * @return 是否可重叠(默认 : true)
     */
    public boolean marginOverlap() {
        return true;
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
     * 获取id
     *
     * @return id值
     */
    public int getId() {
        return id;
    }

}
