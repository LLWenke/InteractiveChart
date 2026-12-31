package com.wk.chart.module;

import com.wk.chart.entry.DepthEntry;
import com.wk.chart.enumeration.IndexType;
import com.wk.chart.enumeration.ModuleGroup;

/**
 * <p>深度图模块</p>
 */

public class DepthModule extends IndexModule<DepthEntry> {
    private float xCorrectedValue, yCorrectedValue;// X,Y 轴校正值（这里多用于line的宽度修正）
    private float xOffset, yOffset;// X,Y 轴实际偏移数值（用于修正折线偏移后被影响的数值）

    public DepthModule() {
        super(ModuleGroup.MAIN, IndexType.DEPTH);
    }

    @Override
    public void computeMinMax(DepthEntry entry) {
        //计算最小值
        setMinY(entry.getTotalAmount());
        setMinX(entry.getPrice());
        //计算最大值
        setMaxY(entry.getTotalAmount());
        setMaxX(entry.getPrice());
    }

    @Override
    public float getIncrementMinY() {
        return (float) minY.value;
    }

    public float getXCorrectedValue() {
        return xCorrectedValue;
    }

    public void setXCorrectedValue(float strokeWidth, float multiple) {
        this.xCorrectedValue = strokeWidth * multiple;
        this.xOffset = strokeWidth / 2f;
    }

    public float getYCorrectedValue() {
        return yCorrectedValue;
    }

    public void setYCorrectedValue(float strokeWidth, float multiple) {
        this.yCorrectedValue = strokeWidth * multiple;
        this.yOffset = strokeWidth / 2f;
    }

    public float getXOffset() {
        return xOffset;
    }

    public float getYOffset() {
        return yOffset;
    }
}
