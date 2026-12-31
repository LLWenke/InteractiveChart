
package com.wk.chart.render;

import android.graphics.Matrix;
import android.graphics.RectF;

import com.wk.chart.adapter.DepthAdapter;
import com.wk.chart.compat.attribute.DepthAttribute;
import com.wk.chart.module.AbsModule;
import com.wk.chart.module.DepthModule;

/**
 * <p>DepthRender 深度图渲染器</p>
 */

public class DepthRender extends AbsRender<DepthAdapter, DepthAttribute> {
    private static final String TAG = "DepthRender";

    public DepthRender(DepthAttribute attribute, RectF viewRect) {
        super(attribute, viewRect);
    }

    /**
     * 复用深度图绘制时已映射到屏幕的阶梯线段。
     */
    public void resolveHighlightSegment(int index, float startX, float endX, float y) {
        float x = getHighlightPoint()[0];
        if (x >= Math.min(startX, endX) && x <= Math.max(startX, endX)) {
            setResolvedHighlight(index, x, y);
        }
    }

    @Override
    protected void layoutModule() {
        super.layoutModule();
        AbsModule<?> mainModule = getMainModule();
        if (mainModule instanceof DepthModule depthModule) {
            //这里要修正X轴2倍的折线宽度（因为X轴分买单，卖单2个折线图，所以为2倍）
            depthModule.setXCorrectedValue(attribute.polylineWidth, 2f);
            //这里要修正Y轴1倍的折线宽度（因为Y轴买单，卖单2个折线图都基于View的Bottom，所以为1倍）
            depthModule.setYCorrectedValue(attribute.polylineWidth, 1f);
        }
    }

    /**
     * 数据更新回调
     */
    @Override
    protected void resetMatrix() {
        AbsModule<?> mainModule = getMainModule();
        if (mainModule instanceof DepthModule depthModule) {
            computeScrollRange(depthModule.getRect(), 1f);
            postMatrixScale(depthModule.getMatrix(), 1f, 1f);
            postMatrixScale(matrixTouch, 1f, 1f);
            postMatrixOffset(matrixOffset,
                    depthModule.getRect().left + depthModule.getXOffset() * 2f,
                    viewRect.top - depthModule.getYOffset());
        } else {
            super.resetMatrix();
        }
    }

    @Override
    protected float[] computeExtremumValue(AbsModule<?> module) {
        float[] extremum = super.computeExtremumValue(module);
        if (module instanceof DepthModule depthModule) {
            float minX = depthModule.getIncrementMinX();
            float maxX = depthModule.getIncrementMaxX();
            if (maxX > minX && Float.isFinite(maxX - minX)) {
                extremum[0] = minX;
                extremum[2] = maxX;
            }
        }
        return extremum;
    }

    @Override
    protected void postMatrixValue(AbsModule<?> module) {
        if (module instanceof DepthModule depthModule) {
            RectF rect = depthModule.getRect();//视图 rect
            Matrix matrix = depthModule.getMatrix();//视图 matrix
            float[] extremum = computeExtremumValue(depthModule);
            float deltaX = extremum[2] - extremum[0];
            float deltaY = extremum[3] - extremum[1];
            if (deltaY == 0f) deltaY = 1f;
            float scaleX = (rect.width() - depthModule.getXCorrectedValue()) / deltaX;
            float scaleY = (rect.height() - depthModule.getYCorrectedValue()) / deltaY;
            float translateX = extremum[0] * scaleX;
            float translateY = rect.top + extremum[3] / deltaY * rect.height();
            matrix.reset();
            matrix.postScale(scaleX, -scaleY);
            matrix.postTranslate(-translateX, translateY);
        } else {
            super.postMatrixValue(module);
        }
    }

    /**
     * 缩放
     *
     * @param x 在点(x, y)上缩放
     * @param y 在点(x, y)上缩放
     */
    @Override
    public void onZoom(float x, float y) {
    }

    @Override
    public boolean canScroll() {
        return false;
    }

    @Override
    public boolean canDragging(float dx) {
        return false;
    }

}
