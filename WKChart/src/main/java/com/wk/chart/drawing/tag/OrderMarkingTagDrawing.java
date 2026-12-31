package com.wk.chart.drawing.tag;

import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.TextPaint;

import androidx.annotation.Nullable;

import com.wk.chart.compat.Utils;
import com.wk.chart.compat.attribute.CandleAttribute;
import com.wk.chart.drawing.base.PathGeometry;
import com.wk.chart.drawing.base.TagDrawing;
import com.wk.chart.entry.CandleEntry;
import com.wk.chart.enumeration.OrderMarkingTagType;
import com.wk.chart.enumeration.TagType;
import com.wk.chart.interfaces.DrawingOutlineProvider;
import com.wk.chart.module.TagModule;
import com.wk.chart.render.CandleRender;

import java.util.Arrays;

/**
 * <p>订单标记标签绘制组件</p>
 */

public class OrderMarkingTagDrawing extends TagDrawing<CandleRender> implements DrawingOutlineProvider, DrawingOutlineProvider.PolygonVisitor {
    // 当前图表的订单标签样式和间距配置。
    private CandleAttribute attribute;
    // 买入标签的主体和连接点画笔。
    private final Paint buyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    // 卖出标签的主体和连接点画笔。
    private final Paint sellPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    // 买入标签的虚线画笔。
    private final Paint buyLinePaint = new Paint();
    // 卖出标签的虚线画笔。
    private final Paint sellLinePaint = new Paint();
    // 订单标记标签文字画笔
    private final TextPaint orderMarkingTagTextPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    // BUY订单标记标签绘制路径
    private final Path orderMarkingTagPathB = new Path();
    // SELL订单标记标签绘制路径
    private final Path orderMarkingTagPathS = new Path();
    // BUY订单标记标签连接线绘制路径
    private final Path orderMarkingTagLinePathB = new Path();
    // SELL订单标记标签连接线绘制路径
    private final Path orderMarkingTagLinePathS = new Path();
    // 当前标签的主体矩形，不含尖角、连接线和连接点。
    private final RectF markerRect = new RectF();
    // 初始化时测量的标签字形边界，用于计算尺寸和基线。
    private final Rect textRect = new Rect();
    // 当前数据在画布上的锚点，依次为 [中心 X，卖出高点或买入低点 Y]。
    private final float[] pointBuffer = new float[2];
    // 本轮已摆放标签的主体顶边，按数据下标递增；首次摆放前没有容量。
    private float[] occupiedTops = new float[0];
    // 已摆放标签是否位于锚点上方，与 occupiedTops 一一对应。
    private boolean[] occupiedAbove = new boolean[0];
    // 已摆放标签对应的行情下标，查询轮廓时用来重算锚点。
    private int[] occupiedIndices = new int[0];
    // pointRectHalfWidth：主体半宽；pointRectHeight：主体高度。
    // totalRectHeight：主体与尖角合计高度；jointSize：计算连线起点时使用的连接点尺寸。
    // textY：文字的垂直留白；triangleHeight：尖角高度。
    private float pointRectHalfWidth, pointRectHeight, totalRectHeight, jointSize, textY, triangleHeight;
    // 主体圆角半径，为尖角底边留出空间。
    private float cornerRadius;
    // 本轮成功摆放的标签数，也是下一次追加的位置。
    private int position;
    // 本轮避让仍需检查的最左标签下标，随摆放向右单向推进。
    private int firstNearby;
    // 每个标签交错保存文字中心 X 和基线 Y；首次扩容前复用同一空坐标数组。
    private float[] textPointBuffer = occupiedTops;
    // 本帧摆放和轮廓查询是否使用收盘价。
    private boolean useClosePrice;
    // 最近完成摆放的帧号，避免一帧重复摆放或查询到旧结果。
    private long placementFrame = -1;
    // 按配置顺序查询的避让来源，未配置时为空。
    private DrawingOutlineProvider[] obstacles;
    // 只查询主体矩形的几何入口，首次使用时创建。
    private DrawingOutlineProvider bodyGeometry;
    // 完整轮廓查询使用的描边与裁剪缓冲，首次查询时创建。
    private PathGeometry geometry;
    // queryBody：单个标签的主体和连接点路径；queryLine：同一标签的连接线路径。
    private Path queryBody, queryLine;
    // 查询单个标签时测量字形边界的临时矩形。
    private Rect queryText;

    // 当前标签的避让窗口，先按标签宽度限定，再按剩余可摆放范围收窄。
    private final RectF avoidanceArea = new RectF();
    // 获取原始轮廓或错切后轮廓边界时复用的矩形。
    private final RectF contourBounds = new RectF();
    // 裁剪障碍路径时使用的竖直条带。
    private final Path strip = new Path();
    // 障碍路径与裁剪条带的交集。
    private final Path intersection = new Path();
    // 从包含多个子轮廓的路径中提取单个轮廓时使用的缓冲。
    private final Path contour = new Path();
    // 枚举障碍路径的子轮廓。
    private final PathMeasure measure = new PathMeasure();
    // 保存错切后的临时轮廓，保留原路径给后续查询使用。
    private final Path transformed = new Path();
    // 沿 Y 方向错切的矩阵，用于求尖角斜边与障碍的间距。
    private final Matrix skew = new Matrix();
    // 标签主体顶边可落入的区间，按 [起点，终点] 成对保存。
    private float[] free = new float[8];
    // 当前方向的有效区间数据末尾。
    private int freeEnd;
    // 当前避让的方向：卖出在上，买入在下。
    private boolean above;
    // avoidanceMargin：最小净距；tipRadius：尖角半宽；tipSlope：尖角深度随横向距离减小的速率。
    private float avoidanceMargin, tipRadius, tipSlope;
    /** 创建订单标记类型的 Drawing。 */
    public OrderMarkingTagDrawing() {
        super(TagType.ORDER_MARKING);
    }

    /** 初始化画笔及标签尺寸。 */
    @Override
    public void onInit(CandleRender render, TagModule module) {
        super.onInit(render, module);
        placementFrame = -1;
        attribute = render.getAttribute();
        buyPaint.setColor(attribute.increasingColor);
        sellPaint.setColor(attribute.decreasingColor);
        DashPathEffect dash = new DashPathEffect(new float[]{attribute.markerPointLineWidth,
                attribute.markerPointLineWidth}, 0);
        initLinePaint(buyLinePaint, attribute.increasingColor, dash);
        initLinePaint(sellLinePaint, attribute.decreasingColor, dash);

        orderMarkingTagTextPaint.setStyle(Paint.Style.FILL);
        orderMarkingTagTextPaint.setColor(attribute.markerPointTextColor);
        orderMarkingTagTextPaint.setTextSize(attribute.markerPointTextSize);
        orderMarkingTagTextPaint.setTextAlign(Paint.Align.CENTER);
        orderMarkingTagTextPaint.setTypeface(Typeface.DEFAULT_BOLD);

        Utils.measureTextArea(orderMarkingTagTextPaint, textRect, "S");
        pointRectHalfWidth = (int) (textRect.width() + attribute.markerPointTextMarginHorizontal * 2) >> 1;
        pointRectHeight = textRect.height() + attribute.markerPointTextMarginVertical * 2;
        jointSize = (int) attribute.markerPointJointRadius << 1;
        textY = (pointRectHeight - textRect.height()) / 2;
        triangleHeight = jointSize - jointSize / 3;
        totalRectHeight = pointRectHeight + triangleHeight;
        tipRadius = Math.min(pointRectHalfWidth, attribute.markerPointJointRadius);
        cornerRadius = Math.clamp(attribute.markerPointCornerRadius, 0f, pointRectHalfWidth - tipRadius);
        tipSlope = tipRadius > 0f ? triangleHeight / tipRadius : 0f;
    }

    /** 使用当前配置的线宽初始化指定颜色的虚线画笔。 */
    private void initLinePaint(Paint paint, int color, DashPathEffect dash) {
        paint.setStyle(Paint.Style.FILL_AND_STROKE);
        paint.setStrokeWidth(attribute.markerPointLineWidth);
        paint.setPathEffect(dash);
        paint.setColor(color);
    }

    /** 在本帧逐项计算阶段准备指定数据范围内的订单标签。 */
    @Override
    public void computeEntries(int begin, int end, float[] extremum) {
        preparePlacement(begin, end);
    }

    /** 按传入顺序设置避让来源；无参时清空，显式传入 null 数组时保留原设置。 */
    public void setObstacles(@Nullable DrawingOutlineProvider... sources) {
        if (sources == null) return;
        obstacles = sources.length == 0 ? null : sources.clone();
        if (render != null) render.invalidateFrameGeometry();
    }

    /** 每帧最多摆放一次，在 [begin, end) 内按数据顺序填充批量绘制路径和坐标。 */
    @Override
    public void preparePlacement(int begin, int end) {
        if (placementFrame == render.getFrameId()) return;
        if (position != 0) {
            position = 0;
            orderMarkingTagPathB.rewind();
            orderMarkingTagPathS.rewind();
            orderMarkingTagLinePathB.rewind();
            orderMarkingTagLinePathS.rewind();
        }
        int type = chartModule.getPrimaryIndexType();
        if (!Utils.isPriceIndex(type)) return;
        useClosePrice = Utils.usesClosePrice(type);
        firstNearby = 0;
        for (int i = begin; i < end; i++) place(i);
        placementFrame = render.getFrameId();
    }

    /** 仅查询文字主体矩形。需要避让完整标签时，直接使用此 Drawing 的 visitGeometry。 */
    public DrawingOutlineProvider getOccupancyGeometry() {
        if (bodyGeometry == null) bodyGeometry = this::visitOccupancy;
        return bodyGeometry;
    }

    /** 当前帧无可用摆放结果，或查询区域不与视口相交时，返回 true。 */
    private boolean skipGeometry(@Nullable RectF area) {
        return !hasGeometryInputs() || placementFrame != render.getFrameId() || position == 0
                || (area != null && (area.isEmpty() || !RectF.intersects(viewRect, area)));
    }

    /** 按标签横坐标二分查找第一个可能与查询区域相交的标签；pad 用于补足描边等外延。 */
    private int findFirst(@Nullable RectF area, float pad) {
        if (area == null) return 0;
        int from = 0, to = position;
        while (from < to) {
            int mid = (from + to) >>> 1;
            if (textPointBuffer[mid << 1] + pointRectHalfWidth + pad <= area.left) from = mid + 1;
            else to = mid;
        }
        return from;
    }

    /** 访问查询范围内的主体矩形；访问者要求停止时返回 false。 */
    private boolean visitOccupancy(@Nullable RectF area, Visitor visitor) {
        if (skipGeometry(area)) return true;
        for (int i = findFirst(area, 0f); i < position; i++) {
            float x = textPointBuffer[i << 1], top = occupiedTops[i];
            if (area != null && x - pointRectHalfWidth >= area.right) break;
            if (!DrawingOutlineProvider.visitClippedRect(area, visitor, viewRect,
                    x - pointRectHalfWidth, top, x + pointRectHalfWidth, top + pointRectHeight)) return false;
        }
        return true;
    }

    /** 依次访问标签主体、连接点、连接线和文字轮廓；访问者要求停止时返回 false。 */
    @Override
    public boolean visitGeometry(@Nullable RectF area, Visitor visitor) {
        if (skipGeometry(area)) return true;
        if (geometry == null) {
            geometry = new PathGeometry();
            queryBody = new Path();
            queryLine = new Path();
            queryText = new Rect();
        }
        float pad = Math.max(attribute.markerPointJointRadius, attribute.markerPointLineWidth) + 1f;
        for (int i = findFirst(area, pad); i < position; i++) {
            float x = textPointBuffer[i << 1], top = occupiedTops[i];
            if (area != null && x - pointRectHalfWidth - pad >= area.right) break;
            int index = occupiedIndices[i];
            CandleEntry entry = render.getAdapter().getItem(index);
            boolean sell = occupiedAbove[i];
            if (entry == null || mapAnchor(entry, index, sell)) continue;
            markerRect.set(x - pointRectHalfWidth, top, x + pointRectHalfWidth, top + pointRectHeight);
            queryBody.rewind();
            queryLine.rewind();
            appendPaths(queryBody, queryLine, sell);
            int textIndex = i << 1;
            if (!geometry.visit(queryBody, sell ? sellPaint : buyPaint, viewRect, area, visitor)
                    || !geometry.visit(queryLine, sell ? sellLinePaint : buyLinePaint, viewRect, area, visitor)
                    || !DrawingOutlineProvider.visitText(area, visitor, viewRect, orderMarkingTagTextPaint,
                    sell ? "S" : "B", x, textPointBuffer[textIndex + 1], queryText)) return false;
        }
        return true;
    }

    /** 按相同的标签容量扩展摆放和绘制缓冲，并保留本轮已写入的数据。 */
    private void grow() {
        int capacity = Math.max(8, occupiedTops.length << 1);
        occupiedTops = Arrays.copyOf(occupiedTops, capacity);
        occupiedIndices = Arrays.copyOf(occupiedIndices, capacity);
        occupiedAbove = Arrays.copyOf(occupiedAbove, capacity);
        textPointBuffer = Arrays.copyOf(textPointBuffer, capacity << 1);
    }

    /** 读取指定行情的买卖标记，找到位置后加入相应的批量绘制路径。 */
    private void place(int current) {
        CandleEntry entry = render.getAdapter().getItem(current);
        if (entry == null) return;
        int type = entry.getMarkerPointType();
        if (type != OrderMarkingTagType.BUY && type != OrderMarkingTagType.SELL) return;
        above = type == OrderMarkingTagType.SELL;
        if (mapAnchor(entry, current, above) || !calculatePosition()) return;
        if (position == occupiedTops.length) grow();
        occupiedTops[position] = markerRect.top;
        occupiedIndices[position] = current;
        occupiedAbove[position] = above;
        int index = position++ << 1;
        textPointBuffer[index] = pointBuffer[0];
        textPointBuffer[index + 1] = above ? appendPaths(orderMarkingTagPathS, orderMarkingTagLinePathS, true)
                : appendPaths(orderMarkingTagPathB, orderMarkingTagLinePathB, false);
    }

    /** 在视口内提交已准备好的批量路径和文字坐标。 */
    @Override
    public void onDraw(Canvas canvas, int begin, int end, float[] extremum) {
        if (position == 0) {
            return;
        }
        canvas.drawPath(orderMarkingTagPathB, buyPaint);
        canvas.drawPath(orderMarkingTagPathS, sellPaint);
        canvas.drawPath(orderMarkingTagLinePathB, buyLinePaint);
        canvas.drawPath(orderMarkingTagLinePathS, sellLinePaint);

        for (int i = 0; i < position; i++) {
            int index = i << 1;
            canvas.drawText(occupiedAbove[i] ? "S" : "B", textPointBuffer[index], textPointBuffer[index + 1], orderMarkingTagTextPaint);
        }
    }

    /** 卖出取最高价，买入取最低价；按收盘价绘制的图表共用收盘价。 */
    private boolean mapAnchor(CandleEntry entry, int index, boolean sell) {
        if (useClosePrice) {
            var close = entry.findCloseValue();
            if (close == null) return true;
            pointBuffer[1] = (float) close.value;
        } else {
            var values = entry.getOhlcValues();
            if (values == null) return true;
            pointBuffer[1] = (float) values[sell ? 1 : 2].value;
        }
        pointBuffer[0] = index + 0.5f;
        render.mapPoints(chartModule.getMatrix(), pointBuffer);
        return false;
    }

    /** 只在订单指定的一侧扣除相邻标签和障碍，选择离锚点最近的可用区间。 */
    private boolean calculatePosition() {
        float offset = attribute.markerPointJointMargin + jointSize;
        float edge = above ? Math.min(viewRect.bottom, pointBuffer[1] - offset)
                : Math.max(viewRect.top, pointBuffer[1] + offset);
        free[0] = above ? viewRect.top : edge + triangleHeight;
        free[1] = above ? edge - totalRectHeight : viewRect.bottom - pointRectHeight;
        if (!(free[0] <= free[1])) return false;
        freeEnd = 2;
        avoidanceMargin = attribute.markerPointMinMargin;
        markerRect.left = pointBuffer[0] - pointRectHalfWidth;
        markerRect.right = pointBuffer[0] + pointRectHalfWidth;
        avoidanceArea.left = markerRect.left - avoidanceMargin;
        avoidanceArea.right = markerRect.right + avoidanceMargin;
        // 已离开左边界的占位不会再进入后续标签的查询范围。
        while (firstNearby < position
                && textPointBuffer[firstNearby << 1] + pointRectHalfWidth <= avoidanceArea.left) firstNearby++;
        for (int i = position - 1; i >= firstNearby; i--) {
            float distance = pointBuffer[0] - textPointBuffer[i << 1] - avoidanceMargin;
            float tip = tipDepth(distance - pointRectHalfWidth);
            float top = occupiedTops[i] - pointRectHeight - avoidanceMargin;
            float bottom = occupiedTops[i] + pointRectHeight + avoidanceMargin;
            if (above == occupiedAbove[i]) {
                subtract(top - tip, bottom + tip);
            } else {
                // 两个相向的尖角只会影响同一条边。
                float bothTips = Math.max(tip, 2f * triangleHeight - Math.max(0f, distance) * tipSlope);
                if (above) subtract(top - bothTips, bottom);
                else subtract(top, bottom + bothTips);
            }
            if (freeEnd == 0) return false;
        }
        if (obstacles != null) {
            avoidanceArea.top = Math.max(viewRect.top, free[0] - (above ? 0f : triangleHeight) - avoidanceMargin);
            avoidanceArea.bottom = Math.min(viewRect.bottom, free[freeEnd - 1]
                    + (above ? totalRectHeight : pointRectHeight) + avoidanceMargin);
            for (DrawingOutlineProvider source : obstacles) {
                if (source != null && !source.visitGeometry(avoidanceArea, this)) return false;
            }
        }
        int i = above ? freeEnd - 2 : 0;
        float target = above ? edge - totalRectHeight - attribute.markerPointLineDefaultLength
                : edge + triangleHeight + attribute.markerPointLineDefaultLength;
        markerRect.top = Math.clamp(target, free[i], free[i + 1]);
        markerRect.bottom = markerRect.top + pointRectHeight;
        return true;
    }

    /** 按当前矩形和锚点追加主体、连接点及连线，返回文字基线 Y。 */
    private float appendPaths(Path body, Path line, boolean above) {
        float x = pointBuffer[0];
        float direction = above ? -1f : 1f;
        float anchor = pointBuffer[1] + direction * attribute.markerPointJointMargin;
        float base = above ? markerRect.bottom : markerRect.top;
        float tip = base - direction * triangleHeight;
        float jointRadius = attribute.markerPointJointRadius;
        body.addCircle(x, anchor + direction * jointRadius, jointRadius, Path.Direction.CW);
        line.moveTo(x, anchor + direction * jointSize);
        line.lineTo(x, tip);
        body.addRoundRect(markerRect, cornerRadius, cornerRadius, Path.Direction.CW);
        body.moveTo(x, tip);
        body.lineTo(x + direction * tipRadius, base);
        body.lineTo(x - direction * tipRadius, base);
        body.close();
        return above ? base - textY : base + textRect.height() + textY;
    }

    /** 计算距尖端指定横向距离处的尖角深度，超出尖角范围时为零。 */
    private float tipDepth(float distance) {
        return Math.max(0f, triangleHeight - Math.max(0f, distance) * tipSlope);
    }

    /** 扣除矩形障碍和尖角所需间距；没有剩余候选位置时返回 false。 */
    @Override
    public final boolean onRect(float left, float top, float right, float bottom) {
        if (!(left < right && top < bottom) || left >= avoidanceArea.right || right <= avoidanceArea.left) return true;
        float x = pointBuffer[0];
        float tip = tipDepth(Math.max(left - x, x - right) - avoidanceMargin);
        top -= pointRectHeight + avoidanceMargin;
        bottom += avoidanceMargin;
        if (above) subtract(top - tip, bottom);
        else subtract(top, bottom + tip);
        return freeEnd != 0;
    }

    /** 删除开区间 (top, bottom)，边界恰好满足最小间距时仍可摆放。 */
    private void subtract(float top, float bottom) {
        for (int i = 0; i < freeEnd; ) {
            float start = free[i], stop = free[i + 1];
            if (bottom <= start) break;
            if (top >= stop) {
                i += 2;
                continue;
            }
            if (top >= start) {
                free[i + 1] = top;
                if (bottom <= stop) {
                    if (freeEnd == free.length) free = Arrays.copyOf(free, free.length << 1);
                    System.arraycopy(free, i + 2, free, i + 4, freeEnd - i - 2);
                    free[i + 2] = bottom;
                    free[i + 3] = stop;
                    freeEnd += 2;
                    break;
                }
                i += 2;
            } else if (bottom <= stop) {
                free[i] = bottom;
                break;
            } else {
                freeEnd -= 2;
                if (i < freeEnd) System.arraycopy(free, i + 2, free, i, freeEnd - i);
            }
        }
    }

    /** 根据凸多边形的顶点和边求避让极值；没有剩余候选位置时返回 false。 */
    @Override
    public final boolean onPolygon(float[] xy, int length, float left, float top, float right, float bottom) {
        if (missesFreeRanges(left, top, right, bottom)) return true;
        float center = pointBuffer[0], l = center - avoidanceMargin, r = center + avoidanceMargin;
        float min = Float.POSITIVE_INFINITY, max = Float.NEGATIVE_INFINITY;
        float x = xy[length - 2], y = xy[length - 1];
        for (int i = 0; i < length; i += 2) {
            float nextX = xy[i], nextY = xy[i + 1];
            float tip = tipDepth(Math.abs(nextX - center) - avoidanceMargin);
            min = Math.min(min, above ? nextY - tip : nextY);
            max = Math.max(max, above ? nextY : nextY + tip);
            float from = Math.min(x, nextX), to = Math.max(x, nextX);
            // 在线性边上，只有尖角深度达到最大值的两个折点可能产生额外极值。
            if (from < l && l < to) {
                float at = y + (nextY - y) * ((l - x) / (nextX - x));
                if (above) min = Math.min(min, at - triangleHeight);
                else max = Math.max(max, at + triangleHeight);
            }
            if (from < r && r < to) {
                float at = y + (nextY - y) * ((r - x) / (nextX - x));
                if (above) min = Math.min(min, at - triangleHeight);
                else max = Math.max(max, at + triangleHeight);
            }
            x = nextX;
            y = nextY;
        }
        subtract(min - pointRectHeight - avoidanceMargin, max + avoidanceMargin);
        return freeEnd != 0;
    }

    /** 按主体全宽和尖角各段投影路径障碍；没有剩余候选位置时返回 false。 */
    @Override
    public final boolean onPath(float left, float top, float right, float bottom, Path path) {
        if (missesFreeRanges(left, top, right, bottom)) return true;
        if (path.isRect(contourBounds)) return onRect(left, top, right, bottom);
        // 主体使用全宽；尖角只处理覆盖到的两段斜边和中间的间距带。
        if (!project(path, left, right, avoidanceArea.left, avoidanceArea.right, 0f, 0f)
                || missesFreeRanges(left, top, right, bottom)) return freeEnd != 0;
        float x = pointBuffer[0], l = x - avoidanceMargin, r = x + avoidanceMargin;
        return project(path, left, right, l - tipRadius, l, tipSlope, l - tipRadius)
                && project(path, left, right, l, r, 0f, triangleHeight)
                && project(path, left, right, r, r + tipRadius, -tipSlope, r + tipRadius);
    }

    /** 障碍外框碰不到当前候选区间时返回 true。 */
    private boolean missesFreeRanges(float left, float top, float right, float bottom) {
        if (left >= avoidanceArea.right || right <= avoidanceArea.left) return true;
        float x = pointBuffer[0];
        float tip = tipDepth(Math.max(left - x, x - right) - avoidanceMargin);
        return top - pointRectHeight - (above ? tip : 0f) - avoidanceMargin >= free[freeEnd - 1]
                || bottom + (above ? 0f : tip) + avoidanceMargin <= free[0];
    }

    /** 裁出指定横向条带并逐子轮廓扣除阻挡区间；没有剩余候选位置时返回 false。 */
    private boolean project(Path path, float left, float right, float l, float r, float slope, float offset) {
        if (l >= r || left >= r || right <= l) return true;
        if (left < l || right > r) {
            strip.rewind();
            strip.addRect(l, avoidanceArea.top, r, avoidanceArea.bottom, Path.Direction.CW);
            if (!intersection.op(path, strip, Path.Op.INTERSECT) || intersection.isEmpty()) return true;
            path = intersection;
        }
        measure.setPath(path, false);
        if (!measure.nextContour()) return subtractContour(path, slope, offset);
        measure.setPath(path, false);
        do {
            contour.rewind();
            if (measure.getSegment(0, measure.getLength(), contour, true)
                    && !subtractContour(contour, slope, offset)) return false;
        } while (measure.nextContour());
        return true;
    }

    /** 利用单个轮廓的纵向极值扣除阻挡区间；斜边段先错切轮廓再取极值。 */
    private boolean subtractContour(Path path, float slope, float offset) {
        path.computeBounds(contourBounds, true);
        if (contourBounds.isEmpty()) return true;
        float top = contourBounds.top - pointRectHeight - avoidanceMargin;
        float bottom = contourBounds.bottom + avoidanceMargin;
        if (above) {
            float limit = slope == 0f ? top - offset
                    : skewBounds(path, -slope, offset).top - pointRectHeight - avoidanceMargin;
            subtract(limit, bottom);
        } else {
            float limit = slope == 0f ? bottom + offset : skewBounds(path, slope, offset).bottom + avoidanceMargin;
            subtract(top, limit);
        }
        return freeEnd != 0;
    }

    /** 计算以指定 X 为基准沿 Y 错切后的外框，返回可复用的临时矩形。 */
    private RectF skewBounds(Path path, float slope, float pivot) {
        skew.setSkew(0f, slope, pivot, 0f);
        path.transform(skew, transformed);
        transformed.computeBounds(contourBounds, true);
        return contourBounds;
    }
}
