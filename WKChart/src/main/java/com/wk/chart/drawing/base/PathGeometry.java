package com.wk.chart.drawing.base;

import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

import androidx.annotation.Nullable;

import com.wk.chart.interfaces.DrawingOutlineProvider;

/** 同步查询时复用描边转换及裁剪缓冲，不能传入正在绘制的批量路径。 */
public final class PathGeometry {
    private final Path outline = new Path();
    private final Path clip = new Path();
    private final RectF bounds = new RectF();
    private Paint hairlinePaint;
    private boolean visiting;

    public boolean isVisiting() {
        return visiting;
    }

    public boolean visit(Path path, @Nullable Paint paint, @Nullable RectF viewport, @Nullable RectF area,
                         DrawingOutlineProvider.Visitor visitor) {
        if ((area != null && area.isEmpty()) || (viewport != null && viewport.isEmpty())) return true;
        if (paint != null && paint.getStyle() != Paint.Style.FILL) {
            if (!paint.getFillPath(path, outline)) {
                // Canvas 仍会绘制零宽描边，按一个屏幕像素报告范围。
                if (paint.getStrokeWidth() != 0f) return true;
                if (hairlinePaint == null) hairlinePaint = new Paint();
                hairlinePaint.set(paint);
                hairlinePaint.setStrokeWidth(1f);
                if (!hairlinePaint.getFillPath(path, outline)) return true;
            }
            path = outline;
        }
        path.computeBounds(bounds, true);
        if (bounds.isEmpty() || (viewport != null && !RectF.intersects(viewport, bounds))
                || (area != null && !RectF.intersects(area, bounds))) return true;
        if (viewport != null && !viewport.contains(bounds)) {
            clip.rewind();
            clip.addRect(viewport, Path.Direction.CW);
            if (!path.op(clip, Path.Op.INTERSECT)) return true;
            path.computeBounds(bounds, true);
            if (bounds.isEmpty() || (area != null && !RectF.intersects(area, bounds))) return true;
        }
        visiting = true;
        try {
            return visitor.onPath(bounds.left, bounds.top, bounds.right, bounds.bottom, path);
        } finally {
            visiting = false;
        }
    }
}
