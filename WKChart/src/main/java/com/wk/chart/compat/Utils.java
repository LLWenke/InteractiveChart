package com.wk.chart.compat;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.text.TextPaint;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.Size;

import com.wk.chart.entry.IndexConfigEntry;
import com.wk.chart.enumeration.IndexType;
import com.wk.chart.formatter.ValueFormatter;

import java.util.Collection;

public class Utils {

    private Utils() {
    }

    /** 判断指标是否使用行情价格坐标。 */
    public static boolean isPriceIndex(@IndexType int type) {
        return type == IndexType.CANDLE || type == IndexType.CANDLE_AVERAGE
                || type == IndexType.OHLC || usesClosePrice(type);
    }

    /** 分时、折线和面积图以收盘价确定价格范围和锚点。 */
    public static boolean usesClosePrice(@IndexType int type) {
        return type == IndexType.TIME_LINE || type == IndexType.LINE || type == IndexType.AREA;
    }

    /**
     * 根据手机的分辨率从 dp 的单位 转成为 px(像素)
     */
    public static int dp2px(Context context, float dpValue) {
        final float scale = context.getResources().getDisplayMetrics().density;
        return (int) (dpValue * scale + 0.5f);
    }

    /**
     * 根据手机的分辨率从 px(像素) 的单位 转成为 dp
     */
    public static int px2dp(Context context, float pxValue) {
        final float scale = context.getResources().getDisplayMetrics().density;
        return (int) (pxValue / scale + 0.5f);
    }

    /**
     * 将sp值转换为px值，保证文字大小不变
     */
    public static int sp2px(Context context, float spValue) {
        final float fontScale = context.getResources().getDisplayMetrics().scaledDensity;
        return (int) (spValue * fontScale + 0.5f);
    }

    /**
     * 检查集合是否为null或者Empty
     */
    public static boolean listIsEmpty(Collection<?> data) {
        return null == data || data.isEmpty();
    }

    /**
     * 检查x y是否包含在opt数组中
     * (opt.length 必须为4)
     */
    public static boolean contains(@NonNull @Size(value = 4) float[] opt, float x, float y) {
        if (opt.length < 4) {
            return false;
        }
        return opt[0] < opt[2] && opt[1] < opt[3]  // check for empty first
                && x >= opt[0] && x < opt[2] && y >= opt[1] && y < opt[3];
    }

    /**
     * 计算文字实际占用区域
     *
     * @param measurePaint 计算用文字的画笔
     * @param rect         计算后的矩形（此矩形位文字的实际占用区域）
     * @return 占用区域
     */
    public static Rect measureTextArea(TextPaint measurePaint, Rect rect) {
        return measureTextArea(measurePaint, rect, "9");
    }

    /**
     * 计算文字实际占用区域
     *
     * @param measurePaint 计算用文字的画笔
     * @param rect         计算后的矩形（此矩形位文字的实际占用区域）
     * @param text         文字
     * @return 占用区域
     */
    public static Rect measureTextArea(TextPaint measurePaint, Rect rect, String text) {
        if (TextUtils.isEmpty(text)) {
            rect.setEmpty();
        } else {
            measurePaint.getTextBounds(text, 0, text.length(), rect);
        }
        return rect;
    }

    /**
     * 对rgb色彩加入透明度
     *
     * @param baseColor 基色
     * @param alpha     透明度，取值范围 0.0f -- 1.0f.
     * @return a color with alpha made from base color
     */
    public static int getColorWithAlpha(int baseColor, float alpha) {
        int a = Math.min(255, Math.max(0, (int) (alpha * 255))) << 24;
        int rgb = 0x00ffffff & baseColor;
        return a + rgb;
    }

    /**
     * 替换占位符
     *
     * @param str         源字符串
     * @param formatter   值格式化器
     * @param scale       精度
     * @param flagEntries flag数组，用于将其中flag替换到对应的占位符上
     */
    public static String replacePlaceholder(@NonNull String str, ValueFormatter formatter, int scale, IndexConfigEntry.FlagEntry... flagEntries) {
        if (null == flagEntries) {
            return str;
        }
        //占位符
        String placeholder = "#";
        if (!str.contains(placeholder)) {
            return str;
        }
        for (IndexConfigEntry.FlagEntry value : flagEntries) {
            str = str.replaceFirst(placeholder, null == formatter ? String.valueOf(value.getFlag())
                    : formatter.formatFixedStripTrailingZeros(value.getFlag(), scale));
        }
        return str;
    }

    /**
     * Drawable转换成一个Bitmap
     *
     * @param drawable drawable对象
     * @return Bitmap
     */
    public static @Nullable
    Bitmap drawableToBitmap(Drawable drawable) {
        if (null == drawable) return null;
        Bitmap bitmap = Bitmap.createBitmap(drawable.getIntrinsicWidth(),
                drawable.getIntrinsicHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        drawable.setBounds(0, 0, drawable.getIntrinsicWidth(), drawable.getIntrinsicHeight());
        drawable.draw(canvas);
        return bitmap;
    }
}
