package com.wk.chart.interfaces;

import com.wk.chart.entry.ValueEntry;

import java.util.Collections;
import java.util.Map;

public interface IAnimator {
    /**
     * 获取可参与动画的值组。调用方不得修改映射或替换数组元素。
     */
    default Map<Integer, ValueEntry[]> getAnimatableValues() {
        return Collections.emptyMap();
    }
}
