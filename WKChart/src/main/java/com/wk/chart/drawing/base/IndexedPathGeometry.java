package com.wk.chart.drawing.base;

import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import com.wk.chart.interfaces.DrawingOutlineProvider;
import com.wk.chart.module.AbsModule;
import com.wk.chart.render.AbsRender;

/** 仅在查询时使用，不参与批量路径构建。 */
public final class IndexedPathGeometry {
    public final Path path = new Path();
    private final PathGeometry geometry = new PathGeometry();
    private final Matrix inverse = new Matrix();
    private final float[] inverseValues = new float[9];
    private AbsRender<?, ?> inverseOwner;
    private Matrix inverseSource;
    private long inverseFrame = -1;
    private boolean independentX;
    public int begin;
    public int end;

    public boolean prepare(AbsRender<?, ?> render, AbsModule<?> module, RectF viewport, RectF area,
                    int begin, int end, float strokeWidth) {
        return prepare(render, module, viewport, area, begin, end, Math.max(1f, strokeWidth), 0);
    }

    /** 连续图形需保留横跨窗口边缘的线段及其相邻连接点。 */
    public boolean prepareContinuous(AbsRender<?, ?> render, AbsModule<?> module, RectF viewport, RectF area,
                                     int begin, int end, float strokeWidth) {
        return prepare(render, module, viewport, area, begin, end, 2f * strokeWidth, 1);
    }

    private boolean prepare(AbsRender<?, ?> render, AbsModule<?> module, RectF viewport, RectF area,
                            int begin, int end, float pad, int neighbors) {
        if (geometry.isVisiting() || viewport.isEmpty()
                || (area != null && (area.isEmpty() || !RectF.intersects(area, viewport)))) return false;
        this.begin = Math.max(begin, render.getBegin());
        this.end = Math.min(end, render.getEnd());
        if (area != null && this.begin < this.end) {
            Matrix matrix = module.getMatrix();
            long frame = render.getFrameId();
            if (frame != inverseFrame || render != inverseOwner || matrix != inverseSource) {
                independentX = false;
                inverseFrame = frame;
                inverseOwner = render;
                inverseSource = matrix;
                if (render.invertTransform(matrix, inverse)) {
                    inverse.getValues(inverseValues);
                    independentX = inverseValues[Matrix.MSKEW_X] == 0f
                            && inverseValues[Matrix.MPERSP_0] == 0f
                            && inverseValues[Matrix.MPERSP_1] == 0f
                            && inverseValues[Matrix.MPERSP_2] == 1f;
                }
            }
            // X 依赖 Y 时不用单行反推，以免漏掉从其他高度进入窗口的图形。
            if (independentX) {
                float left = Math.max(area.left, viewport.left) - pad;
                float right = Math.min(area.right, viewport.right) + pad;
                float scale = inverseValues[Matrix.MSCALE_X], translate = inverseValues[Matrix.MTRANS_X];
                left = left * scale + translate;
                right = right * scale + translate;
                // 仅影响初筛，向外取整以容纳矩阵合成的浮点误差。
                this.begin = Math.max(this.begin, (int) Math.floor(Math.min(left, right) - 0.001f) - neighbors);
                this.end = Math.min(this.end, (int) Math.ceil(Math.max(left, right) + 0.001f) + neighbors);
            }
        }
        return this.begin < this.end;
    }

    public boolean visit(RectF viewport, RectF area, Paint paint, DrawingOutlineProvider.Visitor visitor) {
        return visit(viewport, area, path, paint, visitor);
    }

    public boolean visit(RectF viewport, RectF area, Path path, Paint paint, DrawingOutlineProvider.Visitor visitor) {
        return geometry.visit(path, paint, viewport, area, visitor);
    }
}

