package com.wk.chart.enumeration;

import androidx.annotation.IntDef;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/**
 * <p>OrderMarkingTagType</p>
 * 订单标记标签类型
 */
@IntDef({
        OrderMarkingTagType.NORMAL,
        OrderMarkingTagType.BUY,
        OrderMarkingTagType.SELL
})
@Retention(RetentionPolicy.SOURCE)
public @interface OrderMarkingTagType {
    int NORMAL = 0;//没有标记
    int BUY = 1;//买入标记
    int SELL = 2;//卖出标记
}
