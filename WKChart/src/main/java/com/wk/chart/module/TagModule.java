package com.wk.chart.module;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.wk.chart.entry.AbsEntry;
import com.wk.chart.enumeration.IndexType;
import com.wk.chart.enumeration.ModuleGroup;
import com.wk.chart.enumeration.TagType;

import java.util.HashSet;

/**
 * <p>标签模块</p>
 */

public class TagModule extends AbsModule<AbsEntry> {
    /** 当前启用的标签类型。 */
    private final HashSet<Integer> attachTagSet;
    /** 保存和恢复图层配置的唯一标识。 */
    private final String key;

    /** 标签只共享分区坐标，不持有其他模块。 */
    public TagModule(@Nullable String key, @Nullable ChartViewport viewport) {
        super(ModuleGroup.TAG, viewport != null && viewport.getGroup() != ModuleGroup.TAG ? viewport : null);
        this.key = key;
        this.attachTagSet = new HashSet<>();
    }

    /** 无标识或缺少布局分区的标签层不参与装配。 */
    public boolean hasValidBinding() {
        return key != null && !key.isEmpty() && isOverlay();
    }

    /** 获取图层标识。 */
    public @Nullable String getKey() {
        return key;
    }

    /** 获取共享分区的主指标。 */
    public @IndexType int getPrimaryIndexType() {
        return viewport.primaryIndexType;
    }

    /** 替换启用的标签类型。 */
    public void setAttachTagSet(HashSet<Integer> tagSet) {
        if (tagSet == attachTagSet) return;
        this.attachTagSet.clear();
        if (tagSet != null) {
            this.attachTagSet.addAll(tagSet);
        }
    }

    /** 获取当前标签配置。 */
    public @NonNull HashSet<Integer> getAttachTagSet() {
        return attachTagSet;
    }

    /** 启用标签。 */
    public void addAttachTag(@TagType int tagType) {
        this.attachTagSet.add(tagType);
    }

    /** 停用标签。 */
    public void removeAttachTag(@TagType int tagType) {
        this.attachTagSet.remove(tagType);
    }

    /** 检查标签是否启用。 */
    public boolean containsAttachTag(@TagType int tagType) {
        return attachTagSet.contains(tagType);
    }

    /** 判断是否绘制指定标签。 */
    public boolean canRender(@TagType int tagType) {
        return attachTagSet.contains(tagType);
    }

    /** 叠层复用分区范围，无需统计极值。 */
    @Override
    public void computeMinMax(AbsEntry entry) {
    }
}
