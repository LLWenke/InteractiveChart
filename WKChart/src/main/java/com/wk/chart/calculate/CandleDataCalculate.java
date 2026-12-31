package com.wk.chart.calculate;

import androidx.annotation.NonNull;

import com.wk.chart.compat.config.IndexBuildConfig;
import com.wk.chart.entry.CandleEntry;
import com.wk.chart.entry.IndexConfigEntry;
import com.wk.chart.entry.ScaleEntry;
import com.wk.chart.entry.ValueEntry;
import com.wk.chart.enumeration.IndexType;
import com.wk.chart.formatter.ValueFormatter;

import org.jetbrains.annotations.NotNull;

import java.util.List;

public class CandleDataCalculate {
    private final CalculationCache calculationCache = new CalculationCache();//计算结果缓存类

    /**
     * 计算 MA
     */
    public void calculateCandleMA(
            @NonNull List<CandleEntry> data,
            @NonNull IndexBuildConfig indicatorConfig,
            @NonNull ValueFormatter formatter,
            @NotNull ScaleEntry scale,
            int startPosition
    ) {
        IndexConfigEntry candleIndicatorTag = indicatorConfig.getIndexTags(IndexType.CANDLE_MA);
        int candleIndicatorCount = null == candleIndicatorTag ? 0 : candleIndicatorTag.getFlagEntries().length;
        double[] candleMA;
        if (startPosition == 0) {
            candleMA = new double[candleIndicatorCount];
        } else {
            candleMA = null == calculationCache.candleMA ? new double[candleIndicatorCount] : calculationCache.candleMA.clone();
        }
        for (int i = startPosition, z = data.size(); i < z; i++) {
            CandleEntry entry = data.get(i);
            //计算蜡烛图MA值
            ValueEntry[] candleValues = new ValueEntry[candleIndicatorCount];
            for (int j = 0; j < candleIndicatorCount; j++) {
                candleMA[j] += entry.getCloseValue().value;
                int flag = (int) candleIndicatorTag.getFlagEntries()[j].getFlag();
                int startIndex = flag - 1;
                if (i > startIndex) {
                    candleMA[j] -= data.get(i - flag).getCloseValue().value;
                    candleValues[j] = new ValueEntry(candleMA[j] / flag).formatFixed(formatter, scale.getQuoteScale());
                } else if (i == startIndex) {
                    candleValues[j] = new ValueEntry(candleMA[j] / flag).formatFixed(formatter, scale.getQuoteScale());
                }
            }
            //存储此次计算结果
            entry.putIndex(IndexType.CANDLE_MA, candleValues);
            //将倒数第二次的计算结果缓存
            if (i == z - 2) {
                this.calculationCache.candleMA = candleMA.clone();
            }
        }
    }

    /**
     * 计算成交量 MA
     */
    public void calculateVolumeMA(
            @NonNull List<CandleEntry> data,
            @NonNull IndexBuildConfig indicatorConfig,
            @NonNull ValueFormatter formatter,
            @NotNull ScaleEntry scale,
            int startPosition
    ) {
        IndexConfigEntry volumeIndicatorTag = indicatorConfig.getIndexTags(IndexType.VOLUME_MA);
        int volumeIndicatorCount = null == volumeIndicatorTag ? 0 : volumeIndicatorTag.getFlagEntries().length;
        double[] volumeMA;
        if (startPosition == 0) {
            volumeMA = new double[volumeIndicatorCount];
        } else {
            volumeMA = null == calculationCache.volumeMA ? new double[volumeIndicatorCount] : calculationCache.volumeMA.clone();
        }
        for (int i = startPosition, z = data.size(); i < z; i++) {
            CandleEntry entry = data.get(i);
            ValueEntry[] volumeValues = new ValueEntry[volumeIndicatorCount];
            for (int j = 0; j < volumeIndicatorCount; j++) {
                volumeMA[j] += entry.getVolumeValue().value;
                int flag = (int) volumeIndicatorTag.getFlagEntries()[j].getFlag();
                int startIndex = flag - 1;
                if (i > startIndex) {
                    volumeMA[j] -= data.get(i - flag).getVolumeValue().value;
                    volumeValues[j] = new ValueEntry(volumeMA[j] / flag).formatUnit(formatter, 2);
                } else if (i == startIndex) {
                    volumeValues[j] = new ValueEntry(volumeMA[j] / flag).formatUnit(formatter, 2);
                }
            }
            entry.putIndex(IndexType.VOLUME_MA, volumeValues);
            if (i == z - 2) {
                this.calculationCache.volumeMA = volumeMA.clone();
            }
        }
    }

    /**
     * 计算 EMA
     * 计算公式为：EMA(今日) = (今日收盘价 - 昨日EMA) × (2/(N+1)) + 昨日EMA‌，其中N为计算周期，平滑系数通过2/(N+1)确定
     */
    public void calculateEMA(
            @NonNull List<CandleEntry> data,
            @NonNull IndexBuildConfig indicatorConfig,
            @NonNull ValueFormatter formatter,
            @NotNull ScaleEntry scale,
            int startPosition
    ) {
        IndexConfigEntry indicatorTag = indicatorConfig.getIndexTags(IndexType.EMA);
        int indicatorCount = null == indicatorTag ? 0 : indicatorTag.getFlagEntries().length;
        double[] ema;
        if (startPosition == 0) {
            ema = new double[indicatorCount];
        } else {
            ema = null == calculationCache.ema ? new double[indicatorCount] : calculationCache.ema.clone();
        }
        //计算蜡烛图EMA值
        for (int i = startPosition, z = data.size(); i < z; i++) {
            CandleEntry entry = data.get(i);
            ValueEntry[] values = new ValueEntry[indicatorCount];
            for (int j = 0; j < indicatorCount; j++) {
                int flag = (int) indicatorTag.getFlagEntries()[j].getFlag();
                int startIndex = flag - 1;
                if (i > startIndex) {
                    ema[j] = (entry.getCloseValue().value - ema[j]) * (2d / (flag + 1)) + ema[j];
                    values[j] = new ValueEntry(ema[j]).formatFixed(formatter, scale.getQuoteScale());
                } else if (i == startIndex) {
                    ema[j] = entry.getCloseValue().value;
                    values[j] = new ValueEntry(ema[j]).formatFixed(formatter, scale.getQuoteScale());
                }
            }
            //存储此次计算结果
            entry.putIndex(IndexType.EMA, values);
            //将倒数第二次的计算结果缓存
            if (i == z - 2) {
                this.calculationCache.ema = ema.clone();
            }
        }
    }

    /**
     * BOLL(n)计算公式：
     * MA=n日内的收盘价之和÷n。
     * MD=n日的平方根（C－MA）的两次方之和除以n
     * MB=n日的MA
     * UP=MB+p×MD
     * DN=MB－p×MD
     * p为参数，可根据股票的特性来做相应的调整，一般默认为2
     *
     * @param data 数据集合
     */
    public void calculateBOLL(
            @NonNull List<CandleEntry> data,
            @NonNull IndexBuildConfig indicatorConfig,
            @NonNull ValueFormatter formatter,
            @NotNull ScaleEntry scale,
            int startPosition
    ) {
        IndexConfigEntry indicatorTag = indicatorConfig.getIndexTags(IndexType.BOLL);
        if (null == indicatorTag || indicatorTag.getFlagEntries().length < 2) return;
        int n = (int) indicatorTag.getFlagEntries()[0].getFlag();
        int p = (int) indicatorTag.getFlagEntries()[1].getFlag();
        double bollMA = startPosition == 0 ? 0 : calculationCache.bollMA;
        int position = n - 1;
        for (int i = startPosition, z = data.size(); i < z; i++) {
            CandleEntry entry = data.get(i);
            bollMA += entry.getCloseValue().value;
            if (i >= position) {
                if (i > position) {
                    bollMA -= data.get(i - n).getCloseValue().value;
                }
                //n日MA
                double maValue = bollMA / n;
                double md = 0;
                for (int j = i - position; j <= i; j++) {
                    //n日
                    double value = data.get(j).getCloseValue().value - maValue;
                    md += value * value;
                }
                md = md / n;
                md = Math.sqrt(md);
                double up = maValue + p * md;//上轨线
                double dn = maValue - p * md;//下轨线
                //精度恢复运算
                ValueEntry[] bollValues = new ValueEntry[3];
                bollValues[0] = new ValueEntry(up).formatFixed(formatter, scale.getQuoteScale());
                bollValues[1] = new ValueEntry(maValue).formatFixed(formatter, scale.getQuoteScale());
                bollValues[2] = new ValueEntry(dn).formatFixed(formatter, scale.getQuoteScale());
                //存储此次计算结果
                entry.putIndex(IndexType.BOLL, bollValues);
            }
            //将倒数第二次的计算结果缓存
            if (i == z - 2) {
                this.calculationCache.bollMA = bollMA;
            }
        }
    }

    /**
     * 计算 SAR
     * SAR（i）= SAR（i-1）+（EP（i-1）- SAR（i-1））× AF（i）
     * SAR(N,SELL,M),N为计算周期,S为步长,M为极值
     * SAR(0.02,0.02,0.2)表示计算4日抛物转向，步长为2%，极限值为20%
     *
     * @param data 数据集合
     */
    public void calculateSAR(
            @NonNull List<CandleEntry> data,
            @NonNull IndexBuildConfig indicatorConfig,
            @NonNull ValueFormatter formatter,
            @NotNull ScaleEntry scale,
            int startPosition
    ) {
        IndexConfigEntry indicatorTag = indicatorConfig.getIndexTags(IndexType.SAR);
        if (null == indicatorTag || indicatorTag.getFlagEntries().length < 3) return;
        double start = indicatorTag.getFlagEntries()[0].getFlag();
        double increment = indicatorTag.getFlagEntries()[1].getFlag();
        double max = indicatorTag.getFlagEntries()[2].getFlag();
        double af;
        double sar, ep;
        boolean upTrend;
        if (startPosition == 0) {
            ep = 0;
            af = 0;
            sar = 0;
            upTrend = true;
        } else {
            ep = calculationCache.ep;
            af = calculationCache.af;
            sar = calculationCache.sar;
            upTrend = calculationCache.upTrend;
        }
        for (int i = startPosition, z = data.size(); i < z; i++) {
            CandleEntry entry = data.get(i);
            double high = entry.getHighValue().value;
            double low = entry.getLowValue().value;
            if (i == 0) {
                // 用第2根K线的收盘来确定第1根的初始趋势，
                // 再据此初始化第1根的 SAR/EP（否则第二根很容易出现明显偏差）
                if (z >= 2) {
                    double close0 = entry.getCloseValue().value;
                    double close1 = data.get(1).getCloseValue().value;
                    upTrend = close1 >= close0;
                    sar = upTrend ? low : high;
                    ep = upTrend ? high : low;
                } else {
                    // 兜底：只有一根K线时无法判定趋势
                    sar = low;
                    ep = high;
                }
                af = start;
            } else {
                CandleEntry prev = data.get(i - 1);
                double prevHigh = prev.getHighValue().value;
                double prevLow = prev.getLowValue().value;
                double prevSAR = sar;
                if (i == 1) {
                    // 第2根K线：使用递推公式计算 SAR
                    if (upTrend) {
                        sar = prevSAR + af * (ep - prevSAR);
                        // 先检查是否反转（不考虑边界限制）
                        if (low < sar) {
                            upTrend = false;
                            sar = ep; // 反转时 SAR=前一趋势EP
                            // i==1 只有一根历史可用于边界限制
                            sar = Math.max(sar, prevHigh);
                            ep = low;
                            af = start;
                        } else {
                            // 未反转：更新EP/AF
                            if (high > ep) {
                                ep = high;
                                af = Math.min(af + increment, max);
                            }
                            // i==1：边界限制只能参考上一根
                            sar = Math.min(sar, prevLow);
                        }
                    } else {
                        sar = prevSAR - af * (prevSAR - ep);
                        // 先检查是否反转（不考虑边界限制）
                        if (high > sar) {
                            upTrend = true;
                            sar = ep; // 反转时 SAR=前一趋势EP
                            // i==1 只有一根历史可用于边界限制
                            sar = Math.min(sar, prevLow);
                            ep = high;
                            af = start;
                        } else {
                            // 未反转：更新EP/AF
                            if (low < ep) {
                                ep = low;
                                af = Math.min(af + increment, max);
                            }
                            // i==1：边界限制只能参考上一根
                            sar = Math.max(sar, prevHigh);
                        }
                    }
                } else {
                    // 标准 SAR 计算
                    if (upTrend) {
                        sar = prevSAR + af * (ep - prevSAR);
                        // 先检查是否反转（使用计算出的 SAR，不考虑边界限制）
                        if (low < sar) {
                            // 趋势反转：上升转下降
                            upTrend = false;
                            // 反转时 SAR 设置为前一个 EP（上升趋势的最高点）
                            sar = ep;
                            // 应用下降趋势的边界限制：SAR 不能低于前两根 K 线的最高点
                            double maxHigh = Math.max(prevHigh, data.get(i - 2).getHighValue().value);
                            sar = Math.max(sar, maxHigh);
                            // 设置新的 EP 为当前 bar 的最低点
                            ep = low;
                            af = start;
                        } else {
                            // 没有反转，先更新极端点 EP（如果当前 high 超过前一个 EP）
                            if (high > ep) {
                                ep = high;
                                af = Math.min(af + increment, max);
                            }
                            // 然后应用上升趋势的边界限制：SAR 不能高于前两根 K 线的最低点
                            double minLow = Math.min(prevLow, data.get(i - 2).getLowValue().value);
                            sar = Math.min(sar, minLow);
                        }
                    } else {
                        sar = prevSAR - af * (prevSAR - ep);
                        // 先检查是否反转（使用计算出的 SAR，不考虑边界限制）
                        if (high > sar) {
                            // 趋势反转：下降转上升
                            upTrend = true;
                            // 反转时 SAR 设置为前一个 EP（下降趋势的最低点）
                            sar = ep;
                            // 应用上升趋势的边界限制：SAR 不能高于前两根 K 线的最低点
                            double minLow = Math.min(prevLow, data.get(i - 2).getLowValue().value);
                            sar = Math.min(sar, minLow);
                            // 设置新的 EP 为当前 bar 的最高点
                            ep = high;
                            af = start;
                        } else {
                            // 没有反转，先更新极端点 EP（如果当前 low 低于前一个 EP）
                            if (low < ep) {
                                ep = low;
                                af = Math.min(af + increment, max);
                            }
                            // 然后应用下降趋势的边界限制：SAR 不能低于前两根 K 线的最高点
                            double maxHigh = Math.max(prevHigh, data.get(i - 2).getHighValue().value);
                            sar = Math.max(sar, maxHigh);
                        }
                    }
                }
            }
            //精度恢复运算
            ValueEntry[] sarValues = new ValueEntry[1];
            sarValues[0] = new ValueEntry(sar).formatFixed(formatter, scale.getQuoteScale());
            //存储此次计算结果
            entry.putIndex(IndexType.SAR, sarValues);
            //将倒数第二次的计算结果缓存
            if (i == z - 2) {
                calculationCache.ep = ep;
                calculationCache.af = af;
                calculationCache.sar = sar;
                calculationCache.upTrend = upTrend;
            }
        }
    }

    /**
     * 计算 AVL（Average Line）
     * AVL = (Open + High + Low + Close) / 4
     *
     * @param data 数据集合
     */
    public void calculateAVL(@NonNull List<CandleEntry> data,
                             @NonNull IndexBuildConfig indicatorConfig,
                             @NonNull ValueFormatter formatter,
                             @NotNull ScaleEntry scale,
                             int startPosition
    ) {
        IndexConfigEntry indicatorTag = indicatorConfig.getIndexTags(IndexType.AVL);
        if (null == indicatorTag) return;
        for (int i = startPosition, z = data.size(); i < z; i++) {
            CandleEntry entry = data.get(i);
            ValueEntry avlValue = new ValueEntry((entry.getOpenValue().value
                    + entry.getHighValue().value
                    + entry.getLowValue().value
                    + entry.getCloseValue().value) / 4f)
                    .formatFixed(formatter, scale.getQuoteScale());
            entry.putIndex(IndexType.AVL, avlValue);
        }
    }

    /**
     * MACD(s,l,m)，一般取MACD(12,26,9)。
     * `EMAx=((x-1)/(x+1.0)*前一日EMA)+2.0/(x+1)*今日收盘价`;其中第一日的EMA是当日的收盘价。
     * `EMA12=(11/13.0)*[前一日EMA12]+2.0/13*[今日quotes.c]`
     * `EMA26=(25/27.0)*[前一日EMA26]+2.0/27*[今日quotes.c]`
     * DIF:`DIF=EMA12-EMA26`
     * DEA:`DEA=8/10.0*(前一日的DEA)+2/10.0*今日DIF`
     * MACD:`2*(DIF-DEA)`
     *
     * @param data 数据集合
     */
    public void calculateMACD(
            @NonNull List<CandleEntry> data,
            @NonNull IndexBuildConfig indicatorConfig,
            @NonNull ValueFormatter formatter,
            @NotNull ScaleEntry scale,
            int startPosition
    ) {
        IndexConfigEntry indicatorTag = indicatorConfig.getIndexTags(IndexType.MACD);
        if (null == indicatorTag || indicatorTag.getFlagEntries().length < 3) return;
        int s = (int) indicatorTag.getFlagEntries()[0].getFlag();
        int l = (int) indicatorTag.getFlagEntries()[1].getFlag();
        int m = (int) indicatorTag.getFlagEntries()[2].getFlag();
        double ema_s, ema_l, dea;
        if (startPosition == 0) {
            ema_s = 0;
            ema_l = 0;
            dea = 0;
        } else {
            ema_s = calculationCache.emaS;
            ema_l = calculationCache.emaL;
            dea = calculationCache.dea;
        }
        int startIndex = l - 1;
        for (int i = startPosition, z = data.size(); i < z; i++) {
            CandleEntry entry = data.get(i);
            if (i == 0) {
                ema_s = entry.getCloseValue().value;
                ema_l = entry.getCloseValue().value;
            } else {
                ema_s = ((s - 1) * ema_s + 2 * entry.getCloseValue().value) / (s + 1);
                ema_l = ((l - 1) * ema_l + 2 * entry.getCloseValue().value) / (l + 1);
            }
            //计算dif
            double dif = ema_s - ema_l;
            //计算dea
            if (i == 0) {
                dea = 0;
            } else {
                dea = ((m - 1) * dea + 2 * dif) / (m + 1);
            }
            //计算macd
            double macd = dif - dea;
            if (i >= startIndex) {
                ValueEntry[] macdValues = new ValueEntry[3];
                macdValues[0] = new ValueEntry(dif).formatFixed(formatter, scale.getQuoteScale());
                if (i >= startIndex + m - 1) {
                    macdValues[1] = new ValueEntry(dea).formatFixed(formatter, scale.getQuoteScale());
                    macdValues[2] = new ValueEntry(macd).formatFixed(formatter, scale.getQuoteScale());
                }
                //存储此次计算结果
                entry.putIndex(IndexType.MACD, macdValues);
            }
            //将倒数第二次的计算结果缓存
            if (i == z - 2) {
                this.calculationCache.emaS = ema_s;
                this.calculationCache.emaL = ema_l;
                this.calculationCache.dea = dea;
            }
        }
    }

    /**
     * 计算 RSI
     */
    public void calculateRSI(
            @NonNull List<CandleEntry> data,
            @NonNull IndexBuildConfig indicatorConfig,
            @NonNull ValueFormatter formatter,
            @NotNull ScaleEntry scale,
            int startPosition
    ) {
        IndexConfigEntry indicatorTag = indicatorConfig.getIndexTags(IndexType.RSI);
        int indicatorCount = null == indicatorTag ? 0 : indicatorTag.getFlagEntries().length;
        double[] rsiABSEma, rsiMaxEma;
        if (startPosition == 0) {
            rsiABSEma = new double[indicatorCount];
            rsiMaxEma = new double[indicatorCount];
        } else {
            rsiABSEma = null == calculationCache.rsiABSEma ? new double[indicatorCount] : calculationCache.rsiABSEma.clone();
            rsiMaxEma = null == calculationCache.rsiMaxEma ? new double[indicatorCount] : calculationCache.rsiMaxEma.clone();
        }
        for (int i = startPosition, z = data.size(); i < z; i++) {
            CandleEntry entry = data.get(i);
            ValueEntry[] values = new ValueEntry[indicatorCount];
            double Rmax = 0, RAbs = 0;
            if (i > 0) {
                Rmax = Math.max(0, entry.getCloseValue().value - data.get(i - 1).getCloseValue().value);
                RAbs = Math.abs(entry.getCloseValue().value - data.get(i - 1).getCloseValue().value);
            }
            for (int j = 0; j < indicatorCount; j++) {
                int flag = (int) indicatorTag.getFlagEntries()[j].getFlag();
                rsiABSEma[j] = (RAbs + (flag - 1) * rsiABSEma[j]) / flag;
                rsiMaxEma[j] = (Rmax + (flag - 1) * rsiMaxEma[j]) / flag;
                if (i >= flag - 1 && rsiABSEma[j] != 0) {
                    double value = 100d * rsiMaxEma[j] / rsiABSEma[j];
                    values[j] = new ValueEntry(value).formatFixed(formatter, scale.getQuoteScale());
                }
            }
            entry.putIndex(IndexType.RSI, values);
            //将倒数第二次的计算结果缓存
            if (i == z - 2) {
                this.calculationCache.rsiABSEma = rsiABSEma.clone();
                this.calculationCache.rsiMaxEma = rsiMaxEma.clone();
            }
        }
    }

    /**
     * 计算 KDJ
     * RSV=100 ×（C－L9）/（H9－L9）(公式中，C为第9日的收盘价；L9为9日内的最低价；H9为9日内的最高价)
     * K值=2/3×第8日K值+1/3×第9日RSV （简化公式为：（第9日RSV+2×第8日K值）/M1  ）
     * D值=2/3×第8日D值+1/3×第9日K值 （简化公式为：（第9日K值+2×第8日D值）/M2  ）
     * J值=3*第9日K值-2*第9日D值
     */
    public void calculateKDJ(
            @NonNull List<CandleEntry> data,
            @NonNull IndexBuildConfig indicatorConfig,
            @NonNull ValueFormatter formatter,
            @NotNull ScaleEntry scale,
            int startPosition
    ) {
        IndexConfigEntry indicatorTag = indicatorConfig.getIndexTags(IndexType.KDJ);
        if (null == indicatorTag || indicatorTag.getFlagEntries().length < 3) return;
        double k, d, j;
        int n = Math.max(0, (int) indicatorTag.getFlagEntries()[0].getFlag() - 1);
        int m1 = (int) indicatorTag.getFlagEntries()[1].getFlag();
        int m2 = (int) indicatorTag.getFlagEntries()[2].getFlag();
        if (startPosition == 0) {
            k = 0;
            d = 0;
        } else {
            k = calculationCache.k;
            d = calculationCache.d;
        }
        for (int i = startPosition, z = data.size(); i < z; i++) {
            CandleEntry entry = data.get(i);
            int startIndex = i - n;
            if (startIndex < 0) {
                startIndex = 0;
            }
            double max = Long.MIN_VALUE;
            double min = Long.MAX_VALUE;
            for (int index = startIndex; index <= i; index++) {
                max = Math.max(max, data.get(index).getHighValue().value);
                min = Math.min(min, data.get(index).getLowValue().value);
            }
            double rsv = 0;
            if (max != min) {
                rsv = 100d * (entry.getCloseValue().value - min) / (max - min);
            }
            if (i == 0) {
                k = 50;
                d = 50;
            } else {
                k = (rsv + (m1 - 1) * k) / m1;
                d = (k + (m2 - 1) * d) / m2;
            }
            if (i >= n) {
                j = 3 * k - 2 * d;
                ValueEntry[] values = new ValueEntry[3];
                values[0] = new ValueEntry(k).formatFixed(formatter, scale.getQuoteScale());
                values[1] = new ValueEntry(d).formatFixed(formatter, scale.getQuoteScale());
                values[2] = new ValueEntry(j).formatFixed(formatter, scale.getQuoteScale());
                entry.putIndex(IndexType.KDJ, values);
            }
            //将倒数第二次的计算结果缓存
            if (i == z - 2) {
                this.calculationCache.k = k;
                this.calculationCache.d = d;
            }
        }
    }

    /**
     * 计算 WR
     */
    public void calculateWR(
            @NonNull List<CandleEntry> data,
            @NonNull IndexBuildConfig indicatorConfig,
            @NonNull ValueFormatter formatter,
            @NotNull ScaleEntry scale,
            int startPosition
    ) {
        IndexConfigEntry indicatorTag = indicatorConfig.getIndexTags(IndexType.WR);
        int indicatorCount = null == indicatorTag ? 0 : indicatorTag.getFlagEntries().length;
        for (int i = startPosition, z = data.size(); i < z; i++) {
            CandleEntry entry = data.get(i);
            ValueEntry[] values = new ValueEntry[indicatorCount];
            for (int j = 0; j < indicatorCount; j++) {
                int flag = (int) indicatorTag.getFlagEntries()[j].getFlag();
                int startIndex = flag - 1;
                if (i < startIndex) {
                    continue;
                }
                double max = Long.MIN_VALUE;
                double min = Long.MAX_VALUE;
                for (int index = i - startIndex; index <= i; index++) {
                    max = Math.max(max, data.get(index).getHighValue().value);
                    min = Math.min(min, data.get(index).getLowValue().value);
                }
                double value = 0;
                if (max != min) {
                    value = 100d * (max - entry.getCloseValue().value) / (max - min);
                }
                values[j] = new ValueEntry(value).formatFixed(formatter, scale.getQuoteScale());
            }
            entry.putIndex(IndexType.WR, values);
        }
    }


    /**
     * 计算结果缓存类
     */
    private static class CalculationCache {
        //MA
        double[] candleMA;
        double[] volumeMA;
        //EMA
        double[] ema;
        //macd
        double emaS = 0;
        double emaL = 0;
        double dea = 0;
        //BOLL
        double bollMA = 0;
        //RSI
        double[] rsiABSEma;
        double[] rsiMaxEma;
        //KDJ
        double k = 0;
        double d = 0;
        //SAR
        double ep = 0;
        double af = 0.0;
        double sar = 0;
        boolean upTrend = true;
    }
}
