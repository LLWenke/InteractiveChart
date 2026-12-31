package com.wk.chart.module;

import android.graphics.Matrix;
import android.graphics.RectF;

import com.wk.chart.enumeration.IndexType;
import com.wk.chart.enumeration.ModuleGroup;

/** 一个布局分区的坐标体系，由分区创建，叠层只读共享。 */
public final class ChartViewport {
    /** 创建分区的模块分组，用于校验分区是否仍在当前图表中。 */
    private final @ModuleGroup int group;
    /** 分区在画布上的边界。 */
    final RectF rect = new RectF();
    /** 数据值到分区坐标的变换。 */
    final Matrix matrix = new Matrix();
    /** 布局前确定的分区宽高。 */
    float width, height;
    /** 当前主指标，非指标分区没有主指标。 */
    @IndexType int primaryIndexType = IndexType.NONE;
    /** 与矩阵对应的数据范围 [minX, minY, maxX, maxY]。 */
    private final float[] extremum = new float[4];
    /** 区分不同图表的同号帧，不持有渲染器。 */
    private Object renderKey;
    /** 最近一次完成矩阵计算的帧号。 */
    private long frameId = -1;

    /** 仅由创建分区的模块分配，叠层通过 getViewport() 复用。 */
    ChartViewport(@ModuleGroup int group) {
        this.group = group;
    }

    /** 获取布局分组。 */
    public @ModuleGroup int getGroup() {
        return group;
    }

    /** 返回分区复用的范围数组，由渲染器更新。 */
    public float[] getExtremum() {
        return extremum;
    }

    /** 标记本帧坐标已准备好。 */
    public void markReady(Object renderKey, long frameId) {
        this.renderKey = renderKey;
        this.frameId = frameId;
    }

    /** 未参与本帧计算的分区不可继续使用旧矩阵。 */
    public boolean isReady(Object renderKey, long frameId) {
        return this.renderKey == renderKey && this.frameId == frameId;
    }
}
