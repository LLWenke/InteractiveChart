package com.wk.chart.interfaces;

import android.graphics.RectF;

import androidx.annotation.Nullable;

/** 支持直接查询下标范围的绘制来源，范围为 [begin, end)。 */
public interface IndexedOutlineProvider extends DrawingOutlineProvider {
    boolean visitGeometry(int begin, int end, @Nullable RectF area, Visitor visitor);

    @Override
    default boolean visitGeometry(@Nullable RectF area, Visitor visitor) {
        return visitGeometry(0, Integer.MAX_VALUE, area, visitor);
    }
}
