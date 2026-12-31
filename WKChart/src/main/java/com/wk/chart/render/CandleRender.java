
package com.wk.chart.render;

import android.graphics.Matrix;
import android.graphics.RectF;

import com.wk.chart.adapter.CandleAdapter;
import com.wk.chart.compat.attribute.CandleAttribute;

/**
 * <p>CandleRender 蜡烛图渲染器</p>
 */

public class CandleRender extends AbsRender<CandleAdapter, CandleAttribute> {
    private static final String TAG = "CandleRender";
    private final float[] contentPts = new float[4];//[x0, y0, x1, y1]

    public CandleRender(CandleAttribute attribute, RectF viewRect) {
        super(attribute, viewRect);
    }

    /**
     * 缩放
     *
     * @param x 在点(x, y)上缩放
     * @param y 在点(x, y)上缩放
     */
    @Override
    public void onZoom(float x, float y) {
        if (adapter.getCount() == 0 || !attribute.canScroll) return;
        resetPointsWidth();
        zoom(mainModule.getMatrix(), mainModule.getRect(), attribute.visibleCount, x, y);
    }

    @Override
    protected void resolveHighlight() {
        Matrix matrix = mainModule.getMatrix();
        contentPts[0] = begin;
        contentPts[1] = 0f;
        contentPts[2] = end;
        contentPts[3] = 0f;
        mapPoints(matrix, contentPts);
        float left = contentPts[0];
        float width = contentPts[2] - left;
        if (!(width > 0f)) {
            return;
        }
        float[] point = getHighlightPoint();
        double step = (double) width / (end - begin);
        // 触点落在两根蜡烛的边界时，选择左边一根。
        int offset = (int) Math.ceil((point[0] - left) / step) - 1;
        offset = Math.clamp(offset, 0, end - begin - 1);
        setResolvedHighlight(begin + offset, (float) (left + (offset + 0.5) * step), point[1]);
    }

    /**
     * 计算当前显示区域内的 X 轴范围
     */
    @Override
    protected void computeVisibleIndex() {
        RectF rectF = mainModule.getRect();
        Matrix matrix = mainModule.getMatrix();
        contentPts[0] = rectF.left;
        invertMapPoints(matrix, contentPts);
        begin = Math.max((int) contentPts[0], 0);
        end = (int) (begin + Math.ceil(attribute.visibleCount) + 1);
        if (Math.ceil(getPointX(matrix, end) - pointsWidth) >= rectF.width()) end--;
        end = Math.min(end, getAdapter().getCount());
        begin = Math.min(begin, end);
    }
}
