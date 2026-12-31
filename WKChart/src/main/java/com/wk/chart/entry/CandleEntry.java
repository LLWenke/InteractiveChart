package com.wk.chart.entry;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.wk.chart.enumeration.IndexType;
import com.wk.chart.enumeration.OrderMarkingTagType;
import com.wk.chart.enumeration.TimeType;
import com.wk.chart.formatter.DateFormatter;

import java.util.Date;

/**
 * <p>蜡烛图数据类</p>
 * 尚未构建的行情指标通过便捷取值方法返回 NaN 和空文本。
 */
public class CandleEntry extends IndexEntry {
    private final String open;// 开盘价
    private final String high;// 最高价
    private final String low;// 最低价
    private final String close;// 收盘价
    private final String volume;// 交易量
    private String timeText; // 时间显示文本（正常）
    private String shortTimeText; // 时间显示文本（简短）
    private int markerPointType = OrderMarkingTagType.NORMAL; // 标记点类型

    /**
     * 自定义 K 线图用的数据
     *
     * @param open   开盘价
     * @param high   最高价
     * @param low    最低价
     * @param close  收盘价
     * @param volume 量
     * @param time   时间
     */
    public CandleEntry(
            String open,
            String high,
            String low,
            String close,
            String volume,
            @NonNull Date time
    ) {
        super(time);
        this.open = open;
        this.high = high;
        this.low = low;
        this.close = close;
        this.volume = volume;
        this.timeText = "";
        this.shortTimeText = "";
    }

    /**
     * 构建时间显示文字
     *
     * @param timeType  时间类型
     * @param formatter 日期格式化工具
     */
    public void buildTimeText(@NonNull TimeType timeType, @NonNull DateFormatter formatter) {
        this.shortTimeText = formatter.formatDateToString(getTime(), timeType.pattern());
        this.timeText = formatter.formatDateToString(getTime(), TimeType.MONTH.pattern());
    }

    public @OrderMarkingTagType
    int getMarkerPointType() {
        return markerPointType;
    }

    public void setMarkerPointType(@OrderMarkingTagType int markerPointType) {
        this.markerPointType = markerPointType;
    }

    public String getShortTimeText() {
        return shortTimeText;
    }

    public String getTimeText() {
        return timeText;
    }

    public String getOpen() {
        return open;
    }

    public String getHigh() {
        return high;
    }

    public String getLow() {
        return low;
    }

    public String getClose() {
        return close;
    }

    public String getVolume() {
        return volume;
    }

    public ValueEntry getOpenValue() {
        return getValue(IndexType.CANDLE, 0);
    }

    public ValueEntry getHighValue() {
        return getValue(IndexType.CANDLE, 1);
    }

    public ValueEntry getLowValue() {
        return getValue(IndexType.CANDLE, 2);
    }

    public ValueEntry getCloseValue() {
        return getValue(IndexType.CANDLE, 3);
    }

    public ValueEntry getChangeAmountValue() {
        return getValue(IndexType.CANDLE, 4);
    }

    public ValueEntry getChangeRateValue() {
        return getValue(IndexType.CANDLE, 5);
    }

    public ValueEntry getVolumeValue() {
        return getValue(IndexType.VOLUME, 0);
    }

    public @Nullable ValueEntry findCloseValue() {
        return getIndexValue(IndexType.CANDLE, 3);
    }

    /** 返回完整的开、高、低、收四项所在的原指标数组，不复制。 */
    public @Nullable ValueEntry[] getOhlcValues() {
        ValueEntry[] values = getIndex(IndexType.CANDLE);
        return values != null && values.length >= 4
                && values[0] != null && values[1] != null && values[2] != null && values[3] != null ? values : null;
    }

    private @NonNull ValueEntry getValue(@IndexType int indexType, int position) {
        ValueEntry value = getIndexValue(indexType, position);
        if (value != null) return value;
        // 保持便捷 getter 的非空契约。缺项不当作零，也不共享可变的 ValueEntry。
        ValueEntry missing = new ValueEntry(Double.NaN);
        missing.valueFormat = "";
        return missing;
    }

    @NonNull
    @Override
    public String toString() {
        return "\nCandleEntry{" +
                "open=" + getOpen() +
                ", high=" + getHigh() +
                ", low=" + getLow() +
                ", close=" + getClose() +
                ", volume=" + getVolume() +
                ", time=" + getTime() +
                '}';
    }
}
