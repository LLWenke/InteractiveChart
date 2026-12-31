package com.wk.chart.drawing.base;

import com.wk.chart.enumeration.TagType;
import com.wk.chart.module.TagModule;
import com.wk.chart.render.AbsRender;

/**
 * <p>TagDrawing</p>
 * 标签绘制组件
 */
public abstract class TagDrawing<T extends AbsRender<?, ?>> extends AbsDrawing<T, TagModule> {
    /** 标签层用于控制显隐的类型。 */
    protected final @TagType int tagType;

    /** 创建无需独立点击 ID 的标签。 */
    protected TagDrawing(@TagType int tagType) {
        super();
        this.tagType = tagType;
    }

    /** 创建带点击 ID 的标签。 */
    protected TagDrawing(int id, @TagType int tagType) {
        super(id);
        this.tagType = tagType;
    }

    /** 返回标签类型。 */
    public @TagType int getTagType() {
        return tagType;
    }
}
