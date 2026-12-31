package com.wk.chart.enumeration;


import androidx.annotation.IntDef;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/**
 * 标签类型
 */
@IntDef({
        TagType.NONE,
        TagType.EXTREMUM,
        TagType.ORDER_MARKING,
        TagType.ORDER,
        TagType.POSITION,
        TagType.FORCE_CLOSE_PRICE,
        TagType.BREAK_EVENT_PRICE,
        TagType.LATEST_PRICE,
})
@Retention(RetentionPolicy.SOURCE)
public @interface TagType {
    int NONE = -1;// 无标签
    int EXTREMUM = 0; // 极值
    int ORDER_MARKING = 1;// 订单标记
    int ORDER = 2;// 订单
    int POSITION = 3;// 持仓
    int FORCE_CLOSE_PRICE = 4;// 强平价
    int BREAK_EVENT_PRICE = 5;// 平衡价
    int LATEST_PRICE = 6;// 最新价
}



