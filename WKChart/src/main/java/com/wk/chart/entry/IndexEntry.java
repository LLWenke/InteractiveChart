package com.wk.chart.entry;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.wk.chart.enumeration.IndexType;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;

public abstract class IndexEntry extends AbsEntry {
    private final HashMap<Integer, ValueEntry[]> index; // 指标

    protected IndexEntry(@NonNull Date time) {
        super(time);
        this.index = new HashMap<>();
    }

    public void putIndex(@IndexType int indexType, ValueEntry... values) {
        this.index.put(indexType, values);
    }

    @Override
    public Map<Integer, ValueEntry[]> getAnimatableValues() {
        return index;
    }

    public @Nullable
    ValueEntry[] getIndex(@IndexType int indexType) {
        return index.get(indexType);
    }

    public @Nullable ValueEntry getIndexValue(@IndexType int indexType, int position) {
        ValueEntry[] values = getIndex(indexType);
        return values != null && position >= 0 && position < values.length ? values[position] : null;
    }
}
