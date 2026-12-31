package com.wk.chart.enumeration;


import androidx.annotation.IntDef;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/**
 * 指标类型
 */
@IntDef({
        IndexType.NONE,
        IndexType.CUSTOM,
        IndexType.CANDLE,
        IndexType.TIME_LINE,
        IndexType.CANDLE_AVERAGE,
        IndexType.OHLC,
        IndexType.LINE,
        IndexType.AREA,
        IndexType.VOLUME,
        IndexType.DEPTH,
        IndexType.MACD,
        IndexType.KDJ,
        IndexType.RSI,
        IndexType.BOLL,
        IndexType.CANDLE_MA,
        IndexType.VOLUME_MA,
        IndexType.EMA,
        IndexType.DMI,
        IndexType.WR,
        IndexType.SAR,
        IndexType.AVL
})
@Retention(RetentionPolicy.SOURCE)
public @interface IndexType {
    int NONE = -1;        // 无指标
    int CUSTOM = 0;      // 自定义指标
    int CANDLE = 1;       // 蜡烛图
    int TIME_LINE = 2;    // 分时图
    int CANDLE_AVERAGE = 3; // 平均K
    int OHLC = 4;         // 美国线
    int LINE = 5;         // 折线图
    int AREA = 6;         // 面积图
    int VOLUME = 7;       // 交易量
    int DEPTH = 8;        // 深度图
    int MACD = 9;         // MACD
    int KDJ = 10;         // KDJ
    int RSI = 11;         // RSI
    int BOLL = 12;        // BOLL
    int CANDLE_MA = 13;   // 蜡烛图平均线
    int VOLUME_MA = 14;   // 交易量平均线
    int EMA = 15;         // EMA
    int DMI = 16;         // DMI
    int WR = 17;          // WR
    int SAR = 18;         // SAR
    int AVL = 19;         // AVL
}



