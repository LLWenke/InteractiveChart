
package com.wk.chart.module;

import androidx.annotation.NonNull;

import com.wk.chart.entry.IndexEntry;
import com.wk.chart.entry.ValueEntry;
import com.wk.chart.enumeration.IndexType;
import com.wk.chart.enumeration.ModuleGroup;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * <p>指标模块</p>
 */

public class IndexModule<T extends IndexEntry> extends AbsModule<T> {
    private final HashSet<Integer> attachIndexSet;
    private final Set<Integer> attachIndexes;

    public IndexModule(@IndexType int primaryIndexType) {
        this(ModuleGroup.INDEX, primaryIndexType);
    }

    protected IndexModule(@ModuleGroup int moduleGroupType, @IndexType int primaryIndexType) {
        super(moduleGroupType);
        viewport.primaryIndexType = primaryIndexType;
        this.attachIndexSet = new HashSet<>();
        this.attachIndexes = Collections.unmodifiableSet(attachIndexSet);
    }

    public @IndexType int getPrimaryIndexType() {
        return viewport.primaryIndexType;
    }

    @Override
    public void computeMinMax(T entry) {
        computePrimaryMinMax(entry);
        if (attachIndexSet.isEmpty()) return;
        for (int index : attachIndexSet) {
            computeIndexMinMax(entry.getIndex(index));
        }
    }

    protected void computePrimaryMinMax(T entry) {
        computeIndexMinMax(entry.getIndex(viewport.primaryIndexType));
    }

    private void computeIndexMinMax(ValueEntry[] values) {
        if (values == null) return;
        for (ValueEntry item : values) {
            if (item == null) continue;
            setMinY(item);
            setMaxY(item);
        }
    }

    public void setAttachIndexSet(Set<Integer> attachIndexSet) {
        if (attachIndexSet == attachIndexes) return;
        this.attachIndexSet.clear();
        if (attachIndexSet != null) {
            for (int index : attachIndexSet) {
                addAttachIndex(index);
            }
        }
    }

    public @NonNull Set<Integer> getAttachIndexSet() {
        return attachIndexes;
    }

    public void addAttachIndex(@IndexType int attachIndexType) {
        if (canAttachIndex(attachIndexType)) {
            this.attachIndexSet.add(attachIndexType);
        }
    }

    protected boolean canAttachIndex(@IndexType int indexType) {
        return indexType != IndexType.NONE && indexType != viewport.primaryIndexType;
    }

    public void removeAttachIndex(@IndexType int attachIndexType) {
        this.attachIndexSet.remove(attachIndexType);
    }

    public boolean containsAttachIndex(@IndexType int attachIndexType) {
        return attachIndexSet.contains(attachIndexType);
    }

    public boolean canRender(@IndexType int indexType) {
        return viewport.primaryIndexType == indexType || containsAttachIndex(indexType);
    }
}
