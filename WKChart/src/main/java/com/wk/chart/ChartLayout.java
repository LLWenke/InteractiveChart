package com.wk.chart;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.widget.ProgressBar;

import androidx.annotation.Nullable;
import androidx.constraintlayout.widget.ConstraintLayout;
import androidx.constraintlayout.widget.ConstraintSet;

import com.wk.chart.adapter.AbsAdapter;
import com.wk.chart.adapter.CandleAdapter;
import com.wk.chart.compat.Utils;
import com.wk.chart.compat.attribute.BaseAttribute;
import com.wk.chart.drawing.AxisDrawing;
import com.wk.chart.drawing.BorderDrawing;
import com.wk.chart.drawing.CursorDrawing;
import com.wk.chart.drawing.tag.ExtremumTagDrawing;
import com.wk.chart.drawing.GridLabelDrawing;
import com.wk.chart.drawing.GridLineDrawing;
import com.wk.chart.drawing.HighlightDrawing;
import com.wk.chart.drawing.IndexLabelDrawing;
import com.wk.chart.drawing.IndexLineDrawing;
import com.wk.chart.drawing.MACDDrawing;
import com.wk.chart.drawing.tag.OrderMarkingTagDrawing;
import com.wk.chart.drawing.SARDrawing;
import com.wk.chart.drawing.VolumeDrawing;
import com.wk.chart.drawing.WaterMarkingDrawing;
import com.wk.chart.drawing.base.IndexDrawing;
import com.wk.chart.drawing.candle.AreaDrawing;
import com.wk.chart.drawing.candle.CandleDrawing;
import com.wk.chart.drawing.candle.CandleSelectorDrawing;
import com.wk.chart.drawing.candle.OHLCDrawing;
import com.wk.chart.drawing.child.AxisTextMarker;
import com.wk.chart.drawing.child.GridTextMarker;
import com.wk.chart.drawing.depth.DepthDrawing;
import com.wk.chart.drawing.depth.DepthGridDrawing;
import com.wk.chart.drawing.depth.DepthHighlightDrawing;
import com.wk.chart.drawing.depth.DepthPositionDrawing;
import com.wk.chart.drawing.depth.DepthSelectorDrawing;
import com.wk.chart.drawing.timeLine.BreathingLampDrawing;
import com.wk.chart.drawing.timeLine.TimeLineDrawing;
import com.wk.chart.entry.AbsEntry;
import com.wk.chart.entry.ChartCache;
import com.wk.chart.entry.IndexEntry;
import com.wk.chart.enumeration.ClickDrawingID;
import com.wk.chart.enumeration.DataDisplayType;
import com.wk.chart.enumeration.IndexType;
import com.wk.chart.enumeration.LoadingType;
import com.wk.chart.enumeration.ModuleGroup;
import com.wk.chart.enumeration.ModuleLayoutType;
import com.wk.chart.enumeration.PositionType;
import com.wk.chart.enumeration.RenderModel;
import com.wk.chart.enumeration.TagType;
import com.wk.chart.interfaces.ICacheLoadListener;
import com.wk.chart.module.AbsModule;
import com.wk.chart.module.DepthModule;
import com.wk.chart.module.FloatModule;
import com.wk.chart.module.IndexModule;
import com.wk.chart.module.MainModule;
import com.wk.chart.module.TagModule;
import com.wk.chart.render.AbsRender;

import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 图表布局
 */
public class ChartLayout extends ConstraintLayout {
    private final ConstraintSet constraintSet;
    private ICacheLoadListener iCacheLoadListener;

    public ChartLayout(Context context) {
        this(context, null);
    }

    public ChartLayout(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public ChartLayout(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        this.constraintSet = new ConstraintSet();
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        this.constraintSet.clone(this);
    }

    /**
     * 构建图表组件
     */
    protected void initChartModules(AbsRender<?, ?> render) {
        render.resetChartModules();
        CandleDrawing candles = new CandleDrawing();
        OHLCDrawing ohlc = new OHLCDrawing();
        AreaDrawing area = new AreaDrawing();
        TimeLineDrawing timeLine = new TimeLineDrawing();
        MainModule mainModule = buildMainModule(candles, ohlc, area, timeLine);
        mainModule.setEnable(true);
        render.addModule(mainModule);

        TagModule tags = new TagModule("main-tags", mainModule.getViewport());
        tags.setEnable(true);
        tags.addAttachTag(TagType.ORDER_MARKING);
        OrderMarkingTagDrawing orders = new OrderMarkingTagDrawing();
        orders.setObstacles(candles, ohlc, area, timeLine);
        tags.addDrawing(orders);
        tags.addAttachTag(TagType.EXTREMUM);
        tags.addDrawing(new ExtremumTagDrawing(ClickDrawingID.ID_EXTREMUM_TAG));
        initLatestPriceTag(tags, render);
        render.addModule(tags);

        IndexModule<IndexEntry> volumeModule = buildVolumeModule();
        volumeModule.setEnable(false);
        render.addModule(volumeModule);

        IndexModule<IndexEntry> macdIndexModule = buildMACDIndexModule();
        macdIndexModule.setEnable(false);
        render.addModule(macdIndexModule);

        IndexModule<IndexEntry> kdjIndexModule = buildKDJIndexModule();
        kdjIndexModule.setEnable(false);
        render.addModule(kdjIndexModule);

        IndexModule<IndexEntry> rsiIndexModule = buildRSIIndexModule();
        rsiIndexModule.setEnable(false);
        render.addModule(rsiIndexModule);

        IndexModule<IndexEntry> wrIndexModule = buildWRIndexModule();
        wrIndexModule.setEnable(false);
        render.addModule(wrIndexModule);

        FloatModule floatModule = buildFloatModule();
        floatModule.setEnable(true);
        render.addModule(floatModule);
    }

    /**
     * 构建深度图组件
     */
    protected void initDepthChartModules(AbsRender<?, ?> render) {
        render.resetChartModules();
        DepthModule depthModule = buildDepthModule();
        depthModule.setEnable(true);
        render.addModule(depthModule);

        FloatModule floatModule = buildFloatModule2();
        floatModule.setEnable(true);
        render.addModule(floatModule);
    }

    /**
     * 构建主图模型
     *
     * @param prices 主图支持的行情绘制组件
     * @return 主图模型
     */
    private MainModule buildMainModule(IndexDrawing<?, ?>... prices) {
        MainModule mainModule = new MainModule();
        mainModule.addDrawing(new WaterMarkingDrawing());//水印组件
        mainModule.addDrawing(new AxisDrawing(5, true, true));//axis轴组件
        mainModule.addDrawing(new GridLineDrawing());//grid轴组件
        for (var price : prices) mainModule.addDrawing(price);
        mainModule.addDrawing(new BreathingLampDrawing());//呼吸灯组件
        mainModule.addDrawing(new IndexLineDrawing(IndexType.CANDLE_MA));//MA组件
        mainModule.addDrawing(new IndexLabelDrawing(IndexType.CANDLE_MA));//MA指标文字标签组件
        mainModule.addDrawing(new IndexLineDrawing(IndexType.EMA));//EMA组件
        mainModule.addDrawing(new IndexLabelDrawing(IndexType.EMA));//EMA指标文字标签组件
        mainModule.addDrawing(new IndexLineDrawing(IndexType.BOLL));//BOLL指标组件
        mainModule.addDrawing(new IndexLabelDrawing(IndexType.BOLL));//BOLL指标文字标签组件
        mainModule.addDrawing(new SARDrawing());//SAR指标组件
        mainModule.addDrawing(new IndexLabelDrawing(IndexType.SAR));//SAR指标文字标签组件
        mainModule.addDrawing(new IndexLineDrawing(IndexType.AVL));//AVL指标组件
        mainModule.addDrawing(new IndexLabelDrawing(IndexType.AVL));//AVL指标文字标签组件
        mainModule.addDrawing(new BorderDrawing(PositionType.BOTTOM));//边框组件
        mainModule.addAttachIndex(IndexType.CANDLE_MA);
        return mainModule;
    }

    /**
     * 构建交易量图模型
     *
     * @return 交易量图模型
     */
    private IndexModule<IndexEntry> buildVolumeModule() {
        IndexModule<IndexEntry> volumeModule = new IndexModule<>(IndexType.VOLUME);
        volumeModule.addDrawing(new GridLineDrawing());//grid轴组件
        volumeModule.addDrawing(new VolumeDrawing());//交易量组件
        volumeModule.addDrawing(new IndexLineDrawing(IndexType.VOLUME_MA));//MA组件
        volumeModule.addDrawing(new IndexLabelDrawing(IndexType.VOLUME_MA));//MA指标文字标签组件
        volumeModule.addDrawing(new AxisDrawing(1, false, false));//Axis轴标签组件
        volumeModule.addDrawing(new BorderDrawing(PositionType.BOTTOM));//边框组件
        volumeModule.addAttachIndex(IndexType.VOLUME_MA);
        volumeModule.setYScale(0f);
        return volumeModule;
    }

    /**
     * 构建MACD指标图模型
     *
     * @return MACD指标图模型
     */
    protected IndexModule<IndexEntry> buildMACDIndexModule() {
        IndexModule<IndexEntry> macdModule = new IndexModule<>(IndexType.MACD);
        macdModule.addDrawing(new GridLineDrawing());//grid轴组件
        macdModule.addDrawing(new MACDDrawing());//MACD 指标组件
        macdModule.addDrawing(new IndexLabelDrawing(IndexType.MACD));//MACD 指标文字标签组件
        macdModule.addDrawing(new BorderDrawing(PositionType.BOTTOM));//边框组件
        return macdModule;
    }

    /**
     * 构建KDJ指标图模型
     *
     * @return KDJ指标图模型
     */
    protected IndexModule<IndexEntry> buildKDJIndexModule() {
        IndexModule<IndexEntry> kdjModule = new IndexModule<>(IndexType.KDJ);
        kdjModule.addDrawing(new IndexLineDrawing(IndexType.KDJ));//KDJ 指标线组件
        kdjModule.addDrawing(new IndexLabelDrawing(IndexType.KDJ));//KDJ 指标文字标签组件
        kdjModule.addDrawing(new BorderDrawing(PositionType.BOTTOM));//边框组件
        return kdjModule;
    }

    /**
     * 构建RSI指标图模型
     *
     * @return RSI指标图模型
     */
    protected IndexModule<IndexEntry> buildRSIIndexModule() {
        IndexModule<IndexEntry> rsiModule = new IndexModule<>(IndexType.RSI);
        rsiModule.addDrawing(new IndexLineDrawing(IndexType.RSI));//RSI 指标线组件
        rsiModule.addDrawing(new IndexLabelDrawing(IndexType.RSI));//RSI 指标文字标签组件
        rsiModule.addDrawing(new BorderDrawing(PositionType.BOTTOM));//边框组件
        return rsiModule;
    }

    /**
     * 构建WR指标图模型
     *
     * @return WR指标图模型
     */
    protected IndexModule<IndexEntry> buildWRIndexModule() {
        IndexModule<IndexEntry> wrModule = new IndexModule<>(IndexType.WR);
        wrModule.addDrawing(new IndexLineDrawing(IndexType.WR));//WR 指标线组件
        wrModule.addDrawing(new IndexLabelDrawing(IndexType.WR));//WR 指标文字标签组件
        wrModule.addDrawing(new BorderDrawing(PositionType.BOTTOM));//边框组件
        return wrModule;
    }

    /**
     * 构建Depth图模型
     *
     * @return Depth图模型
     */
    protected DepthModule buildDepthModule() {
        DepthModule depthModule = new DepthModule();
        depthModule.addDrawing(new AxisDrawing(5, true, true));//axis轴组件
        depthModule.addDrawing(new DepthGridDrawing());//深度图grid轴组件
        depthModule.addDrawing(new DepthDrawing());//深度图组件
        depthModule.addDrawing(new DepthPositionDrawing());//深度图盘口组件
        depthModule.addDrawing(new DepthHighlightDrawing(
                new AxisTextMarker(),
                new GridTextMarker()
        ));//深度图高亮组件
        depthModule.addDrawing(new DepthSelectorDrawing());//深度图选择器组件
        depthModule.addDrawing(new BorderDrawing(PositionType.BOTTOM));//边框组件
        return depthModule;
    }


    /**
     * 构建浮动模型
     *
     * @return 浮动模型
     */
    protected FloatModule buildFloatModule() {
        FloatModule floatModule = new FloatModule();
        floatModule.addDrawing(new GridLabelDrawing());
        floatModule.addDrawing(new HighlightDrawing(new AxisTextMarker(), new GridTextMarker()));
        floatModule.addDrawing(new CandleSelectorDrawing());
        return floatModule;
    }

    /**
     * 构建浮动模型2
     *
     * @return 浮动模型
     */
    protected FloatModule buildFloatModule2() {
        FloatModule floatModule = new FloatModule();
        floatModule.addDrawing(new BorderDrawing(PositionType.START | PositionType.BOTTOM | PositionType.END));//边框组件
        return floatModule;
    }

    /**
     * 按数据展示模式配置滚动和最新价标签。
     * @param tags 主图标签层
     * @param render 渲染器
     */
    private void initLatestPriceTag(TagModule tags, AbsRender<?, ?> render) {
        //设置指标模块数据显示类型
        if (render.getAttribute().dataDisplayType == DataDisplayType.REAL_TIME) {
            //禁用右滑
            render.getAttribute().enableRightLoadMore = false;
            //添加右固定偏移量
            if (render.getAttribute().rightScrollOffset == 0) {
                render.getAttribute().rightScrollOffset = 250;
            }
            //添加游标指示器组件
            tags.addAttachTag(TagType.LATEST_PRICE);
            tags.addDrawing(new CursorDrawing(ClickDrawingID.ID_CURSOR));
        } else {
            //启用右滑
            render.getAttribute().enableRightLoadMore = true;
            //消除右固定偏移量
            render.getAttribute().rightScrollOffset = 0;
        }
    }

    /**
     * 初始化 图表
     */
    public void initChart() {
        for (int i = 0, z = getChildCount(); i < z; i++) {
            View view = getChildAt(i);
            if (!(view instanceof ChartView chartView)) {
                continue;
            }
            AbsRender<?, ?> render = chartView.getRender();
            switch (chartView.getRenderModel()) {
                case CANDLE://蜡烛图
                    initChartModules(render);
                    break;
                case DEPTH://深度图
                    initDepthChartModules(render);
                    break;
            }
        }
    }

    private @Nullable MainModule findMainModule(RenderModel renderModel) {
        return findMainModule(getChartView(renderModel));
    }

    private @Nullable MainModule findMainModule(@Nullable ChartView chartView) {
        if (chartView == null) return null;
        List<AbsModule<AbsEntry>> modules = chartView.getRender().getModules(ModuleGroup.MAIN);
        for (AbsModule<?> module : modules) {
            if (module instanceof MainModule mainModule) return mainModule;
        }
        return null;
    }

    /** 切换同一个主图模块的图形类型。 */
    public boolean setMainIndexType(RenderModel renderModel, @IndexType int indexType) {
        ChartView chartView = getChartView(renderModel);
        if (chartView == null) return false;
        MainModule mainModule = findMainModule(chartView);
        if (mainModule == null || !mainModule.setMainIndexType(indexType)) return false;
        chartView.getRender().invalidateFrameGeometry();
        return true;
    }

    /** 替换主图叠加指标，保留当前图形类型。 */
    public boolean setMainAttachIndexSet(RenderModel renderModel, HashSet<Integer> attachIndexSet) {
        ChartView chartView = getChartView(renderModel);
        if (chartView == null) return false;
        MainModule mainModule = findMainModule(chartView);
        if (mainModule == null || mainModule.getAttachIndexSet().equals(attachIndexSet)) return false;
        mainModule.setAttachIndexSet(attachIndexSet);
        chartView.getRender().invalidateFrameGeometry();
        return true;
    }

    /**
     * 启用副图指标模块
     *
     * @param renderModel     渲染模型
     * @param moduleIndexType 组件指标类型
     * @param moduleGroupType 模块分组
     */
    public boolean moduleEnable(
            RenderModel renderModel,
            @ModuleGroup int moduleGroupType,
            @IndexType int moduleIndexType
    ) {
        return moduleEnable(renderModel, moduleGroupType, moduleIndexType, true);
    }

    /**
     * 切换副图指标模块启用状态
     *
     * @param renderModel     渲染模型
     * @param moduleIndexType 组件指标类型
     * @param moduleGroupType 模块分组
     * @param moduleEnable    模块启用
     */
    public boolean moduleEnable(
            RenderModel renderModel,
            @ModuleGroup int moduleGroupType,
            @IndexType int moduleIndexType,
            boolean moduleEnable
    ) {
        if (moduleGroupType != ModuleGroup.INDEX) return false;
        ChartView chartView = getChartView(renderModel);
        if (null == chartView) return false;
        AbsRender<?, ?> render = chartView.getRender();
        BaseAttribute attribute = render.getAttribute();
        List<AbsModule<AbsEntry>> modules = render.getModules(moduleGroupType);
        if (null == attribute || modules.isEmpty()) {
            return false;
        }
        boolean state = false;
        boolean exclusive = moduleEnable && attribute.indexModuleLayoutType == ModuleLayoutType.OVERLAP;
        for (AbsModule<AbsEntry> item : modules) {
            if (!(item instanceof IndexModule<?> indexedModule)) {
                continue;
            }
            if (moduleIndexType == IndexType.NONE) {
                if (item.isEnable()) {
                    item.setEnable(false);
                    state = true;
                }
            } else if (moduleIndexType == indexedModule.getPrimaryIndexType()) {
                if (item.isEnable() != moduleEnable) {
                    item.setEnable(moduleEnable);
                    state = true;
                }
            } else if (exclusive && item.isEnable()) {
                item.setEnable(false);
                state = true;
            }
        }
        if (state) render.invalidateFrameGeometry();
        return state;
    }

    /**
     * 重置副图指标模块的附加指标集
     *
     * @param renderModel     渲染模型
     * @param moduleIndexType 组件指标类型
     * @param moduleGroupType 模块分组
     */
    public boolean moduleAttachIndexReset(
            RenderModel renderModel,
            @ModuleGroup int moduleGroupType,
            @IndexType int moduleIndexType,
            HashSet<Integer> attachIndexSet
    ) {
        if (moduleGroupType != ModuleGroup.INDEX) return false;
        ChartView chartView = getChartView(renderModel);
        if (null == chartView) return false;
        AbsRender<?, ?> render = chartView.getRender();
        List<AbsModule<AbsEntry>> modules = render.getModules(moduleGroupType);
        for (AbsModule<AbsEntry> item : modules) {
            if (item instanceof IndexModule<?> indexedModule
                    && moduleIndexType == indexedModule.getPrimaryIndexType()) {
                indexedModule.setAttachIndexSet(attachIndexSet);
                render.invalidateFrameGeometry();
                return true;
            }
        }
        return false;
    }

    /**
     * 重置图表组件附加标签集
     *
     * @param renderModel     渲染模型
     * @param moduleGroupType 模块分组
     */
    public boolean moduleAttachTagReset(
            RenderModel renderModel,
            @ModuleGroup int moduleGroupType,
            HashSet<Integer> attachTagSet
    ) {
        ChartView chartView = getChartView(renderModel);
        if (null == chartView) return false;
        AbsRender<?, ?> render = chartView.getRender();
        List<AbsModule<AbsEntry>> modules = render.getModules(moduleGroupType);
        if (modules.size() != 1 || !(modules.get(0) instanceof TagModule tagModule)) return false;
        tagModule.setAttachTagSet(attachTagSet);
        render.invalidateFrameGeometry();
        return true;
    }

    /**
     * 获取已启用的模块Attach指标set
     *
     * @param renderModel     渲染模型
     * @param moduleGroupType 模块分组
     */
    public @Nullable HashSet<Integer> getEnableModuleAttachIndexTypeSet(
            RenderModel renderModel, @ModuleGroup int moduleGroupType
    ) {
        ChartView chartView = getChartView(renderModel);
        if (null == chartView) return null;
        AbsRender<?, ?> render = chartView.getRender();
        List<AbsModule<AbsEntry>> modules = render.getModules(moduleGroupType);
        HashSet<Integer> indexSet = new HashSet<>();
        for (AbsModule<AbsEntry> item : modules) {
            if (item.isEnable() && item instanceof IndexModule<?> indexedModule) {
                indexSet.addAll(indexedModule.getAttachIndexSet());
            }
        }
        if (indexSet.isEmpty()) {
            indexSet.add(IndexType.NONE);
        }
        return indexSet;
    }

    /**
     * 获取已启用的模块Attach标签set
     *
     * @param renderModel     渲染模型
     * @param moduleGroupType 模块分组
     */
    public @Nullable HashSet<Integer> getEnableModuleAttachTagTypeSet(
            RenderModel renderModel, @ModuleGroup int moduleGroupType
    ) {
        ChartView chartView = getChartView(renderModel);
        if (null == chartView) return null;
        AbsRender<?, ?> render = chartView.getRender();
        List<AbsModule<AbsEntry>> modules = render.getModules(moduleGroupType);
        HashSet<Integer> tagSet = new HashSet<>();
        for (AbsModule<AbsEntry> item : modules) {
            if (item.isEnable() && item instanceof TagModule tagModule) {
                tagSet.addAll(tagModule.getAttachTagSet());
            }
        }
        if (tagSet.isEmpty()) {
            tagSet.add(ClickDrawingID.ID_NONE);
        }
        return tagSet;
    }

    /**
     * 获取已启用的模块指标set
     *
     * @param renderModel     渲染模型
     * @param moduleGroupType 模块分组
     */
    public @Nullable HashSet<Integer> getEnableModuleIndexTypeSet(
            RenderModel renderModel, @ModuleGroup int moduleGroupType
    ) {
        ChartView chartView = getChartView(renderModel);
        if (null == chartView) return null;
        AbsRender<?, ?> render = chartView.getRender();
        List<AbsModule<AbsEntry>> modules = render.getModules(moduleGroupType);
        HashSet<Integer> indexSet = new HashSet<>();
        for (AbsModule<AbsEntry> item : modules) {
            if (item.isEnable() && item instanceof IndexModule<?> indexedModule) {
                indexSet.add(indexedModule.getPrimaryIndexType());
            }
        }
        if (indexSet.isEmpty()) {
            indexSet.add(IndexType.NONE);
        }
        return indexSet;
    }

    /**
     * 缓存图表信息
     *
     * @param renderModel 渲染模型
     * @return 缓存信息
     */
    public @Nullable ChartCache chartCache(RenderModel renderModel) {
        ChartView chartView = getChartView(renderModel);
        if (null == chartView) return null;
        AbsRender<?, ?> render = chartView.getRender();
        ChartCache chartCache = new ChartCache();
        chartCache.scale = render.getAttribute().currentScale;
        chartCache.cacheMaxScrollOffset = render.getMaxScrollOffset();
        chartCache.cacheCurrentTransX = render.getCurrentTransX();
        AbsAdapter<?, ?> adapter = render.getAdapter();
        if (adapter instanceof CandleAdapter) {
            chartCache.timeType = ((CandleAdapter) adapter).getTimeType();
        }
        LinkedHashMap<Integer, List<AbsModule<AbsEntry>>> modules = render.getModules();
        for (Map.Entry<Integer, List<AbsModule<AbsEntry>>> item : modules.entrySet()) {
            List<ChartCache.TypeEntry> entries = new ArrayList<>();
            for (AbsModule<AbsEntry> module : item.getValue()) {
                if (module instanceof TagModule tagModule) {
                    if (!tagModule.hasValidBinding()) continue;
                    entries.add(new ChartCache.TypeEntry(tagModule.getKey(), tagModule.isEnable(),
                            new HashSet<>(tagModule.getAttachTagSet())));
                } else if (module.isEnable() && module instanceof IndexModule<?> indexedModule) {
                    entries.add(new ChartCache.TypeEntry(
                            indexedModule.getPrimaryIndexType(),
                            new HashSet<>(indexedModule.getAttachIndexSet())
                    ));
                }
            }
            if (!entries.isEmpty()) {
                chartCache.putTypeEntry(item.getKey(), entries);
            }
        }
        return chartCache;
    }

    /**
     * 加载图表缓存信息
     *
     * @param renderModel 渲染模型
     * @param chartCache  图表缓存
     */
    public void loadChartCache(RenderModel renderModel, @NotNull ChartCache chartCache) {
        ChartView chartView = getChartView(renderModel);
        if (null == chartView) return;
        boolean isNeedLoadData = false;
        AbsRender<?, ?> render = chartView.getRender();
        render.getAttribute().currentScale = chartCache.scale;
        render.setCacheMaxScrollOffset(chartCache.cacheMaxScrollOffset);
        render.setCacheCurrentTransX(chartCache.cacheCurrentTransX);
        AbsAdapter<?, ?> adapter = render.getAdapter();
        if (adapter instanceof CandleAdapter candleAdapter) {
            isNeedLoadData = candleAdapter.isNeedLoadData(chartCache.timeType);
        }
        Map<Integer, List<ChartCache.TypeEntry>> map = chartCache.getTypeEntryCache();
        moduleEnable(renderModel, ModuleGroup.INDEX, IndexType.NONE, false);
        for (Map.Entry<Integer, List<ChartCache.TypeEntry>> types : map.entrySet()) {
            for (ChartCache.TypeEntry entry : types.getValue()) {
                if (types.getKey() == ModuleGroup.MAIN) {
                    MainModule mainModule = findMainModule(renderModel);
                    if (mainModule != null) {
                        mainModule.setMainIndexType(entry.getModuleIndexType());
                        mainModule.setAttachIndexSet(entry.getAttachTypeSet());
                    }
                } else if (types.getKey() == ModuleGroup.TAG) {
                    String layerKey = entry.getLayerKey();
                    if (layerKey == null) {
                        moduleAttachTagReset(renderModel, types.getKey(), entry.getAttachTypeSet());
                    } else {
                        var layers = render.getModules(ModuleGroup.TAG);
                        for (var layer : layers) {
                            if (layer instanceof TagModule tag && layerKey.equals(tag.getKey())) {
                                tag.setEnable(entry.isLayerEnabled());
                                tag.setAttachTagSet(entry.getAttachTypeSet());
                                break;
                            }
                        }
                    }
                } else {
                    moduleEnable(renderModel, types.getKey(), entry.getModuleIndexType());
                    moduleAttachIndexReset(
                            renderModel,
                            types.getKey(),
                            entry.getModuleIndexType(),
                            entry.getAttachTypeSet()
                    );
                }
            }
        }
        render.invalidateFrameGeometry();
        chartView.post(chartView::onViewInit);
        if (null != iCacheLoadListener) {
            this.iCacheLoadListener.onLoadCacheTypes(
                    chartCache.timeType,
                    isNeedLoadData,
                    chartCache.getTypeEntryCache()
            );
        }
    }

    /**
     * 根据渲染模型获取对应的图表View
     *
     * @param renderModel 渲染模型
     * @return 对应的图表View
     */
    public @Nullable ChartView getChartView(RenderModel renderModel) {
        for (int i = 0, z = getChildCount(); i < z; i++) {
            View view = getChildAt(i);
            if (view instanceof ChartView chartView) {
                if (renderModel == chartView.getRenderModel()) {
                    return chartView;
                }
            }
        }
        return null;
    }

    /**
     * 数据开始加载
     *
     * @param loadingType 加载框出现类型
     */
    public void loadBegin(LoadingType loadingType, ProgressBar bar, ChartView chart) {
        this.constraintSet.setVisibility(bar.getId(), VISIBLE);
        this.constraintSet.connect(
                bar.getId(),
                ConstraintSet.START,
                chart.getId(),
                ConstraintSet.START,
                Utils.dp2px(getContext(), 30)
        );
        this.constraintSet.connect(
                bar.getId(),
                ConstraintSet.END,
                chart.getId(),
                ConstraintSet.END,
                Utils.dp2px(getContext(), 30)
        );
        switch (loadingType) {
            case LEFT_LOADING:
                this.constraintSet.clear(bar.getId(), ConstraintSet.END);
                break;
            case RIGHT_LOADING:
                this.constraintSet.clear(bar.getId(), ConstraintSet.START);
                break;
        }
        constraintSet.applyTo(this);
    }

    /**
     * 数据加载完毕
     */
    public void loadComplete(ProgressBar bar) {
        this.constraintSet.setVisibility(bar.getId(), INVISIBLE);
        constraintSet.applyTo(this);
    }

    public void setICacheLoadListener(ICacheLoadListener iCacheLoadListener) {
        this.iCacheLoadListener = iCacheLoadListener;
    }
}
