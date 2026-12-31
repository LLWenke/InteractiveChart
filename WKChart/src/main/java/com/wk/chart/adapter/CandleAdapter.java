package com.wk.chart.adapter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.wk.chart.calculate.CandleDataCalculate;
import com.wk.chart.compat.config.IndexBuildConfig;
import com.wk.chart.entry.CandleEntry;
import com.wk.chart.entry.ValueEntry;
import com.wk.chart.enumeration.IndexType;
import com.wk.chart.enumeration.PushType;
import com.wk.chart.enumeration.TimeType;
import com.wk.chart.formatter.ValueFormatter;
import com.wk.utils.DateUtils;
import com.wk.utils.NumberUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Date;
import java.util.List;

public class CandleAdapter extends AbsAdapter<CandleEntry, IndexBuildConfig> {
    private final CandleDataCalculate calculate;//数据计算类
    private TimeType timeType = null;//显示模式

    public CandleAdapter() {
        this(new IndexBuildConfig());
    }

    public CandleAdapter(IndexBuildConfig indexBuildConfig) {
        super(indexBuildConfig);
        this.calculate = new CandleDataCalculate();
    }

    public CandleAdapter(CandleAdapter adapter) {
        super(adapter);
        this.timeType = adapter.timeType;
        this.calculate = adapter.calculate;
    }

    /**
     * 获取时间类型
     */
    public @Nullable
    TimeType getTimeType() {
        return timeType;
    }

    /**
     * 是否需要加载数据
     *
     * @return true 需要  false 不需要
     */
    public boolean isNeedLoadData(@Nullable TimeType timeType) {
        return null == this.timeType || this.timeType != timeType || getCount() <= 0;
    }

    /**
     * 清空数据
     */
    @Override
    public synchronized void clearData() {
        timeType = null;
        super.clearData();
    }

    /**
     * 刷新数据
     */
    public synchronized void setData(TimeType type, List<CandleEntry> data) {
        if (null == type) return;
        stopAnimator();
        stopAsyTask();
        if (type == timeType) {
            super.updateData(data);
        } else {
            this.timeType = type;
            super.resetData(data);
        }
    }

    /**
     * 向头部添加一组数据
     */
    @Override
    public synchronized void addHeaderData(List<CandleEntry> data) {
        if (null == timeType) return;
        super.addHeaderData(data);
    }

    /**
     * 向尾部添加一组数据
     */
    @Override
    public synchronized void addFooterData(List<CandleEntry> data) {
        if (null == timeType) return;
        super.addFooterData(data);
    }

    /**
     * 数据推送
     */
    public PushType dataPush(CandleEntry data) {
        if (null == data || null == timeType || getCount() == 0) {
            return PushType.INVALID;
        }
        Date endDate = data.getTime();
        if (null == endDate) {
            return PushType.INVALID;
        }
        PushType pushType = getPushType(endDate);
        switch (pushType) {
            case UPDATE://修改
                changeItem(getLastPosition(), data);
                break;
            case ADD://添加
                addFooterData(data);
                break;
        }
        return pushType;
    }

    @Override
    public void changeItem(int position, CandleEntry data) {
        if (null == timeType) return;
        CandleEntry entry = getItem(position);
        if (null == entry) return;
        data.setMarkerPointType(entry.getMarkerPointType());
        super.changeItem(position, data);
    }

    /**
     * 判断数据是更新还是追加
     */
    private PushType getPushType(Date endDate) {
        long diff = getDateDiff(getItem(getLastPosition()).getTime(), endDate);
        if (null == timeType || diff < 0) {
            return PushType.INVALID;//无效
        } else if (diff < timeType.value()) {
            return PushType.UPDATE;//修改
        } else if (diff == timeType.value()) {
            return PushType.ADD;//添加
        } else {
            return PushType.INTERMITTENT;//间断
        }
    }

    /**
     * 获取时间间隔
     */
    private long getDateDiff(Date startDate, Date endDate) {
        if (null == timeType) {
            return -1;
        } else if (timeType == TimeType.MONTH) {//月
            return DateUtils.getMonthDiff(startDate, endDate);
        } else {
            return DateUtils.getDateDiff(startDate, endDate, timeType.msec());
        }
    }

    /**
     * 构建数据
     */
    @Override
    void buildData(@NonNull IndexBuildConfig buildConfig, @NonNull List<CandleEntry> data, int startPosition) {
        //构建指标配置参数
        buildConfig.buildIndexFlags(getValueFormatter());
        //构建时间数据
        buildTimeText(data, startPosition);
        //构建蜡烛数据
        buildCandleData(data, startPosition);
        //构建交易量数据
        buildVolumeData(data, startPosition);
        //计算 MA EMA MACD BOLL SAR RSI KDJ WR 指标
        calculate.calculateCandleMA(data, buildConfig, getValueFormatter(), getScale(), startPosition);
        calculate.calculateVolumeMA(data, buildConfig, getValueFormatter(), getScale(), startPosition);
        calculate.calculateEMA(data, buildConfig, getValueFormatter(), getScale(), startPosition);
        calculate.calculateMACD(data, buildConfig, getValueFormatter(), getScale(), startPosition);
        calculate.calculateBOLL(data, buildConfig, getValueFormatter(), getScale(), startPosition);
        calculate.calculateSAR(data, buildConfig, getValueFormatter(), getScale(), startPosition);
        calculate.calculateAVL(data, buildConfig, getValueFormatter(), getScale(), startPosition);
        calculate.calculateRSI(data, buildConfig, getValueFormatter(), getScale(), startPosition);
        calculate.calculateKDJ(data, buildConfig, getValueFormatter(), getScale(), startPosition);
        calculate.calculateWR(data, buildConfig, getValueFormatter(), getScale(), startPosition);
    }

    @Override
    boolean supportsAnimation() {
        return true;
    }

    /**
     * 构建蜡烛数据
     */
    private void buildCandleData(@NonNull List<CandleEntry> data, int startPosition) {
        ValueFormatter formatter = getValueFormatter();
        int quoteScale = getScale().getQuoteScale();
        int quantifyScale = getScale().getQuantifyScale();
        for (int i = startPosition, z = data.size(); i < z; i++) {
            CandleEntry item = data.get(i);
            BigDecimal openValue = NumberUtils.parseBigDecimal(item.getOpen(), quoteScale);
            BigDecimal closeValue = NumberUtils.parseBigDecimal(item.getClose(), quoteScale);
            BigDecimal highValue = NumberUtils.parseBigDecimal(item.getHigh(), quoteScale);
            BigDecimal lowValue = NumberUtils.parseBigDecimal(item.getLow(), quoteScale);
            BigDecimal changeAmountValue = closeValue.subtract(openValue);
            BigDecimal changeRateValue = changeAmountValue.multiply(NumberUtils.parseBigDecimal("100")).divide(
                    openValue.compareTo(BigDecimal.ZERO) == 0 ? BigDecimal.ONE : openValue, quantifyScale, RoundingMode.DOWN);
            String direction = openValue.compareTo(closeValue) > 0 ? "" : "+";
            ValueEntry[] entryArray = new ValueEntry[6];
            entryArray[0] = new ValueEntry(openValue.doubleValue()).formatFixed(formatter, quoteScale);
            entryArray[1] = new ValueEntry(highValue.doubleValue()).formatFixed(formatter, quoteScale);
            entryArray[2] = new ValueEntry(lowValue.doubleValue()).formatFixed(formatter, quoteScale);
            entryArray[3] = new ValueEntry(closeValue.doubleValue()).formatFixed(formatter, quoteScale);
            entryArray[4] = new ValueEntry(changeAmountValue.doubleValue()).formatFixedSign(formatter, direction, quoteScale);
            entryArray[5] = new ValueEntry(changeRateValue.doubleValue()).formatFixedSign(formatter, direction, quantifyScale);
            entryArray[5].valueFormat += "%";
            item.putIndex(IndexType.CANDLE, entryArray);
        }
    }

    /**
     * 构建交易量数据
     */
    private void buildVolumeData(@NonNull List<CandleEntry> data, int startPosition) {
        ValueFormatter formatter = getValueFormatter();
        int quantifyScale = getScale().getQuantifyScale();
        for (int i = startPosition, z = data.size(); i < z; i++) {
            CandleEntry item = data.get(i);
            BigDecimal volumeValue = NumberUtils.parseBigDecimal(item.getVolume(), quantifyScale);
            ValueEntry entry = new ValueEntry(volumeValue.doubleValue()).formatUnit(formatter, quantifyScale);
            item.putIndex(IndexType.VOLUME, entry);
        }
    }

    /**
     * 构建时间数据
     */
    private void buildTimeText(@NonNull List<CandleEntry> data, int startPosition) {
        for (int i = startPosition, z = data.size(); i < z; i++) {
            if (null == timeType) break;
            data.get(i).buildTimeText(timeType, getDateFormatter());
        }
    }
}
