package com.wk.chart.drawing.timeLine;


import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.RadialGradient;
import android.graphics.Shader;

import com.wk.chart.adapter.CandleAdapter;
import com.wk.chart.compat.Utils;
import com.wk.chart.compat.attribute.CandleAttribute;
import com.wk.chart.drawing.base.IndexDrawing;
import com.wk.chart.drawing.base.PathGeometry;
import com.wk.chart.interfaces.DrawingOutlineProvider;
import com.wk.chart.entry.CandleEntry;
import com.wk.chart.enumeration.IndexType;
import com.wk.chart.module.MainModule;
import com.wk.chart.render.CandleRender;

/**
 * <p>呼吸灯组件</p>
 */
public class BreathingLampDrawing extends IndexDrawing<CandleRender, MainModule> implements DrawingOutlineProvider {
    private CandleAttribute attribute;//配置文件
    private final Paint lampPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int[] lampShaderColor = new int[4];
    private final float[] lampShaderColorBuffer = new float[4];
    private final float[] points = new float[2];
    private float shaderSize, drawnRadius;
    private Path queryPath;
    private PathGeometry geometry;
    private long time = 0;

    public BreathingLampDrawing() {
        super(IndexType.TIME_LINE);
    }

    @Override
    public void onInit(CandleRender render, MainModule chartModule) {
        super.onInit(render, chartModule);
        this.attribute = render.getAttribute();
        lampPaint.setStyle(Paint.Style.FILL);
        float breathingLampSize = attribute.breathingLampRadius * 3f;
        shaderSize = breathingLampSize - attribute.breathingLampRadius;
        lampShaderColor[0] = attribute.breathingLampColor;
        lampShaderColor[1] = attribute.breathingLampColor;
        lampShaderColor[2] = Utils.getColorWithAlpha(attribute.breathingLampColor, attribute.shaderBeginColorAlpha);
        lampShaderColor[3] = Utils.getColorWithAlpha(attribute.breathingLampColor, 0.05f);
        lampShaderColorBuffer[0] = 0f;
        lampShaderColorBuffer[1] = attribute.breathingLampRadius / breathingLampSize;
        lampShaderColorBuffer[2] = lampShaderColorBuffer[1];
        lampShaderColorBuffer[3] = 1f;
        if (breathingLampSize > 0f) {
            lampPaint.setShader(new RadialGradient(0f, 0f, breathingLampSize, lampShaderColor,
                    lampShaderColorBuffer, Shader.TileMode.MIRROR));
        }
    }

    @Override
    public void onDraw(Canvas canvas, int begin, int end, float[] extremum) {
        if (attribute.breathingLampRadius <= 0f || !mapCenter()) return;
        float size = attribute.breathingLampRadius;
        float interval = attribute.breathingLampAutoTwinkleInterval;
        long currentTime = System.currentTimeMillis();
        float fraction = interval > 0f ? (currentTime - time) / interval : 0f;
        if (fraction >= 1f) {
            time = currentTime;
            fraction = 0;
        }
        //区分动画执行区间计算出对应的阴影大小（前半部分/后半部分）
        size += shaderSize * (fraction > 0.5f ? ((1f - fraction) * 2f) : (fraction * 2f));
        canvas.save();
        canvas.translate(points[0], points[1]);
        canvas.drawCircle(0f, 0f, size, lampPaint);
        canvas.restore();
        drawnRadius = size;
        markGeometryDrawn();
        if (interval > 0) startAutoTwinkle();
    }

    private boolean mapCenter() {
        int index = render.getAdapter().getLastPosition();
        CandleEntry entry = render.getAdapter().getItem(index);
        var close = entry.findCloseValue();
        if (close == null) return false;
        points[0] = index + 0.5f;
        points[1] = (float) close.value;
        render.mapPoints(chartModule.getMatrix(), points);
        return points[0] <= viewRect.width();
    }

    @Override
    public boolean visitGeometry(RectF area, Visitor visitor) {
        if (!isDrawnGeometryReady() || !mapCenter()) return true;
        if (geometry == null) {
            geometry = new PathGeometry();
            queryPath = new Path();
        }
        queryPath.rewind();
        queryPath.addCircle(points[0], points[1], drawnRadius, Path.Direction.CW);
        return geometry.visit(queryPath, null, null, area, visitor);
    }

    /**
     * 启动自动闪烁
     */
    private void startAutoTwinkle() {
        CandleAdapter adapter = render.getAdapter();
        if (null != adapter && adapter.getLiveState()) {
            adapter.animationRefresh();
        }
    }
}
