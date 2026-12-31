package com.wk.chart.drawing.base;

import android.graphics.RectF;

import com.wk.chart.interfaces.DrawingOutlineProvider.PolygonVisitor;

/** 连续折线的凸轮廓组成：填充梯形、描边四边形及外侧斜接。 */
public final class PolygonGeometry {
    private final float[] points = new float[8];
    private final float[] clipA = new float[24];
    private final float[] clipB = new float[24];
    private boolean visiting;

    public boolean isVisiting() {
        return visiting;
    }

    /** 回折或越过填充基线的路径仍由通用 Path 计算填充规则。 */
    public static boolean isForwardBand(float[] xy, int length, float baseline) {
        if (!Float.isFinite(xy[0]) || !(xy[1] <= baseline) || !Float.isFinite(xy[1])) return false;
        for (int i = 2; i < length; i += 2) {
            if (!(xy[i] >= xy[i - 2] && xy[i + 1] <= baseline)
                    || !Float.isFinite(xy[i]) || !Float.isFinite(xy[i + 1])) return false;
        }
        return true;
    }

    public boolean visitBand(float[] xy, int length, float baseline, float halfStroke, float miterLimit,
                             RectF viewport, RectF area, PolygonVisitor visitor) {
        float left = Math.max(viewport.left, area.left), right = Math.min(viewport.right, area.right);
        float top = Math.max(viewport.top, area.top), bottom = Math.min(viewport.bottom, area.bottom);
        if (!(left < right && top < bottom)) return true;
        float miterRatio = 2f / (miterLimit * miterLimit);
        float x = xy[0], y = xy[1], nx = 0f, ny = 0f;
        visiting = true;
        try {
            for (int i = 2; i < length; i += 2) {
                float nextX = xy[i], nextY = xy[i + 1];
                float dx = nextX - x, dy = nextY - y;
                if (dx == 0f && dy == 0f) continue;
                if (halfStroke > 0f) {
                    float scale = halfStroke / (float) Math.sqrt(dx * dx + dy * dy);
                    float ux = -dy * scale, uy = dx * scale;
                    float cross = nx * uy - ny * ux;
                    if (cross != 0f) {
                        // 线段主体已覆盖内角，只补外角；超过 miter limit 时为斜角。
                        float side = cross > 0f ? -1f : 1f;
                        float dot = (nx * ux + ny * uy) / (halfStroke * halfStroke);
                        float ratio = 1f + dot;
                        float factor = side / ratio;
                        float ax = x + side * nx, ay = y + side * ny;
                        float bx = x + side * ux, by = y + side * uy;
                        int count;
                        if (ratio >= miterRatio) {
                            set(x, y, ax, ay, x + (nx + ux) * factor, y + (ny + uy) * factor, bx, by);
                            count = 8;
                        } else {
                            set(x, y, ax, ay, bx, by, bx, by);
                            count = 6;
                        }
                        if (!visit(count, left, top, right, bottom, visitor)) return false;
                    }
                    set(x + ux, y + uy, x - ux, y - uy,
                            nextX - ux, nextY - uy, nextX + ux, nextY + uy);
                    if (!visit(8, left, top, right, bottom, visitor)) return false;
                    nx = ux;
                    ny = uy;
                }
                float start = Math.max(x, left), end = Math.min(nextX, right);
                if (start < end && Math.min(y, nextY) < baseline && baseline > top) {
                    // 填充梯形两侧竖直，横向裁剪只需推导上边的两个端点。
                    float startY = start == x ? y : y + dy * ((start - x) / dx);
                    float endY = end == nextX ? nextY : y + dy * ((end - x) / dx);
                    float bandTop = Math.min(startY, endY);
                    if (bandTop < Math.min(baseline, bottom)) {
                        set(start, startY, end, endY, end, baseline, start, baseline);
                        if (!visitVertical(points, 8, start, bandTop, end, baseline, top, bottom, visitor)) return false;
                    }
                }
                x = nextX;
                y = nextY;
            }
            return true;
        } finally {
            visiting = false;
        }
    }

    private void set(float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3) {
        points[0] = x0;
        points[1] = y0;
        points[2] = x1;
        points[3] = y1;
        points[4] = x2;
        points[5] = y2;
        points[6] = x3;
        points[7] = y3;
    }

    private boolean visit(int length, float left, float top, float right, float bottom, PolygonVisitor visitor) {
        float l = points[0], r = l, t = points[1], b = t;
        for (int i = 2; i < length; i += 2) {
            l = Math.min(l, points[i]);
            r = Math.max(r, points[i]);
            t = Math.min(t, points[i + 1]);
            b = Math.max(b, points[i + 1]);
        }
        if (!(l < right && r > left && t < bottom && b > top && l < r && t < b)) return true;
        float[] xy = points;
        if (l < left) {
            length = clip(xy, length, clipA, 0, left, true);
            xy = clipA;
        }
        if (r > right && length != 0) {
            float[] target = xy == clipA ? clipB : clipA;
            length = clip(xy, length, target, 0, right, false);
            xy = target;
        }
        return visitVertical(xy, length, Math.max(l, left), t, Math.min(r, right), b, top, bottom, visitor);
    }

    private boolean visitVertical(float[] xy, int length, float left, float top, float right, float bottom,
                                  float clipTop, float clipBottom, PolygonVisitor visitor) {
        if (top < clipTop && length != 0) {
            float[] target = xy == clipA ? clipB : clipA;
            length = clip(xy, length, target, 1, clipTop, true);
            xy = target;
        }
        if (bottom > clipBottom && length != 0) {
            float[] target = xy == clipA ? clipB : clipA;
            length = clip(xy, length, target, 1, clipBottom, false);
            xy = target;
        }
        return length < 6 || visitor.onPolygon(xy, length, left, Math.max(top, clipTop),
                right, Math.min(bottom, clipBottom));
    }

    private static int clip(float[] xy, int length, float[] out, int axis, float edge, boolean lower) {
        int size = 0, other = 1 - axis;
        float a = xy[length - 2 + axis], b = xy[length - 2 + other];
        boolean inside = lower ? a >= edge : a <= edge;
        for (int i = 0; i < length; i += 2) {
            float nextA = xy[i + axis], nextB = xy[i + other];
            boolean nextInside = lower ? nextA >= edge : nextA <= edge;
            if (inside != nextInside && a != edge && nextA != edge) {
                out[size + axis] = edge;
                out[size + other] = b + (nextB - b) * ((edge - a) / (nextA - a));
                size += 2;
            }
            if (nextInside) {
                out[size++] = xy[i];
                out[size++] = xy[i + 1];
            }
            inside = nextInside;
            a = nextA;
            b = nextB;
        }
        return size;
    }
}
