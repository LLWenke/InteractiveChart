package com.wk.chart.module;

import com.wk.chart.compat.Utils;
import com.wk.chart.entry.CandleEntry;
import com.wk.chart.entry.ValueEntry;
import com.wk.chart.enumeration.IndexType;
import com.wk.chart.enumeration.ModuleGroup;

/**
 * <p>主图模块</p>
 */

public class MainModule extends IndexModule<CandleEntry> {
    // 默认蜡烛图使用高低价，切换主指标时同步更新取价方式。
    private boolean useClosePrice;

    /** 默认以蜡烛图作为主指标。 */
    public MainModule() {
        super(ModuleGroup.MAIN, IndexType.CANDLE);
    }

    /** 切换主指标，同步更新极值取价方式。 */
    public boolean setMainIndexType(@IndexType int indexType) {
        if (viewport.primaryIndexType != indexType && Utils.isPriceIndex(indexType)) {
            viewport.primaryIndexType = indexType;
            useClosePrice = Utils.usesClosePrice(indexType);
            return true;
        }
        return false;
    }

    /** 主行情类型不能同时用作附加指标。 */
    @Override
    protected boolean canAttachIndex(@IndexType int indexType) {
        return !Utils.isPriceIndex(indexType) && super.canAttachIndex(indexType);
    }

    /** 当前行情是否按收盘价计算范围。 */
    public boolean usesClosePrice() {
        return useClosePrice;
    }

    /** 以原始价格参与主图极值计算。 */
    @Override
    protected void computePrimaryMinMax(CandleEntry entry) {
        if (usesClosePrice()) {
            ValueEntry close = entry.findCloseValue();
            if (close == null) return;
            setMinY(close);
            setMaxY(close);
        } else {
            ValueEntry[] values = entry.getOhlcValues();
            if (values == null) return;
            setMinY(values[2]);
            setMaxY(values[1]);
        }
    }
}
