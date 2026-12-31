package com.wk.demo;

import android.app.Instrumentation;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import com.wk.chart.handler.InteractiveHandler;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import com.wk.chart.adapter.CandleAdapter;
import com.wk.chart.animator.ChartAnimator;
import java.util.List;
import com.wk.chart.compat.Utils;
import com.wk.chart.drawing.base.IndexDrawing;
import com.wk.chart.compat.attribute.CandleAttribute;
import com.wk.chart.drawing.timeLine.TimeLineDrawing;
import com.wk.chart.drawing.tag.ExtremumTagDrawing;
import com.wk.chart.interfaces.IndexedOutlineProvider;
import com.wk.chart.interfaces.DrawingOutlineProvider;
import com.wk.chart.render.CandleRender;
import com.wk.chart.ChartLayout;
import com.wk.chart.ChartView;
import com.wk.chart.adapter.DepthAdapter;
import com.wk.chart.compat.attribute.DepthAttribute;
import com.wk.chart.drawing.*;
import com.wk.chart.drawing.candle.CandleSelectorDrawing;
import com.wk.chart.drawing.child.*;
import com.wk.chart.drawing.depth.*;
import com.wk.chart.drawing.timeLine.BreathingLampDrawing;
import com.wk.chart.entry.DepthEntry;
import com.wk.chart.entry.IndexEntry;
import com.wk.chart.enumeration.*;
import com.wk.chart.module.*;
import com.wk.chart.render.DepthRender;
import java.util.Collections;
import java.util.Objects;
import java.util.Date;
import android.graphics.Paint;
import com.wk.chart.drawing.candle.AreaDrawing;
import com.wk.chart.drawing.candle.CandleDrawing;
import com.wk.chart.drawing.candle.OHLCDrawing;
import com.wk.chart.drawing.tag.OrderMarkingTagDrawing;
import com.wk.chart.entry.CandleEntry;
import com.wk.chart.entry.ValueEntry;

public class GeometryProbe extends Instrumentation {
    private boolean benchmark;

    @Override public void onCreate(Bundle args) {
        super.onCreate(args);
        benchmark = args != null && "true".equals(args.getString("benchmark"));
        start();
    }
    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            java.util.concurrent.atomic.AtomicReference<Throwable> error = new java.util.concurrent.atomic.AtomicReference<>();
            runOnMainSync(() -> {
                try {
                verify(getTargetContext());
                verifyMain(getTargetContext(), benchmark);
                verifyCandleCoverage(getTargetContext());
                verifyZoomAndAnimation(getTargetContext());
                verifyClick(getTargetContext());
                verifyLeftLoad(getTargetContext());
                verifyPlacement(getTargetContext());
                verifyIndexes(getTargetContext());
                verifyDepth(getTargetContext());
                verifyCache(getTargetContext());
                } catch (Throwable failure) { error.set(failure); }
            });
            if (error.get() != null) throw error.get();
            verifyDelayedClick();
            result.putString("stream", "Geometry verified: layout before draw, pixels, independent sources, disable/remove, reorder, early stop, AREA pixels/clipping, TIME_LINE paths, CANDLE/OHLC switching, candle body/stroke/shadow pixel coverage, sparse/dense orders, scroll and removal, indexed geometry, current-frame clicks, explicit placement priority, overlay bounds, rightward Path avoidance, indicators, text and overlays, depth updates, click priority, expanded extremum heat region, detach, clear, reset, delayed taps with selection fallback, and keyed TagModule cache.\n");
            finish(-1, result);
        } catch (Throwable failure) {
            result.putString("stream", android.util.Log.getStackTraceString(failure));
            finish(0, result);
        }
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    private static class Capture implements DrawingOutlineProvider.Visitor {
        final RectF last = new RectF();
        int count;
        boolean more = true;
        @Override public boolean onRect(float l, float t, float r, float b) {
            count++;
            last.set(l, t, r, b);
            return more;
        }
        @Override public boolean onPath(float l, float t, float r, float b, Path p) {
            throw new AssertionError("Expected rectangular coverage");
        }
    }

    private static Capture query(DrawingOutlineProvider source, RectF area) {
        Capture capture = new Capture();
        check(source.visitGeometry(area, capture), "unexpected stop");
        return capture;
    }

    private static void verify(android.content.Context context) {
        CandleAttribute attr = new CandleAttribute(context);
        attr.borderWidth = 4f;
        attr.borderColor = Color.WHITE;
        attr.waterMarkingDrawable = new ColorDrawable(Color.GREEN) { public int getIntrinsicWidth() { return 10; } public int getIntrinsicHeight() { return 5; } };
        attr.waterMarkingWidth = 20;
        attr.waterMarkingHeight = 10;
        attr.waterMarkingPosition = PositionType.CENTER_HORIZONTAL | PositionType.CENTER_VERTICAL;
        RectF viewport = new RectF(0, 0, 100, 100);
        CandleRender render = new CandleRender(attr, viewport);
        render.setAdapter(new CandleAdapter() { @Override public int getCount() { return 1; } });
        MainModule module = new MainModule();
        module.setEnable(true);
        WaterMarkingDrawing watermark = new WaterMarkingDrawing();
        BorderDrawing top = new BorderDrawing(PositionType.TOP);
        BorderDrawing bottom = new BorderDrawing(PositionType.BOTTOM);
        module.addDrawing(watermark);
        module.addDrawing(top);
        module.addDrawing(bottom);
        render.addModule(module);
        check(query(top, null).count == 0, "not laid out yet");
        render.onModuleInit();
        render.onViewInit();
        RectF topBounds = query(top, null).last;
        RectF bottomBounds = query(bottom, null).last;
        RectF markBounds = query(watermark, null).last;
        check(!topBounds.isEmpty() && !bottomBounds.isEmpty() && topBounds.bottom < bottomBounds.top, "distinct sources");
        check(markBounds.width() == 20 && markBounds.height() == 10, "scaled bitmap");
        RectF interior = new RectF(45, 45, 55, 55);
        check(query(top, interior).count == 0 && query(bottom, interior).count == 0, "empty inside border");
        check(query(watermark, interior).count == 1, "watermark intersects area");
        Capture first = new Capture();
        first.more = false;
        check(!top.visitGeometry(topBounds, first) && first.count == 1, "early stop");
        Bitmap bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        watermark.onDraw(canvas, 0, 1, null);
        top.drawOver(canvas);
        bottom.drawOver(canvas);
        for (int y = 0; y < 100; y++) {
            for (int x = 0; x < 100; x++) {
                float px = x + .5f, py = y + .5f;
                int expected = topBounds.contains(px, py) || bottomBounds.contains(px, py) ? Color.WHITE :
                    markBounds.contains(px, py) ? Color.GREEN : Color.TRANSPARENT;
                check(bitmap.getPixel(x, y) == expected, "render vs geometry at " + x + "," + y);
            }
        }
        Collections.swap(module.getDrawingList(), 0, 2);
        check(query(top, null).last.equals(topBounds) && query(watermark, null).last.equals(markBounds), "order independent");
        module.setEnable(false);
        check(query(top, null).count == 0, "disabled module");
        module.setEnable(true);
        module.getDrawingList().removeIf(drawing -> (Object) drawing == top);
        check(query(top, null).count == 0 && query(bottom, null).count == 1, "only removed instance hidden");
        render.resetChartModules();
        check(query(bottom, null).count == 0, "reset modules");
    }

    private static Bitmap frame(CandleRender render, Bitmap bitmap) {
        bitmap.eraseColor(Color.TRANSPARENT);
        render.render(new Canvas(bitmap));
        return bitmap;
    }

    private static void verifyPlacement(android.content.Context context) {
        CandleAttribute attr = new CandleAttribute(context);
        attr.canScroll = false;
        attr.markerPointCornerRadius = 8f;
        attr.increasingColor = Color.BLUE;
        attr.decreasingColor = Color.MAGENTA;
        attr.markerPointJointRadius = 3f;
        RectF viewport = new RectF(0, 0, 360, 400);
        var render = new CandleRender(attr, viewport) {
            /** 主分区和两个标签层的矩阵计算总次数。 */
            int matrixUpdates;

            /** 统计真实矩阵更新，不改变映射。 */
            @Override protected void postMatrixValue(AbsModule<?> module) {
                matrixUpdates++;
                super.postMatrixValue(module);
            }
        };
        CandleEntry[] entries = new CandleEntry[3];
        for (int i = 0; i < entries.length; i++) {
            entries[i] = new CandleEntry("", "", "", "", "", new Date(i * 1000L));
            entries[i].putIndex(IndexType.CANDLE, new ValueEntry(40), new ValueEntry(i == 1 ? 50 : 85),
                    new ValueEntry(i == 1 ? 30 : 5), new ValueEntry(40));
        }
        entries[1].setMarkerPointType(OrderMarkingTagType.SELL);
        render.setAdapter(new CandleAdapter() {
            @Override public int getCount() { return entries.length; }
            @Override public CandleEntry getItem(int i) { return entries[i]; }
        });
        MainModule main = new MainModule();
        main.setEnable(true);
        main.setMainIndexType(IndexType.CANDLE);
        OrderMarkingTagDrawing before = new OrderMarkingTagDrawing();
        OrderMarkingTagDrawing after = new OrderMarkingTagDrawing();
        OrderMarkingTagDrawing misplaced = new OrderMarkingTagDrawing();
        main.addDrawing(misplaced);
        render.addModule(main);
        render.onModuleInit();
        render.onViewInit();
        RectF partition = new RectF(main.getRect());
        int height = render.measureViewHeight();
        var overlay = new TagModule("overlay", main.getViewport());
        overlay.setEnable(true);
        overlay.addAttachTag(TagType.ORDER_MARKING);
        overlay.addDrawing(before);
        render.addModule(overlay);
        var secondOverlay = new TagModule("second-overlay", main.getViewport());
        secondOverlay.setEnable(true);
        secondOverlay.addAttachTag(TagType.ORDER_MARKING);
        secondOverlay.addDrawing(after);
        render.addModule(secondOverlay);
        render.onModuleInit();
        render.onViewInit();
        check(main.getRect().equals(partition) && render.measureViewHeight() == height
                && overlay.getMatrix() == main.getMatrix() && overlay.getRect() == main.getRect(), "overlay consumed space");
        Bitmap image = Bitmap.createBitmap(360, 400, Bitmap.Config.ARGB_8888);
        frame(render, image);
        verifyForeignViewport(context, render, main, image);
        check(!misplaced.isInit() && shapes(misplaced, null).paths == 0, "order tag accepted a non-tag host");
        check(shapes(after, null).paths > 0, "shared viewport did not provide order coordinates");
        overlay.removeAttachTag(TagType.ORDER_MARKING);
        frame(render, image);
        check(query(before.getOccupancyGeometry(), null).last.isEmpty()
                && !query(after.getOccupancyGeometry(), null).last.isEmpty(), "order tag ignored its layer type switch");
        overlay.addAttachTag(TagType.ORDER_MARKING);
        frame(render, image);
        RectF unobstructed = query(before.getOccupancyGeometry(), null).last;
        check(!unobstructed.isEmpty() && unobstructed.equals(query(after.getOccupancyGeometry(), null).last), "unexpected baseline: " + unobstructed + " vs " + query(after.getOccupancyGeometry(), null).last + " in " + render.getBegin() + ".." + render.getEnd());
        // 上下两侧都能放下标签时按买卖方向选位；指定侧被挡时不能翻面。
        float[] anchors = {1.5f, 50f, 1.5f, 30f};
        render.mapPoints(main.getMatrix(), anchors);
        check(unobstructed.bottom < anchors[1], "sell must be above the high");
        check(image.getPixel((int) unobstructed.left + 2, (int) unobstructed.centerY()) == attr.decreasingColor,
                "sell tag ignored candle color");
        check(image.getPixel((int) Math.ceil(unobstructed.left), (int) Math.ceil(unobstructed.top)) == Color.TRANSPARENT,
                "sell tag corner was not rounded");
        after.setObstacles((area, visitor) -> visitor.onRect(partition.left, partition.top, partition.right, anchors[1]));
        frame(render, image);
        check(query(after.getOccupancyGeometry(), null).count == 0, "blocked sell flipped below");
        entries[1].setMarkerPointType(OrderMarkingTagType.BUY);
        frame(render, image);
        RectF buy = query(after.getOccupancyGeometry(), null).last;
        check(buy.top > anchors[3] && shapes(after, null).paths > 0, "buy must be below the low");
        check(image.getPixel((int) buy.left + 2, (int) buy.centerY()) == attr.increasingColor,
                "buy tag ignored candle color");
        check(image.getPixel((int) Math.ceil(buy.left), (int) Math.ceil(buy.top)) == Color.TRANSPARENT,
                "buy tag corner was not rounded");
        after.setObstacles((area, visitor) -> visitor.onRect(partition.left, anchors[3], partition.right, partition.bottom));
        frame(render, image);
        check(query(after.getOccupancyGeometry(), null).count == 0 && shapes(after, null).paths == 0,
                "blocked buy flipped above or leaked its outline");
        after.setObstacles();
        entries[1].setMarkerPointType(OrderMarkingTagType.SELL);
        entries[0].putIndex(IndexType.CANDLE, v(40), v(85), v(5), v(80));
        entries[2].putIndex(IndexType.CANDLE, v(40), v(85), v(5), v(10));
        main.setMainIndexType(IndexType.AREA);
        frame(render, image);
        RectF close = query(after.getOccupancyGeometry(), null).last;
        check(!close.isEmpty() && close.top > unobstructed.top && shapes(after, null).paths > 0,
                "order did not follow the close-price viewport");
        main.setMainIndexType(IndexType.CANDLE);
        entries[1].putIndex(IndexType.CANDLE, v(40));
        frame(render, image);
        check(shapes(after, null).paths == 0 && query(after.getOccupancyGeometry(), null).count == 0,
                "incomplete OHLC reused a previous anchor");
        entries[1].putIndex(IndexType.CANDLE, v(40), v(50), v(30), v(40));
        after.setObstacles(null, after, before, after.getOccupancyGeometry());
        render.setPlacementOrder(before, null, after);
        frame(render, image);
        RectF moved = query(after.getOccupancyGeometry(), null).last;
        check(!moved.isEmpty() && unobstructed.equals(query(before.getOccupancyGeometry(), null).last)
                        && !RectF.intersects(unobstructed, moved),
                "first placed overlay label didn't get priority: " + unobstructed + " vs " + moved);
        after.setObstacles((DrawingOutlineProvider[]) null);
        frame(render, image);
        check(moved.equals(query(after.getOccupancyGeometry(), null).last), "null obstacle array changed placement");
        var tagGroup = render.getModules().remove(ModuleGroup.TAG);
        var mainGroup = render.getModules().remove(ModuleGroup.MAIN);
        render.getModules().put(ModuleGroup.TAG, tagGroup);
        render.getModules().put(ModuleGroup.MAIN, mainGroup);
        frame(render, image);
        check(unobstructed.equals(query(before.getOccupancyGeometry(), null).last)
                && moved.equals(query(after.getOccupancyGeometry(), null).last), "Canvas order changed placement");
        render.setPlacementOrder(after, before);
        frame(render, image);
        check(unobstructed.equals(query(after.getOccupancyGeometry(), null).last), "later label was treated as occupied");
        overlay.setEnable(false);
        render.setPlacementOrder();
        Path path = new Path();
        path.addRect(unobstructed.right - 2, unobstructed.top, unobstructed.right + 100,
                unobstructed.bottom, Path.Direction.CW);
        after.setObstacles((area, visitor) -> visitor.onPath(unobstructed.right - 2, unobstructed.top,
                unobstructed.right + 100, unobstructed.bottom, path));
        frame(render, image);
        check(!RectF.intersects(unobstructed, query(after.getOccupancyGeometry(), null).last), "rightward Path wasn't avoided");
        Path separated = new Path();
        separated.addRect(0, viewport.top, viewport.right, unobstructed.top - 4, Path.Direction.CW);
        separated.addRect(0, unobstructed.bottom + 14, viewport.right, viewport.bottom, Path.Direction.CW);
        after.setObstacles((area, visitor) -> visitor.onPath(0, viewport.top, viewport.right, viewport.bottom, separated));
        frame(render, image);
        RectF inGap = query(after.getOccupancyGeometry(), null).last;
        check(!inGap.isEmpty() && inGap.top >= unobstructed.top - 2
                && inGap.bottom <= unobstructed.bottom + 12, "disconnected outline blocked its empty gap: " + inGap);
        Shapes tagShapes = shapes(after, null);
        check(tagShapes.paths >= 2 && tagShapes.rects == 1, "order lost body, joint, line or text");
        float gapTop = (float) Math.floor(unobstructed.top);
        float gapBottom = gapTop + unobstructed.height() + 4f; // 半径 3 的三角形高 4 px
        float margin = attr.markerPointMinMargin;
        after.setObstacles((area, visitor) ->
                visitor.onRect(0, viewport.top, viewport.right, gapTop - margin)
                && visitor.onRect(0, gapBottom + margin, viewport.right, viewport.bottom));
        frame(render, image);
        RectF exactFit = query(after.getOccupancyGeometry(), null).last;
        check(exactFit.top == gapTop && exactFit.bottom == gapBottom - 4f,
                "order did not fit the exact height, including triangle and clearance: " + exactFit);
        // 影线在标签宽度内，但只经过尖角旁的空白。
        float sideLeft = exactFit.left, sideRight = exactFit.left + 1f;
        float sideTop = exactFit.bottom + margin, sideBottom = gapBottom + 6f;
        Path side = new Path();
        side.moveTo(sideLeft, sideTop);
        side.lineTo(sideLeft, sideBottom);
        side.lineTo(sideRight, sideBottom);
        side.close();
        after.setObstacles((area, visitor) ->
                visitor.onRect(0, viewport.top, viewport.right, gapTop - margin)
                && visitor.onRect(0, gapBottom + margin, viewport.right, viewport.bottom)
                && visitor.onRect(sideLeft, sideTop, sideRight, sideBottom)
                && visitor.onPath(sideLeft, sideTop, sideRight, sideBottom, side));
        frame(render, image);
        check(exactFit.equals(query(after.getOccupancyGeometry(), null).last),
                "an obstacle beside the tip blocked a usable position");
        Path full = new Path();
        full.addRect(viewport, Path.Direction.CW);
        after.setObstacles((area, visitor) -> visitor.onPath(0, viewport.top, viewport.right, viewport.bottom, full),
                (area, visitor) -> {
                    throw new AssertionError("visited another source after the available space was fully blocked");
                });
        frame(render, image);
        check(query(after.getOccupancyGeometry(), null).count == 0, "order was forced into an occupied region");
        check(render.matrixUpdates == render.getFrameId(), "overlay recomputed its owner's matrix");
        main.setEnable(false);
        check(query(after.getOccupancyGeometry(), null).count == 0 && query(before.getOccupancyGeometry(), null).count == 0, "disabled target leaked geometry");
    }

    /** 两张图的帧号相同时，第二张图不能绘制第一张图的分区。 */
    private static void verifyForeignViewport(android.content.Context context, CandleRender first,
                                              MainModule owner, Bitmap image) {
        CandleRender second = new CandleRender(new CandleAttribute(context), new RectF(first.getViewRect()));
        second.setAdapter(first.getAdapter());
        MainModule local = new MainModule();
        local.setEnable(true);
        local.setMainIndexType(IndexType.CANDLE);
        second.addModule(local);
        TagModule foreign = new TagModule("foreign", owner.getViewport());
        foreign.setEnable(true);
        BorderDrawing probe = new BorderDrawing() {
            /** 用画布颜色记录是否进入绘制阶段。 */
            @Override public void drawOver(Canvas canvas) { canvas.drawColor(Color.RED); }
        };
        foreign.addDrawing(probe);
        second.addModule(foreign);
        second.onModuleInit();
        second.onViewInit();
        frame(second, image);
        check(probe.isInit() && first.getFrameId() == second.getFrameId(), "foreign viewport setup");
        check(image.getPixel((int) owner.getRect().centerX(), (int) owner.getRect().centerY()) == Color.TRANSPARENT,
                "foreign viewport rendered on a matching frame number");
    }

    private static void verifyMain(android.content.Context context, boolean benchmark) {
        CandleAttribute attr = new CandleAttribute(context);
        attr.markerPointTextSize = 10f;
        attr.markerPointTextMarginVertical = 2f;
        attr.timeLineColor = Color.WHITE;
        attr.timeLineWidth = 0f;
        attr.shaderBeginColorAlpha = attr.shaderEndColorAlpha = 1f;
        CandleEntry[] entries = new CandleEntry[80];
        for (int i = 0; i < entries.length; i++) {
            int close = 20 + (i * 7 % 23);
            int open = close + (i % 3 - 1) * 2;
            entries[i] = new CandleEntry("", "", "", "", "", new Date(i * 1000L));
            entries[i].putIndex(IndexType.CANDLE, new ValueEntry(open),
                new ValueEntry(Math.max(open, close) + 4), new ValueEntry(Math.min(open, close) - 4),
                new ValueEntry(close));
        }
        int[] reads = {0};
        CandleAdapter adapter = new CandleAdapter() {
            @Override public int getCount() { return entries.length; }
            @Override public CandleEntry getItem(int i) { reads[0]++; return entries[i]; }
        };
        CandleRender render = new CandleRender(attr, new RectF(0, 0, 360, 220));
        render.setAdapter(adapter);
        MainModule module = new MainModule();
        module.setEnable(true);
        AreaDrawing area = new AreaDrawing();
        CandleDrawing candles = new CandleDrawing();
        OHLCDrawing ohlc = new OHLCDrawing();
        TimeLineDrawing timeLine = new TimeLineDrawing();
        OrderMarkingTagDrawing tags = new OrderMarkingTagDrawing();
        tags.setObstacles(candles, ohlc, area, timeLine);
        module.addDrawing(area);
        module.addDrawing(timeLine);
        module.addDrawing(candles);
        module.addDrawing(ohlc);
        var orderLayer = new TagModule("orders", module.getViewport());
        orderLayer.setEnable(true);
        orderLayer.addAttachTag(TagType.ORDER_MARKING);
        orderLayer.addDrawing(tags);
        module.setMainIndexType(IndexType.AREA);
        render.addModule(module);
        render.addModule(orderLayer);
        render.onModuleInit();
        render.onViewInit();
        Bitmap actual = Bitmap.createBitmap(360, 220, Bitmap.Config.ARGB_8888);
        Bitmap expected = Bitmap.createBitmap(360, 220, Bitmap.Config.ARGB_8888);
        frame(render, actual);
        Canvas expectedCanvas = new Canvas(expected);
        Paint white = new Paint();
        white.setColor(Color.WHITE);
        check(!area.visitGeometry(null, new DrawingOutlineProvider.Visitor() {
            @Override public boolean onRect(float l, float t, float r, float b) {
                throw new AssertionError("AREA returned a rectangle");
            }
            @Override public boolean onPath(float l, float t, float r, float b, Path p) {
                check(module.getRect().contains(l, t, r, b), "AREA geometry not clipped");
                expectedCanvas.drawPath(p, white);
                return false;
            }
        }), "AREA didn't report its path");
        int filled = 0, empty = 0, edgeDifferences = 0;
        for (int y = 0; y < 220; y++) {
            for (int x = 0; x < 360; x++) {
                int a = actual.getPixel(x, y);
                int b = expected.getPixel(x, y);
                if (a != b) {
                    check(Math.abs(Color.alpha(a) - Color.alpha(b)) <= 32,
                        "AREA pixel mismatch " + x + "," + y + " " + a + " != " + b);
                    edgeDifferences++;
                }
                if (a == Color.TRANSPARENT) empty++; else filled++;
            }
        }
        check(edgeDifferences < 360, "Too many AREA edge pixels differ: " + edgeDifferences);
        check(filled > 0 && empty > 0, "AREA is not a visible nonrectangular shape");

        verifyWindow(area, module.getRect(), reads, render.getEnd() - render.getBegin());
        module.setMainIndexType(IndexType.TIME_LINE);
        frame(render, actual);
        verifyTimeLine(timeLine, module);
        verifyWindow(timeLine, module.getRect(), reads, render.getEnd() - render.getBegin());
        attr.timeLineWidth = 3f;
        timeLine.onInit(render, module);
        timeLine.onLayoutComplete();
        render.updateCurrentTransX(-113);
        frame(render, actual);
        verifyWindow(timeLine, module.getRect(), reads, render.getEnd() - render.getBegin());
        module.setMainIndexType(IndexType.AREA);
        frame(render, actual);
        verifyWindow(area, module.getRect(), reads, render.getEnd() - render.getBegin());
        module.setMainIndexType(IndexType.CANDLE);
        frame(render, actual);
        int noMarks = fingerprint(actual);
        verifyPrices(candles, render, module);
        check(noMarks != fingerprint(expected), "CANDLE should differ from AREA");
        module.setMainIndexType(IndexType.OHLC);
        frame(render, actual);
        check(fingerprint(actual) != noMarks, "OHLC should differ from CANDLE");
        verifyPrices(ohlc, render, module);
        module.setMainIndexType(IndexType.CANDLE);
        int start = render.getBegin(), end = render.getEnd();
        entries[(start + end) / 2].setMarkerPointType(OrderMarkingTagType.SELL);
        int sparse = fingerprint(frame(render, actual));
        check(sparse != noMarks, "missing sparse order");
        for (int j = 0; j < entries.length; j++) {
            entries[j].setMarkerPointType(j % 2 == 0 ? OrderMarkingTagType.BUY : OrderMarkingTagType.SELL);
        }
        int dense = fingerprint(frame(render, actual));
        check(dense != noMarks && dense != sparse, "missing dense orders");
        verifyOrderBodyClearance(tags, candles);
        check(dense == fingerprint(frame(render, actual)), "unstable dense order positions");
        float trans = render.getCurrentTransX();
        render.updateCurrentTransX(-110);
        check(candles.visitGeometry(null, noGeometry()), "stale geometry after scroll");
        frame(render, actual);
        check(render.getBegin() != start, "scroll didn't change visible range");
        render.updateCurrentTransX(render.getCurrentTransX() - trans);
        check(dense == fingerprint(frame(render, actual)), "different orders after scrolling away and back");
        if (benchmark) benchmarkDense(module, render, actual);
        verifyDefaultLayout(context, adapter);
        for (CandleEntry entry : entries) entry.setMarkerPointType(OrderMarkingTagType.NORMAL);
        check(noMarks == fingerprint(frame(render, actual)), "old orders after removal");

        int gap = (render.getBegin() + render.getEnd()) / 2;
        entries[gap - 1].putIndex(IndexType.CANDLE, new ValueEntry(30));
        entries[gap].getAnimatableValues().remove(IndexType.CANDLE);
        entries[gap + 1].putIndex(IndexType.CANDLE, new ValueEntry(30), null, new ValueEntry(20), null);
        check(Double.isNaN(entries[gap].getOpenValue().value)
                && Double.isNaN(entries[gap - 1].getCloseValue().value)
                && Double.isNaN(entries[gap + 1].getHighValue().value), "incomplete entries must not return fake values");
        for (int type : new int[]{IndexType.CANDLE, IndexType.OHLC, IndexType.AREA, IndexType.TIME_LINE}) {
            module.setMainIndexType(type);
            frame(render, actual);
            DrawingOutlineProvider source = switch (type) {
                case IndexType.CANDLE -> candles;
                case IndexType.OHLC -> ohlc;
                case IndexType.AREA -> area;
                default -> timeLine;
            };
            float x = render.getPointX(module.getMatrix(), gap + 0.5f);
            RectF gapWindow = new RectF(x - 0.25f, module.getRect().top, x + 0.25f, module.getRect().bottom);
            check(source.visitGeometry(gapWindow, noGeometry()), "outline crosses missing prices: " + type);
            Shapes neighbors = shapes(source, null);
            check(neighbors.paths + neighbors.rects > 0, "valid neighbors lost: " + type);
            for (int y = 0; y < actual.getHeight(); y++) {
                check(actual.getPixel((int) x, y) == Color.TRANSPARENT, "drew across missing prices: " + type);
            }
        }
    }

    private static void verifyWindow(DrawingOutlineProvider source, RectF viewport, int[] reads, int visible) {
        int width = (int) viewport.right, height = (int) viewport.bottom;
        Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint();
        DrawingOutlineProvider.Visitor draw = new DrawingOutlineProvider.Visitor() {
            @Override public boolean onRect(float l, float t, float r, float b) {
                canvas.drawRect(l, t, r, b, paint);
                return true;
            }
            @Override public boolean onPath(float l, float t, float r, float b, Path p) {
                canvas.drawPath(p, paint);
                return true;
            }
        };
        for (int x : new int[]{(int) viewport.left, width / 2, width - 9}) {
            RectF window = new RectF(x, viewport.top, x + 9, viewport.bottom);
            canvas.save();
            canvas.clipRect(window);
            source.visitGeometry(null, draw);
            int[] expected = new int[9 * height];
            bitmap.getPixels(expected, 0, 9, x, 0, 9, height);
            bitmap.eraseColor(Color.TRANSPARENT);
            reads[0] = 0;
            source.visitGeometry(window, draw);
            check(reads[0] > 0 && reads[0] < visible / 2,
                    "unexpected window reads: " + reads[0] + " of " + visible);
            int[] actual = new int[expected.length];
            bitmap.getPixels(actual, 0, 9, x, 0, 9, height);
            int edgeDifferences = 0;
            for (int i = 0; i < actual.length; i++) {
                if (expected[i] == actual[i]) continue;
                // 裁剪前后 Skia 的光栅取整可能不同，只允许轮廓边缘有少量差异。
                check(i >= 9 && i < actual.length - 9
                                && (expected[i - 9] != expected[i] || expected[i + 9] != expected[i]),
                        "window changed geometry away from the edge at " + (x + i % 9) + "," + i / 9);
                edgeDifferences++;
            }
            check(edgeDifferences <= 18, "window changed too many edge pixels: " + edgeDifferences);
            bitmap.eraseColor(Color.TRANSPARENT);
            canvas.restore();
        }
        if (source instanceof TimeLineDrawing || source instanceof AreaDrawing) {
            float step = viewport.width() / 23f;
            for (float x = viewport.left; x < viewport.right - 1; x += step) {
                verifyProjection(source, new RectF(x, viewport.top,
                        Math.min(viewport.right, x + 3.75f), viewport.bottom), x > viewport.left && x + 3.75f < viewport.right);
            }
        }
        bitmap.recycle();
    }

    private static void verifyProjection(DrawingOutlineProvider source, RectF window) {
        verifyProjection(source, window, false);
    }

    private static void verifyProjection(DrawingOutlineProvider source, RectF window, boolean expectPolygons) {
        byte[] expected = new byte[(int) (window.height() * 4)];
        byte[] actual = new byte[expected.length];
        byte[] polygon = new byte[expected.length];
        sampleProjection(source, null, window, expected, null);
        sampleProjection(source, window, window, actual, null);
        int[] pieces = {0};
        sampleProjection(source, window, window, polygon, pieces);
        if (expectPolygons) {
            check(pieces[0] > 0, "interior window didn't exercise polygon outlines");
        }
        for (int i = 1; i < expected.length - 1; i++) {
            if (expected[i - 1] == expected[i] && expected[i] == expected[i + 1]) {
                check(expected[i] == actual[i] && actual[i] == polygon[i], "vertical occupancy changed at "
                        + window.left + "," + (window.top + i / 4f) + ": "
                        + expected[i] + " vs " + actual[i] + " / " + polygon[i]);
            }
        }
    }

    private static void sampleProjection(DrawingOutlineProvider source, RectF area, RectF window, byte[] result, int[] pieces) {
        Path strip = new Path(), hit = new Path(), contour = new Path();
        strip.addRect(window, Path.Direction.CW);
        android.graphics.PathMeasure measure = new android.graphics.PathMeasure();
        RectF bounds = new RectF();
        DrawingOutlineProvider.PolygonVisitor sampler = new DrawingOutlineProvider.PolygonVisitor() {
            @Override public boolean onPolygon(float[] xy, int length, float l, float t, float r, float b) {
                pieces[0]++;
                t = b = xy[1];
                for (int i = 3; i < length; i += 2) {
                    t = Math.min(t, xy[i]);
                    b = Math.max(b, xy[i]);
                }
                markProjection(window, result, t, b);
                return true;
            }

            @Override public boolean onRect(float l, float t, float r, float b) {
                if (l < window.right && r > window.left) markProjection(window, result, t, b);
                return true;
            }
            @Override public boolean onPath(float l, float t, float r, float b, Path path) {
                check(hit.op(path, strip, Path.Op.INTERSECT), "projection clipping");
                measure.setPath(hit, true);
                do {
                    contour.rewind();
                    if (measure.getSegment(0, measure.getLength(), contour, true)) {
                        contour.computeBounds(bounds, true);
                        markProjection(window, result, bounds.top, bounds.bottom);
                    }
                } while (measure.nextContour());
                return true;
            }
        };
        if (pieces != null) {
            source.visitGeometry(area, sampler);
        } else {
            source.visitGeometry(area, new DrawingOutlineProvider.Visitor() {
                @Override public boolean onRect(float l, float t, float r, float b) {
                    return sampler.onRect(l, t, r, b);
                }
                @Override public boolean onPath(float l, float t, float r, float b, Path p) {
                    return sampler.onPath(l, t, r, b, p);
                }
            });
        }
    }

    private static void markProjection(RectF window, byte[] out, float top, float bottom) {
        int begin = Math.max(0, (int) Math.ceil((top - window.top) * 4));
        int end = Math.min(out.length, (int) Math.ceil((bottom - window.top) * 4));
        if (begin < end) java.util.Arrays.fill(out, begin, end, (byte) 1);
    }

    private static void benchmarkDense(MainModule module, CandleRender render, Bitmap bitmap) {
        Canvas canvas = new Canvas(bitmap);
        long[] times = new long[240];
        for (int type : new int[]{IndexType.CANDLE, IndexType.OHLC, IndexType.AREA, IndexType.TIME_LINE}) {
            module.setMainIndexType(type);
            for (int i = -120; i < times.length; i++) {
                bitmap.eraseColor(Color.TRANSPARENT);
                long begin = System.nanoTime();
                render.render(canvas);
                if (i >= 0) times[i] = System.nanoTime() - begin;
            }
            java.util.Arrays.sort(times);
            android.util.Log.i("OrderBench", type + " dense: " + times[times.length / 2] / 1000000.0
                    + " " + times[times.length * 95 / 100] / 1000000.0);
        }
        module.setMainIndexType(IndexType.CANDLE);
    }

    private static void verifyOrderBodyClearance(OrderMarkingTagDrawing tags, DrawingOutlineProvider prices) {
        var label = new RectF();
        var labelPath = new Path();
        var intersection = new Path();
        boolean[] found = {false};
        DrawingOutlineProvider.Visitor checkOverlap = new DrawingOutlineProvider.Visitor() {
            @Override public boolean onRect(float l, float t, float r, float b) {
                check(!label.intersects(l, t, r, b), "order body intersects price rectangle");
                return true;
            }
            @Override public boolean onPath(float l, float t, float r, float b, Path path) {
                check(intersection.op(labelPath, path, Path.Op.INTERSECT) && intersection.isEmpty(),
                        "order body intersects price outline");
                return true;
            }
        };
        tags.getOccupancyGeometry().visitGeometry(null, new DrawingOutlineProvider.Visitor() {
            @Override public boolean onRect(float l, float t, float r, float b) {
                found[0] = true;
                label.set(l, t, r, b);
                labelPath.rewind();
                labelPath.addRect(label, Path.Direction.CW);
                return prices.visitGeometry(label, checkOverlap);
            }
            @Override public boolean onPath(float l, float t, float r, float b, Path path) {
                throw new AssertionError("expected order body rectangle");
            }
        });
        check(found[0], "no orders to check against " + prices);
    }

    private static void verifyZoomAndAnimation(android.content.Context context) {
        CandleAttribute attr = new CandleAttribute(context);
        attr.pointWidth = 15;
        attr.pointSpace = 4;
        CandleEntry[] entries = new CandleEntry[80];
        for (int i = 0; i < entries.length; i++) {
            var entry = new CandleEntry("", "", "", "", "", new Date(i * 1000L));
            entry.putIndex(IndexType.CANDLE, v(30), v(60), v(10), v(32));
            entry.putIndex(IndexType.EMA, v(32));
            entries[i] = entry;
        }
        List<CandleEntry> previous = java.util.Arrays.asList(entries.clone());
        var render = new CandleRender(attr, new RectF(0, 0, 360, 220));
        render.setAdapter(new CandleAdapter() {
            @Override public int getCount() { return entries.length; }
            @Override public CandleEntry getItem(int i) { return entries[i]; }
        });
        var main = new MainModule();
        main.setEnable(true);
        var candle = new CandleDrawing();
        main.addDrawing(candle);
        render.addModule(main);
        render.onModuleInit();
        render.onViewInit();
        var bitmap = Bitmap.createBitmap(360, 220, Bitmap.Config.ARGB_8888);
        frame(render, bitmap);
        int visible = render.getEnd() - render.getBegin();
        attr.pointWidth = 21;
        render.onZoom(main.getRect().centerX(), main.getRect().centerY());
        candle.visitGeometry(null, noGeometry());
        frame(render, bitmap);
        check(visible > render.getEnd() - render.getBegin(), "zoom didn't shrink visible range");

        render.scroll(Float.MAX_VALUE);
        frame(render, bitmap);
        check(render.getEnd() == entries.length, "latest candle is not visible");
        int last = entries.length - 1;
        var updated = new CandleEntry("", "", "", "", "", new Date(last * 1000L));
        updated.putIndex(IndexType.CANDLE, v(30), v(60), v(10), v(51));
        updated.putIndex(IndexType.EMA, v(41));
        List<CandleEntry> next = new java.util.ArrayList<>(previous);
        next.set(last, updated);
        var animator = new ChartAnimator<CandleEntry>((position, list) -> {
            check(position == last, "animation changed historical position");
            entries[position] = list.get(position);
            render.invalidateFrameGeometry();
        }, 1000);
        animator.startAnimator(previous, next, last);
        try {
            animator.setCurrentFraction(.5f);
            check(Math.abs(entries[last].getCloseValue().value - 41.5) < .001
                    && Math.abs(Objects.requireNonNull(entries[last].getIndex(IndexType.EMA))[0].value - 36.5) < .001
                    && entries[last - 1].getCloseValue().value == 32, "latest multi-index interpolation");
            candle.visitGeometry(null, noGeometry());
            int intermediate = fingerprint(frame(render, bitmap));
            animator.setCurrentFraction(1f);
            check(entries[last].getCloseValue().value == 51
                    && Objects.requireNonNull(entries[last].getIndex(IndexType.EMA))[0].value == 41, "animation destinations");
            check(intermediate != fingerprint(frame(render, bitmap)), "latest animated value didn't change drawing");
        } finally {
            animator.cancel();
        }
    }

    private static void verifyTimeLine(TimeLineDrawing drawing, MainModule module) {
        RectF line = new RectF(), fill = new RectF();
        check(drawing.visitGeometry(null, new DrawingOutlineProvider.Visitor() {
            @Override public boolean onRect(float l, float t, float r, float b) {
                throw new AssertionError("expected time line paths");
            }
            @Override public boolean onPath(float l, float t, float r, float b, Path p) {
                check(module.getRect().contains(l, t, r, b), "time line outside clip");
                (line.isEmpty() ? line : fill).set(l, t, r, b);
                return true;
            }
        }), "unexpected time line stop");
        check(!line.isEmpty() && !fill.isEmpty() && fill.bottom == module.getRect().bottom,
            "missing time line stroke or fill");
    }

    private static DrawingOutlineProvider.Visitor noGeometry() {
        return new DrawingOutlineProvider.Visitor() {
            @Override public boolean onRect(float l, float t, float r, float b) {
                throw new AssertionError("unexpected rect");
            }
            @Override public boolean onPath(float l, float t, float r, float b, Path p) {
                throw new AssertionError("unexpected path");
            }
        };
    }

    private static void verifyCandleCoverage(android.content.Context context) {
        int width = 350, height = 220;
        CandleAttribute attr = new CandleAttribute(context);
        attr.canScroll = false;
        attr.pointBorderWidth = 3f;
        attr.increasingStyle = Paint.Style.FILL;
        attr.decreasingStyle = Paint.Style.STROKE;
        attr.increasingColor = attr.decreasingColor = Color.WHITE;
        // OHLC: filled, hollow, doji, flat, no lower shadow, thin hollow, no upper shadow.
        double[][] prices = {{30, 75, 10, 50}, {50, 75, 10, 30}, {40, 75, 10, 40},
                {40, 40, 40, 40}, {50, 75, 30, 30}, {40.125, 75, 10, 39.875}, {50, 50, 10, 30}};
        CandleEntry[] entries = new CandleEntry[prices.length];
        for (int i = 0; i < entries.length; i++) {
            double[] p = prices[i];
            entries[i] = new CandleEntry("", "", "", "", "", new Date(i * 1000L));
            entries[i].putIndex(IndexType.CANDLE, new ValueEntry(p[0]), new ValueEntry(p[1]),
                    new ValueEntry(p[2]), new ValueEntry(p[3]));
        }
        CandleRender render = new CandleRender(attr, new RectF(0, 0, width, height));
        render.setAdapter(new CandleAdapter() {
            @Override public int getCount() { return entries.length; }
            @Override public CandleEntry getItem(int i) { return entries[i]; }
        });
        MainModule module = new MainModule();
        module.setEnable(true);
        module.setMainIndexType(IndexType.CANDLE);
        CandleDrawing candles = new CandleDrawing();
        module.addDrawing(candles);
        OHLCDrawing ohlc = new OHLCDrawing();
        module.addDrawing(ohlc);
        render.addModule(module);
        render.onModuleInit();
        render.onViewInit();

        Bitmap actual = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Bitmap queried = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        frame(render, actual);
        Canvas canvas = new Canvas(queried);
        Paint fill = new Paint();
        fill.setColor(Color.WHITE);
        Path rectangles = new Path();
        DrawingOutlineProvider.Visitor paintOutline = new DrawingOutlineProvider.Visitor() {
            @Override public boolean onRect(float l, float t, float r, float b) {
                check(module.getRect().contains(l, t, r, b), "candle rectangle outside clip");
                rectangles.addRect(l, t, r, b, Path.Direction.CW);
                return true;
            }
            @Override public boolean onPath(float l, float t, float r, float b, Path path) {
                check(module.getRect().contains(l, t, r, b), "candle outline outside clip");
                canvas.drawPath(path, fill);
                return true;
            }
        };
        for (int i = 0; i < entries.length; i++) {
            candles.visitGeometry(i, i + 1, null, paintOutline);
            canvas.drawPath(rectangles, fill);
            rectangles.rewind();
        }
        verifyCoveragePixels(actual, queried, "CANDLE", false);
        for (int i = 0; i < entries.length; i++) {
            float[] points = {i + .5f, 40, i + .5f, 60, i + .5f, 20};
            render.mapPoints(module.getMatrix(), points);
            int x = (int) points[0];
            int body = queried.getPixel(x + 10, (int) points[1]);
            check(body == (i == 1 || i == 4 || i == 6 ? Color.TRANSPARENT : Color.WHITE),
                    "wrong body coverage for candle " + i);
            if (i != 3) {
                check(queried.getPixel(x, (int) points[3]) == (i == 6 ? Color.TRANSPARENT : Color.WHITE),
                        "wrong upper shadow coverage");
                check(queried.getPixel(x, (int) points[5]) == (i == 4 ? Color.TRANSPARENT : Color.WHITE),
                        "wrong lower shadow coverage");
            }
        }
        // 普通空心蜡烛：只切中影线时有两段，窗口扩到竖边时连成一段。
        float x = render.getPointX(module.getMatrix(), 1.5f);
        RectF viewport = module.getRect();
        RectF window = new RectF(x - .25f, viewport.top, x + .25f, viewport.bottom);
        verifyProjection(candles, window);
        window.right = render.getPointX(module.getMatrix(), 2f);
        verifyProjection(candles, window);

        module.setMainIndexType(IndexType.OHLC);
        frame(render, actual);
        queried.eraseColor(Color.TRANSPARENT);
        ohlc.visitGeometry(null, paintOutline);
        canvas.drawPath(rectangles, fill);
        verifyCoveragePixels(actual, queried, "OHLC", true);
    }

    private static void verifyCoveragePixels(Bitmap actual, Bitmap queried, String kind, boolean fractionalEdges) {
        for (int y = 0; y < actual.getHeight(); y++) {
            for (int x = 0; x < actual.getWidth(); x++) {
                int drawn = Color.alpha(actual.getPixel(x, y));
                int outline = Color.alpha(queried.getPixel(x, y));
                // Separate fill and stroke rasterization may round fractional edges differently.
                if (Math.abs(drawn - outline) > 8
                        && (!fractionalEdges || ((drawn == 0 || drawn == 255)
                        && (outline == 0 || outline == 255)))) {
                    throw new AssertionError(kind + " pixels differ at " + x + "," + y
                            + ": alpha " + drawn + " vs " + outline);
                }
            }
        }
    }

    private static void verifyPrices(IndexedOutlineProvider source, CandleRender render, MainModule module) {
        int index = (render.getBegin() + render.getEnd()) / 2;
        RectF bounds = new RectF();
        DrawingOutlineProvider.Visitor collect = new DrawingOutlineProvider.Visitor() {
            @Override public boolean onRect(float l, float t, float r, float b) {
                check(module.getRect().contains(l, t, r, b), "price geometry outside clip");
                bounds.union(l, t, r, b);
                return true;
            }
            @Override public boolean onPath(float l, float t, float r, float b, Path p) {
                return onRect(l, t, r, b);
            }
        };
        source.visitGeometry(index, index + 1, null, collect);
        float x = render.getPointX(module.getMatrix(), index + .5f);
        check(x > bounds.left && x < bounds.right, "price outline not around its column");
        RectF region = new RectF(bounds);
        bounds.setEmpty();
        source.visitGeometry(region, collect);
        check(!bounds.isEmpty(), "region did not find price");
        check(source.visitGeometry(index, index, null, noGeometry()), "empty range");
        if (source instanceof CandleDrawing) {
            RectF viewport = module.getRect();
            // 窗口扫过实体和两侧，检查影线及空心实体的空隙。
            for (int i = index - 2; i <= index + 2; i++) {
                float center = render.getPointX(module.getMatrix(), i + .5f);
                RectF window = new RectF(center - .25f, viewport.top, center + .25f, viewport.bottom);
                verifyProjection(source, window);
                for (float left = center - 4f; left <= center + 4f; left += 1f) {
                    window.set(left, viewport.top, left + .5f, viewport.bottom);
                    verifyProjection(source, window);
                }
            }
        }
    }

    private static void verifyClick(android.content.Context context) {
        CandleAttribute attr = new CandleAttribute(context);
        attr.extremumTagDrawable = new ColorDrawable(Color.RED) { public int getIntrinsicWidth() { return 12; } public int getIntrinsicHeight() { return 12; } };
        attr.extremumTagDrawableWidth = attr.extremumTagDrawableHeight = 12;
        attr.extremumTagDrawableVisible = CandleAttribute.EXTREMUM_MAX_VISIBLE | CandleAttribute.EXTREMUM_MIN_VISIBLE;
        attr.rightScrollOffset = 0;
        CandleEntry[] entries = new CandleEntry[80];
        for (int i = 0; i < entries.length; i++) {
            entries[i] = new CandleEntry("", "", "", "", "", new Date(i * 1000L));
            entries[i].putIndex(IndexType.CANDLE, new ValueEntry(30), new ValueEntry(60 - i % 12),
                new ValueEntry(10 + i % 9), new ValueEntry(32));
        }
        CandleAdapter adapter = new CandleAdapter() {
            @Override public int getCount() { return entries.length; }
            @Override public CandleEntry getItem(int i) { return entries[i]; }
        };
        CandleRender render = new CandleRender(attr, new RectF(0, 0, 360, 220));
        render.setAdapter(adapter);
        MainModule module = new MainModule();
        module.setEnable(true);
        CursorDrawing cursor = new CursorDrawing(ClickDrawingID.ID_CURSOR);
        ExtremumTagDrawing tags = new ExtremumTagDrawing(381);
        ExtremumTagDrawing second = new ExtremumTagDrawing(382);
        var tagLayer = new TagModule("main-tags", module.getViewport());
        tagLayer.setEnable(true);
        tagLayer.addAttachTag(TagType.LATEST_PRICE);
        tagLayer.addAttachTag(TagType.EXTREMUM);
        tagLayer.addDrawing(cursor);
        tagLayer.addDrawing(tags);
        tagLayer.addDrawing(second);
        render.addModule(module);
        render.addModule(tagLayer);
        render.onModuleInit();
        render.onViewInit();
        Bitmap bitmap = Bitmap.createBitmap(360, 220, Bitmap.Config.ARGB_8888);
        check(findHit(render, ClickDrawingID.ID_CURSOR) == -1, "cursor clickable before drawing");
        frame(render, bitmap);
        int expanded = findHit(render, ClickDrawingID.ID_CURSOR);
        int extremum = findHit(render, 381);
        check(expanded >= 0 && extremum >= 0, "visible targets missing");
        int expandedX = expanded % 360, expandedY = expanded / 360;
        int extremumX = extremum % 360, extremumY = extremum / 360;
        Shapes cursorShapes = shapes(cursor, null);
        check(cursorShapes.paths > 0 && render.onClick(expandedX, expandedY) == ClickDrawingID.ID_CURSOR,
                "cursor geometry query changed drawn hit target");
        float x = cursorShapes.bounds.centerX();
        float y = cursorShapes.bounds.centerY();
        cursor.visitGeometry(new RectF(x, y, x, y), noGeometry());
        Collections.swap(tagLayer.getDrawingList(), 1, 2);
        check(render.onClick(extremumX, extremumY) == 382, "overlap didn't honor list order");
        Collections.swap(tagLayer.getDrawingList(), 1, 2);
        tagLayer.removeAttachTag(TagType.LATEST_PRICE);
        check(render.onClick(expandedX, expandedY) != ClickDrawingID.ID_CURSOR
                && shapes(cursor, null).paths == 0, "disabled latest-price tag exposed geometry or a hit");
        tagLayer.addAttachTag(TagType.LATEST_PRICE);
        check(Color.red(bitmap.getPixel(extremumX, extremumY)) == 0,
                "first extremum hit should be outside the actual icon");
        render.invalidateDataGeometry();
        check(render.onClick(expandedX, expandedY) == ClickDrawingID.ID_CURSOR
                        && render.onClick(extremumX, extremumY) == 381,
                "live data invalidated still displayed click targets");
        render.updateCurrentTransX(170);
        check(render.onClick(expandedX, expandedY) != ClickDrawingID.ID_CURSOR,
            "cursor clickable after scroll before draw");
        check(render.onClick(extremumX, extremumY) != 381,
            "extremum clickable after scroll before draw");
        frame(render, bitmap);
        check(findHit(render, ClickDrawingID.ID_CURSOR) == -1, "folded cursor clickable");
        module.setMainIndexType(IndexType.TIME_LINE);
        frame(render, bitmap);
        check(findHit(render, 381) == -1 && shapes(tags, null).paths == 0
                        && shapes(tags, null).rects == 0,
                "time line exposed candle extremum tags");
        module.setMainIndexType(IndexType.CANDLE);
        frame(render, bitmap);
        check(findHit(render, 381) >= 0, "switching back did not restore the extremum target");
        render.setAdapter(new CandleAdapter());
        check(findHit(render, 381) == -1, "extremum clickable after adapter replacement");
    }

    private static void verifyLeftLoad(android.content.Context context) {
        var view = new ChartView(context);
        var render = (CandleRender) view.getRender();
        render.getAttribute().enableLeftLoadMore = true;
        CandleEntry first = new CandleEntry("", "", "", "", "", new Date(0));
        first.putIndex(IndexType.CANDLE, v(30), v(60), v(10), v(35));
        var adapter = new CandleAdapter() {
            @Override public int getCount() { return 80; }
            @Override public CandleEntry getItem(int i) { return first; }
        };
        view.setAdapter(adapter);
        var main = new MainModule();
        main.setEnable(true);
        render.addModule(main);
        layoutChart(view);
        adapter.notifyDataSetChanged(ObserverArg.RESET);
        view.computeScroll();
        int[] loads = {0};
        view.setInteractiveHandler(new InteractiveHandler() {
            @Override public void onLeftLoad(com.wk.chart.entry.AbsEntry data) {
                check(data == first, "history load did not pass the first entry");
                loads[0]++;
            }
        });
        render.setOverScrollOffset(90); // Exactly one quarter of the view does not trigger loading.
        view.computeScroll();
        check(loads[0] == 0, "history load fired at the threshold");
        view.onViewInit();
        adapter.notifyDataSetChanged(ObserverArg.RESET);
        view.computeScroll();
        render.setOverScrollOffset(100);
        view.computeScroll();
        check(loads[0] == 1 && view.isLoading(), "history load did not fire after release beyond the threshold");
    }

    private static int findHit(CandleRender render, int id) {
        for (int y = 0; y < 220; y++) {
            for (int x = 0; x < 360; x++) {
                if (render.onClick(x, y) == id) return y * 360 + x;
            }
        }
        return -1;
    }

    private static final class Shapes implements DrawingOutlineProvider.Visitor {
        final RectF bounds = new RectF();
        int rects, paths;
        @Override public boolean onRect(float l, float t, float r, float b) {
            bounds.union(l,t,r,b);
            rects++;
            return true;
        }
        @Override public boolean onPath(float l, float t, float r, float b, Path p) {
            check(!p.isEmpty(), "empty path");
            bounds.union(l,t,r,b);
            paths++;
            return true;
        }
    }

    private static Shapes shapes(DrawingOutlineProvider source, RectF area) {
        Shapes out = new Shapes();
        check(source.visitGeometry(area, out), "incorrect early stop");
        return out;
    }

    private static void verifyIndexes(android.content.Context context) {
        CandleAttribute a = new CandleAttribute(context);
        a.breathingLampRadius = 4;
        a.axisHighlightLabelAutoSelect = true;
        a.axisShowFirst = a.axisShowLast = true;
        a.indexDefaultShowLastItemInfo = true;
        a.rightScrollOffset = 0;
        CandleEntry[] items = new CandleEntry[50];
        CandleAdapter adapter = new CandleAdapter() {
            @Override public int getCount() { return items.length; }
            @Override public CandleEntry getItem(int i) { return items[i]; }
        };
        for (int i = 0; i < items.length; i++) {
            int price = 40 + i % 7;
            CandleEntry entry = items[i] = new CandleEntry("", "", "", "", "", new Date(i * 90000L));
            entry.buildTimeText(TimeType.MONTH, adapter.getDateFormatter());
            entry.putIndex(IndexType.CANDLE, v(price - 1), v(price + 4), v(price - 4), v(price), v(1), v(2));
            entry.putIndex(IndexType.VOLUME, v(10 + i % 5));
            entry.putIndex(IndexType.SAR, v(39 + i % 5));
            entry.putIndex(IndexType.MACD, i % 3 == 0 ? v(i % 5) : null,
                    i % 3 == 1 ? v(i % 6) : null, v(i % 5 - 2));
            entry.putIndex(IndexType.RSI, i % 3 == 0 ? v(i % 6 + 30) : null, null, null);
        }
        adapter.getBuildConfig().buildIndexFlags(adapter.getValueFormatter());
        CandleRender render = new CandleRender(a, new RectF(0, 0, 540, 690));
        render.setAdapter(adapter);
        MainModule main = new MainModule();
        main.setEnable(true);
        main.setMainIndexType(IndexType.CANDLE);
        main.addAttachIndex(IndexType.SAR);
        var sar = new SARDrawing();
        var lamp = new BreathingLampDrawing();
        var axis = new AxisDrawing(4, true, true);
        var grid = new GridLineDrawing();
        main.addDrawing(axis);
        main.addDrawing(sar);
        main.addDrawing(lamp);
        main.addDrawing(grid);
        render.addModule(main);
        IndexModule<IndexEntry> volume = new IndexModule<>(IndexType.VOLUME);
        IndexModule<IndexEntry> macd = new IndexModule<>(IndexType.MACD);
        var volDraw = new VolumeDrawing();
        var macdDraw = new MACDDrawing();
        var rsiDraw = new IndexLineDrawing(IndexType.RSI);
        var indexLabel = new IndexLabelDrawing(IndexType.MACD);
        macd.addAttachIndex(IndexType.RSI);
        volume.setEnable(true);
        macd.setEnable(true);
        volume.addDrawing(volDraw);
        macd.addDrawing(macdDraw);
        macd.addDrawing(rsiDraw);
        macd.addDrawing(indexLabel);
        render.addModule(volume);
        render.addModule(macd);
        var volumeLayer = new TagModule("volume-tags", volume.getViewport());
        var volumeAxis = new AxisDrawing(3, true, true);
        volumeLayer.addDrawing(volumeAxis);
        volumeLayer.setEnable(true);
        render.addModule(volumeLayer);
        var overlay = new FloatModule();
        overlay.setEnable(true);
        var gridLabel = new GridLabelDrawing();
        var selector = new CandleSelectorDrawing();
        var highlight = new HighlightDrawing(new AxisTextMarker(), new GridTextMarker());
        overlay.addDrawing(gridLabel);
        overlay.addDrawing(selector);
        overlay.addDrawing(highlight);
        render.addModule(overlay);
        render.onModuleInit();
        render.onViewInit();
        Bitmap image = Bitmap.createBitmap(540, 690, Bitmap.Config.ARGB_8888);
        frame(render, image);
        int index = (render.getBegin() + render.getEnd()) / 2;
        var labels = shapes(volumeAxis, null);
        check(volumeLayer.getPrimaryIndexType() == IndexType.VOLUME && labels.rects > 0
                && volume.getRect().contains(labels.bounds.centerX(), labels.bounds.centerY())
                && volumeLayer.getViewport().getExtremum()[1] == volume.getIncrementMinY(),
                "overlay used a different index partition");
        volume.setEnable(false);
        frame(render, image);
        check(shapes(volumeAxis, null).rects == 0 && shapes(macdDraw, null).paths > 0,
                "disabled volume overlay followed the other active index");
        volume.setEnable(true);
        frame(render, image);
        check(shapes(volumeAxis, null).rects > 0, "restored volume overlay missing");
        checkIndexed(sar, index, main.getRect());
        checkIndexed(volDraw, index, volume.getRect());
        checkIndexed(macdDraw, index, macd.getRect());
        check(shapes(macdDraw, null).paths > 3, "MACD did not report stroke and bars");
        check(shapes(rsiDraw, null).paths == 1 && shapes(rsiDraw, null).rects == 1, "RSI gaps or center line");
        int groupStart = index - index % 3;
        float queryX = render.getPointX(macd.getMatrix(), groupStart + 1.5f);
        check(shapes(rsiDraw, new RectF(queryX - .3f, macd.getRect().top, queryX + .3f, macd.getRect().bottom)).paths == 1,
                "RSI line across missing values not found");
        check(shapes(axis, null).paths > 0 && shapes(axis, null).rects > 0, "axis stroke or labels absent");
        check(shapes(grid, null).paths > 0 && shapes(gridLabel, null).rects > 0, "grid stroke or labels absent");
        check(shapes(indexLabel, null).rects > 0, "index labels absent");
        check(shapes(selector, null).paths == 0 && shapes(highlight, null).paths == 0, "inactive highlight visible");
        RectF rect = main.getRect();
        render.onHighlight(rect.centerX(), rect.centerY());
        axis.visitGeometry(null, noGeometry());
        frame(render, image);
        check(shapes(highlight, null).paths >= 2 && shapes(highlight, null).rects == 2, "marker geometry absent");
        check(shapes(selector, null).paths == 2 && shapes(selector, null).rects == 16, "candle selector geometry absent");
        checkHighlightValue(render, highlight, main, items[render.getHighlightIndex()].findCloseValue());
        rect = volume.getRect();
        render.onHighlight(rect.centerX(), rect.top + 1);
        frame(render, image);
        checkHighlightValue(render, highlight, volume,
                items[render.getHighlightIndex()].getIndexValue(IndexType.VOLUME, 0));
        var group = render.getModules().get(volume.getModuleGroup());
        var removed = group.remove(0);
        frame(render, image);
        check(render.getFocusModule() == render.getMainModule() && shapes(volumeAxis, null).rects == 0,
                "removed volume retained focus or its overlay");
        group.add(0, removed);
        render.onCancelHighlight();
        axis.visitGeometry(null, noGeometry());
        main.setMainIndexType(IndexType.TIME_LINE);
        frame(render, image);
        check(shapes(lamp, null).paths == 1, "visible lamp not reported");
        render.updateCurrentTransX(-150);
        check(shapes(lamp, null).paths == 0, "stale lamp after scrolling");
    }

    private static void checkHighlightValue(CandleRender render, HighlightDrawing highlight,
                                            AbsModule<?> module, ValueEntry value) {
        float[] point = {0f, (float) Objects.requireNonNull(value).value};
        render.mapPoints(module.getMatrix(), point);
        boolean[] found = {false};
        highlight.visitGeometry(null, new DrawingOutlineProvider.Visitor() {
            @Override public boolean onRect(float l, float t, float r, float b) { return true; }
            @Override public boolean onPath(float l, float t, float r, float b, Path p) {
                if (r - l > b - t && Math.abs((t + b) / 2f - point[1]) < 1f) found[0] = true;
                return true;
            }
        });
        check(found[0], "horizontal highlight did not snap to the selected " + module.getClass().getSimpleName());
    }

    private static ValueEntry v(double n) {
        ValueEntry item = new ValueEntry(n);
        item.valueFormat = Double.toString(n);
        return item;
    }

    private static void checkIndexed(IndexedOutlineProvider source, int index, RectF clip) {
        Shapes out = new Shapes();
        source.visitGeometry(index, index + 1, null, out);
        check(out.paths == 1 && clip.contains(out.bounds), "indexed coverage for " + source.getClass() + ": " + out.bounds);
    }

    private static void verifyDepth(android.content.Context context) {
        var a = new DepthAttribute(context);
        a.depthGridStyle = DepthGridStyle.GAP_STYLE;
        DepthEntry[] entries = new DepthEntry[6];
        int[] count = { entries.length };
        var adapter = new DepthAdapter(2, 2, 2, "B", "Q") {
            @Override public int getCount() { return count[0]; }
            @Override public DepthEntry getItem(int i) { return entries[i]; }
        };
        for (int i = 0; i < entries.length; i++) {
            if (i < 3) entries[i] = new DepthEntry(102 - 2 * i, i, 15 + i * 10, DepthAdapter.BID, new Date(0));
            else entries[i] = new DepthEntry(104 + (i - 3) * 2, i, 12 + (i - 3) * 8, DepthAdapter.ASK, new Date(0));
            entries[i].buildValueScale(adapter.getScale(), adapter.getValueFormatter());
        }
        var render = new DepthRender(a, new RectF(0, 0, 600, 420));
        var main = new DepthModule();
        main.setEnable(true);
        var depth = new DepthDrawing();
        var position = new DepthPositionDrawing();
        var grid = new DepthGridDrawing();
        var highlight = new DepthHighlightDrawing(new AxisTextMarker(), new GridTextMarker());
        var selector = new DepthSelectorDrawing();
        main.addDrawing(depth);
        main.addDrawing(grid);
        main.addDrawing(position);
        main.addDrawing(highlight);
        main.addDrawing(selector);
        render.addModule(main);
        render.setAdapter(adapter);
        render.onModuleInit();
        render.onViewInit();
        Bitmap bitmap = Bitmap.createBitmap(600, 420, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        render.render(canvas);
        int twoSides = fingerprint(bitmap);
        check(shapes(depth, null).paths == 4, "depth doesn't report both strokes and fills");
        check(shapes(grid, null).rects == 2, "depth gap labels");
        check(shapes(position, null).rects == 7 && shapes(position, null).paths == 1, "depth gap legend");
        float x = render.getPointX(main.getMatrix(), 101) - main.getXOffset();
        render.onHighlight(x, main.getRect().centerY());
        render.render(canvas);
        int selected = render.getHighlightIndex();
        check(selected == 0, "unexpected bid step highlight " + selected);
        shapes(depth, null);
        check(render.getHighlightIndex() == selected, "curve query changed highlight");
        check(shapes(highlight, null).paths >= 3 && shapes(highlight, null).rects == 2, "depth markers and circle");
        check(shapes(selector, null).paths == 2 && shapes(selector, null).rects == 9, "depth selector");
        render.onCancelHighlight();
        DepthEntry old = entries[0];
        entries[0] = new DepthEntry(100, 0, 15, DepthAdapter.BID, new Date(0));
        entries[0].buildValueScale(adapter.getScale(), adapter.getValueFormatter());
        bitmap.eraseColor(Color.TRANSPARENT);
        render.render(canvas);
        check(twoSides != fingerprint(bitmap), "price update didn't reach depth");
        entries[0] = old;
        bitmap.eraseColor(Color.TRANSPARENT);
        render.render(canvas);
        check(twoSides == fingerprint(bitmap), "restored prices changed the drawing");
        count[0] = 3;
        bitmap.eraseColor(Color.TRANSPARENT);
        render.render(canvas);
        int oneSide = fingerprint(bitmap);
        check(shapes(depth, null).paths == 2, "one-sided depth geometry");
        check(shapes(grid, null).rects == 1 && shapes(position, null).rects == 0, "stale missing side");
        bitmap.eraseColor(Color.TRANSPARENT);
        render.render(canvas);
        check(oneSide == fingerprint(bitmap), "unstable one-sided depth");
        a.depthGridStyle = DepthGridStyle.DEFAULT_STYLE;
        render.render(canvas);
        check(shapes(grid, null).rects > 2, "default depth grid");
    }

    /** 走默认装配路径，检查分组、重复配置和每种行情下实际参与避让的轮廓。 */
    private static void verifyDefaultLayout(android.content.Context context, CandleAdapter adapter) {
        var layout = new ChartLayout(context);
        var view = new ChartView(context);
        layout.addView(view);
        var render = (CandleRender) view.getRender();
        check(render.getModules(ModuleGroup.MAIN).isEmpty()
                && !layout.setMainIndexType(RenderModel.CANDLE, IndexType.AREA), "missing group changed layout");
        layout.initChart();
        adapter.getBuildConfig().buildIndexFlags(adapter.getValueFormatter());
        for (int i = 0; i < adapter.getCount(); i++) {
            adapter.getItem(i).buildTimeText(TimeType.MONTH, adapter.getDateFormatter());
        }
        view.setAdapter(adapter);
        var main = render.getModules(ModuleGroup.MAIN).get(0);
        var layer = render.getModules(ModuleGroup.TAG).get(0);
        check(layer.getViewport() == main.getViewport(), "orders lost main viewport");
        OrderMarkingTagDrawing orders = null;
        for (Object drawing : layer.getDrawingList()) {
            if (drawing instanceof OrderMarkingTagDrawing tags) orders = tags;
        }
        check(orders != null, "default order layer missing");
        var indexes = new java.util.HashSet<Integer>();
        check(layout.setMainAttachIndexSet(RenderModel.CANDLE, indexes), "default MA not removed");
        // 默认样式按设备密度换算，给固定方向的标签留出手机主图高度。
        view.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(720, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, 1080, 720);
        var canvas = new Canvas(Bitmap.createBitmap(1080, 720, Bitmap.Config.ARGB_8888));
        for (int type : new int[]{IndexType.CANDLE, IndexType.OHLC, IndexType.AREA, IndexType.TIME_LINE}) {
            layout.setMainIndexType(RenderModel.CANDLE, type);
            view.onViewInit();
            view.draw(canvas);
            long revision = render.getHitRevision();
            check(!layout.setMainAttachIndexSet(RenderModel.CANDLE, indexes) && revision == render.getHitRevision(),
                    "unchanged indexes invalidated click targets");
            boolean foundPrice = false;
            for (Object drawing : main.getDrawingList()) {
                if (!(drawing instanceof IndexDrawing<?, ?> price) || !Utils.isPriceIndex(price.getIndexType())) continue;
                boolean active = price.getIndexType() == type;
                check(render.canQueryGeometry(price, main) == active, "incorrect drawing state: " + price);
                if (!active || price instanceof BreathingLampDrawing) continue;
                foundPrice = true;
                verifyOrderBodyClearance(orders, (DrawingOutlineProvider) price);
            }
            check(foundPrice, "default price missing: " + type);
        }
    }

    private static void verifyCache(android.content.Context context) {
        var layout = new ChartLayout(context);
        var view = new ChartView(context) {
            /** 记录数据回调，检查窗口重挂载不会重复订阅。 */
            int updates;
            @Override public void onDataUpdate() { updates++; super.onDataUpdate(); }
            /** 模拟同一视图离开窗口。 */
            void detachForProbe() { onDetachedFromWindow(); }
            /** 模拟复用原有适配器重新挂载。 */
            void attachForProbe() { onAttachedToWindow(); }
        };
        layout.addView(view);
        var render = (CandleRender) view.getRender();
        CandleEntry item = new CandleEntry("", "", "", "", "", new Date(0));
        item.putIndex(IndexType.CANDLE, v(30), v(60), v(10), v(35));
        view.setAdapter(new CandleAdapter() {
            @Override public int getCount() { return 80; }
            @Override public CandleEntry getItem(int i) { return item; }
        });
        var main = new MainModule();
        main.setEnable(true);
        var one = new TagModule("one", main.getViewport());
        var two = new TagModule("two", main.getViewport());
        one.setEnable(true);
        one.addAttachTag(TagType.ORDER_MARKING);
        two.addAttachTag(TagType.EXTREMUM);
        render.addModule(main);
        render.addModule(one);
        render.addModule(two);
        render.addModule(null);
        render.addModule(new TagModule("one", main.getViewport()));
        render.addModule(new TagModule("unbound", null));
        render.addModule(new TagModule(null, main.getViewport()));
        render.addModule(new TagModule("", main.getViewport()));
        var layers = Objects.requireNonNull(render.getModules().get(ModuleGroup.TAG));
        check(layers.size() == 2 && layers.get(0) == one && layers.get(1) == two,
                "invalid layers changed the registered tag layers");
        var cache = Objects.requireNonNull(layout.chartCache(RenderModel.CANDLE));
        one.setEnable(false);
        one.removeAttachTag(TagType.ORDER_MARKING);
        two.setEnable(true);
        two.removeAttachTag(TagType.EXTREMUM);
        Collections.swap(layers, 0, 1);
        layout.loadChartCache(RenderModel.CANDLE, cache);
        check(one.isEnable() && !two.isEnable() && one.containsAttachTag(TagType.ORDER_MARKING)
                && two.containsAttachTag(TagType.EXTREMUM), "tag cache not matched by key");
        render.getAttribute().rightScrollOffset = 0f;
        CursorDrawing cursor = new CursorDrawing(ClickDrawingID.ID_CURSOR);
        one.addAttachTag(TagType.LATEST_PRICE);
        one.setAttachTagSet(one.getAttachTagSet());
        one.addDrawing(cursor);
        var bitmap = Bitmap.createBitmap(360, 220, Bitmap.Config.ARGB_8888);
        layoutChart(view);
        view.onViewInit();
        view.draw(new Canvas(bitmap));
        int hit = findHit(render, ClickDrawingID.ID_CURSOR);
        check(hit >= 0, "no click before detach: ready=" + render.isReady() + " rect=" + main.getRect() + " cursor=" + shapes(cursor, null).bounds);
        main.setEnable(false);
        check(findHit(render, ClickDrawingID.ID_CURSOR) < 0 && shapes(cursor, null).paths == 0,
                "disabled viewport retained cursor");
        main.setEnable(true);
        var owners = render.getModules().remove(ModuleGroup.MAIN);
        check(!render.isReady() && findHit(render, ClickDrawingID.ID_CURSOR) < 0 && shapes(cursor, null).paths == 0,
                "removed viewport retained cursor");
        render.getModules().put(ModuleGroup.MAIN, owners);
        view.draw(new Canvas(bitmap));
        check(findHit(render, ClickDrawingID.ID_CURSOR) >= 0, "restored viewport lost cursor");
        var adapter = render.getAdapter();
        render.updateCurrentTransX(-100);
        float historyX = render.getCurrentTransX();
        adapter.notifyDataSetChanged(ObserverArg.CONFIG_UPDATE);
        check(render.getCurrentTransX() == historyX, "indicator change reset the history viewport");
        view.draw(new Canvas(bitmap));
        render.onHighlight(100, 100);
        check(view.isHighlighting(), "highlight missing before detach");
        int before = view.updates;
        view.detachForProbe();
        check(!view.isHighlighting(), "detached View retained highlight");
        check(findHit(render, ClickDrawingID.ID_CURSOR) < 0, "detached View retained a click target");
        adapter.notifyDataSetChanged(ObserverArg.UPDATE);
        check(adapter.getLiveState() && view.updates == before, "detached View destroyed or observed the adapter");
        view.attachForProbe();
        adapter.notifyDataSetChanged(ObserverArg.UPDATE);
        check(view.updates == before + 1, "reattached View must observe each update exactly once");
    }

    private void verifyDelayedClick() throws Throwable {
        CountDownLatch done = new CountDownLatch(1);
        var failure = new java.util.concurrent.atomic.AtomicReference<Throwable>();
        runOnMainSync(() -> {
            try {
                int[] events = {0, 0};
                var view = new ChartView(getTargetContext()) {
                    @Override public void scrollToEnd() {
                        events[1]++;
                        super.scrollToEnd();
                    }
                };
                var render = (CandleRender) view.getRender();
                render.getAttribute().onSingleClickSelected = true;
                render.getAttribute().rightScrollOffset = 0f;
                CandleEntry item = new CandleEntry("", "", "", "", "", new Date(0));
                item.putIndex(IndexType.CANDLE, v(30), v(60), v(10), v(35));
                int[] count = {80};
                var adapter = new CandleAdapter() {
                    @Override public int getCount() { return count[0]; }
                    @Override public CandleEntry getItem(int i) { return item; }
                };
                view.setAdapter(adapter);
                var main = new MainModule();
                main.setEnable(true);
                var tags = new TagModule("main-tags", main.getViewport());
                tags.setEnable(true);
                tags.addAttachTag(TagType.LATEST_PRICE);
                tags.addDrawing(new CursorDrawing(ClickDrawingID.ID_CURSOR));
                render.addModule(main);
                render.addModule(tags);
                var canvas = new Canvas(Bitmap.createBitmap(360, 220, Bitmap.Config.ARGB_8888));
                layoutChart(view);
                view.onViewInit();
                view.draw(canvas);
                int hit = findHit(render, ClickDrawingID.ID_CURSOR);
                check(hit >= 0, "no target for delayed tap");
                view.setInteractiveHandler(new InteractiveHandler() {
                    @Override public boolean onSingleClick(int id, float x, float y) {
                        if (id == ClickDrawingID.ID_CURSOR) events[0]++;
                        return events[0] == 1;
                    }
                });
                adapter.notifyDataSetChanged(ObserverArg.REFRESH);
                tap(view, hit);
                item.putIndex(IndexType.CANDLE, v(30), v(60), v(10), v(50));
                adapter.notifyDataSetChanged(ObserverArg.REFRESH);
                view.draw(canvas);
                check(render.onClick(hit % 360, hit / 360) != ClickDrawingID.ID_CURSOR,
                        "price animation did not move the cursor off the tap coordinate");
                check(events[0] == 0, "tap bypassed delayed confirmation");
                Handler handler = new Handler(Looper.getMainLooper());
                handler.postDelayed(() -> {
                    try {
                        check(events[0] == 1 && events[1] == 0 && !render.isHighlight(),
                                "live refresh lost the tapped cursor or bypassed handler consumption");
                        int moved = findHit(render, ClickDrawingID.ID_CURSOR);
                        check(moved >= 0, "price animation removed the cursor");
                        tap(view, moved);
                        handler.postDelayed(() -> {
                            try {
                                check(events[0] == 2 && events[1] == 1 && !render.isHighlight(),
                                        "unconsumed price click did not return to the latest data");
                                tap(view, moved);
                                count[0] = 0;
                                view.draw(canvas);
                                check(findHit(render, ClickDrawingID.ID_CURSOR) < 0, "unready render retained a target");
                                count[0] = 80;
                                check(findHit(render, ClickDrawingID.ID_CURSOR) < 0, "data recovery reused old target");
                                view.draw(canvas);
                                check(findHit(render, ClickDrawingID.ID_CURSOR) >= 0, "new frame did not restore target");
                                handler.postDelayed(() -> {
                                    try {
                                        check(events[0] == 2 && events[1] == 1 && render.isHighlight(),
                                                "stale delayed target or selection fallback failed");
                                        render.resetChartModules();
                                        render.addModule(main);
                                        render.addModule(tags);
                                        view.onViewInit();
                                        check(findHit(render, ClickDrawingID.ID_CURSOR) < 0,
                                                "rebuilt modules retained old target");
                                        view.draw(canvas);
                                        int pending = findHit(render, ClickDrawingID.ID_CURSOR);
                                        check(pending >= 0, "no cursor before direct removal");
                                        tap(view, pending);
                                        check(tags.removeDrawing(CursorDrawing.class), "could not remove tapped cursor");
                                        handler.postDelayed(() -> {
                                            try {
                                                check(events[0] == 2 && events[1] == 1,
                                                        "removed cursor received a delayed click");
                                            } catch (Throwable t) { failure.set(t); }
                                            finally { done.countDown(); }
                                        }, 450);
                                    } catch (Throwable t) { failure.set(t); done.countDown(); }
                                }, 450);
                            } catch (Throwable t) { failure.set(t); done.countDown(); }
                        }, 450);
                    } catch (Throwable t) { failure.set(t); done.countDown(); }
                }, 450);
            } catch (Throwable t) { failure.set(t); done.countDown(); }
        });
        check(done.await(10, TimeUnit.SECONDS), "timed out waiting for tap confirmation");
        if (failure.get() != null) throw failure.get();
    }

    private static void layoutChart(ChartView view) {
        view.measure(View.MeasureSpec.makeMeasureSpec(360, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(220, View.MeasureSpec.EXACTLY));
        view.layout(0, 0, 360, 220);
    }

    private static void tap(ChartView view, int hit) {
        long t = SystemClock.uptimeMillis();
        int x = hit % 360, y = hit / 360;
        MotionEvent down = MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0);
        MotionEvent up = MotionEvent.obtain(t, t, MotionEvent.ACTION_UP, x, y, 0);
        try {
            check(view.dispatchTouchEvent(down), "chart did not accept the tap");
            view.dispatchTouchEvent(up);
        } finally {
            down.recycle();
            up.recycle();
        }
    }

    private static int fingerprint(Bitmap bitmap) {
        int hash = 1;
        for (int y = 0; y < bitmap.getHeight(); y++) {
            for (int x = 0; x < bitmap.getWidth(); x++) hash = 31 * hash + bitmap.getPixel(x, y);
        }
        return hash;
    }
}
