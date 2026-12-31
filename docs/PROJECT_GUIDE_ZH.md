# InteractiveChart 项目文档

## 1. 项目定位

这是一个 Android 图表项目，整体可以分成两个层次：

- `WKChart`：可复用的图表引擎 / 图表库
- `app`：演示壳工程，用来加载示例数据、承载页面、验证图表交互

如果后续要做产品功能、交互、指标、渲染相关迭代，主要工作基本都会集中在 `WKChart`。`app` 更多是一个接入示例和联调入口。

## 2. 模块结构

### `WKChart`

核心图表引擎。

重点包说明：

- `com.wk.chart`：核心 View、Render、Module、Adapter、数据结构、枚举定义
- `com.wk.chart.drawing`：具体绘制单元，例如 K 线、深度图、网格、文字、高亮、游标、指标线等
- `com.wk.chart.module`：图表模块容器，例如主图模块、副图模块、深度图模块、浮层模块
- `com.wk.chart.render`：渲染调度器，如 `CandleRender`、`DepthRender`
- `com.wk.chart.adapter`：数据适配与异步构建链路
- `com.wk.chart.calculate`：指标计算逻辑
- `com.wk.chart.compat.attribute`：图表样式和交互配置对象
- `com.wk.view.tab`：时间周期 / 指标切换 Tab UI
- `com.wk.view.indexSetting`：指标设置页与持久化逻辑

### `app`

演示和测试外壳。

重点区域：

- `MainActivity`：加载演示数据，并让用户选择历史模式或实时模式
- `ChartActivity`：把 UI、Adapter、ChartLayout、交互回调、状态恢复串起来
- `DataUtils`：从本地资源加载 K 线和深度图示例数据
- `PushService`：模拟实时 K 线推送

## 3. 整体架构

运行时可以理解为下面这几层：

1. `ChartActivity` 或宿主页面负责接线：数据、Tab、加载状态、交互回调
2. `ChartLayout` 负责为每个 `ChartView` 组装和切换图表模块
3. `ChartView` 负责触摸、缩放、惯性、长按高亮、延时任务、刷新
4. `AbsRender` 负责可见区、矩阵、滚动边界、模块布局、绘制调度
5. `AbsModule` 把一组 Drawing 组织成一个逻辑图表区域
6. `AbsDrawing` 子类负责具体的视觉绘制
7. `AbsAdapter` 和具体 Adapter 负责异步准备渲染数据
8. 指标计算器在绘制前把 entry 扩充成可渲染数据

这不是典型的 MVVM 页面架构，而是一套“自绘图表引擎”结构。核心思想是把交互、渲染、数据准备、具体绘制拆开。

避让、重叠判断和需要比较轮廓的命中查询统一走 [实时几何查询流程](frame-geometry/FRAME_GEOMETRY_PLAN_ZH.md#职责与查询契约)：调用方先圈定候选区域，再通过 `DrawingOutlineProvider` 读取所选来源的绘制轮廓，自行比较并决策。各 Drawing 只负责提供本身的几何。

UI 线程及其可达的代码禁止抛出 `IllegalArgumentException`。参数不合法时，保留已有有效配置；没有有效配置的区域可以留空，其余区域继续绘制。不完整的配置不注册到渲染流程中。

## 4. 运行主链路

### 页面启动链路

1. `MainActivity` 通过 `DataUtils` 加载演示数据
2. 用户选择历史模式或实时模式
3. `ChartActivity` 创建 Adapter，并绑定到 `ChartView`
4. `ChartLayout.initChart()` 为 K 线图和深度图构建模块树
5. `ChartActivity.recoveryChartState()` 应用默认状态或缓存状态
6. `CandleAdapter` / `DepthAdapter` 异步构建渲染数据
7. Adapter 通过状态通知驱动 `ChartView` 重新布局或重绘

### 数据到渲染的链路

1. 宿主调用 Adapter，例如 `setData`、`addHeaderData`、`changeItem`
2. `AbsAdapter` 把构建任务丢到 `WorkThread`
3. 具体 Adapter 在 `buildData(...)` 中计算精度、时间文案、指标值
4. UI 线程回收计算结果并替换 `renderData`
5. Adapter 发出 `ObserverArg`
6. `ChartView` 根据不同事件类型执行重布局、数据更新或重绘

### 交互链路

1. `ChartView` 接收触摸事件
2. 把缩放、滚动、高亮等交给 `AbsRender`
3. `AbsRender` 更新矩阵、可见范围和焦点信息
4. 如有需要，再通过 `InteractiveHandler` 回传给宿主
5. `ChartActivity` 当前用它处理左滑加载更多等逻辑

## 5. 最值得先读的类

### 宿主接入层

- `app/src/main/java/com/wk/demo/activity/MainActivity.java`
  - Demo 启动入口
- `app/src/main/java/com/wk/demo/activity/ChartActivity.java`
  - 最重要的接入示例
  - 想理解“这套图表库怎么被页面使用”，优先看这个文件

### 核心 View 层

- `WKChart/src/main/java/com/wk/chart/ChartView.java`
  - 交互式自定义 View
  - 负责手势、缩放、fling、高亮、加载状态和刷新入口

- `WKChart/src/main/java/com/wk/chart/ChartLayout.java`
  - 负责构建图表模块
  - 控制模块启用 / 禁用、附加指标切换、状态缓存和恢复

### 渲染层

- `WKChart/src/main/java/com/wk/chart/render/AbsRender.java`
  - 渲染中枢
  - 管理矩阵、滚动范围、可见窗口、模块布局和绘制流程

- `WKChart/src/main/java/com/wk/chart/render/CandleRender.java`
  - K 线图特有的缩放和可见区计算逻辑

- `WKChart/src/main/java/com/wk/chart/render/DepthRender.java`
  - 深度图的渲染逻辑

### 模块与绘制层

- `WKChart/src/main/java/com/wk/chart/module/AbsModule.java`
  - 模块容器基类

- `WKChart/src/main/java/com/wk/chart/drawing/base/AbsDrawing.java`
  - 绘制单元基类
  - 后续新增视觉能力，通常都是从新建 Drawing 开始

### 数据与指标层

- `WKChart/src/main/java/com/wk/chart/adapter/AbsAdapter.java`
  - 异步数据构建、状态通知、动画桥接

- `WKChart/src/main/java/com/wk/chart/adapter/CandleAdapter.java`
  - K 线数据的组织与指标计算入口
  - 同时负责实时推送时的数据追加 / 更新判断

- `WKChart/src/main/java/com/wk/chart/calculate/CandleDataCalculate.java`
  - 指标算法实现

### 配置层

- `WKChart/src/main/java/com/wk/chart/compat/attribute/BaseAttribute.java`
  - 样式和交互总配置对象

- `WKChart/src/main/res/values/attrs.xml`
  - `ChartView` 的 XML 属性入口

- `WKChart/src/main/java/com/wk/chart/compat/config/IndexBuildConfig.java`
  - 指标默认参数与指标配置定义

### 设置与切换 UI

- `WKChart/src/main/java/com/wk/view/tab/ChartTabLayout.kt`
  - 时间周期和指标切换 UI

- `WKChart/src/main/java/com/wk/view/indexSetting/IndexManager.kt`
  - 指标配置持久化、异步加载与监听通知

## 6. 设计思想

这套项目的设计思想比较明确：

- 使用自绘图表引擎，而不是普通列表式或声明式 UI 拼装
- 交互、渲染调度、数据准备、具体绘制职责分离
- 用 `Module + Drawing` 在运行时组合图表能力
- 大量依赖配置对象和 XML attrs 做样式定制
- 绘制前先进行异步数据富化，尤其是指标计算
- 同一套引擎复用到不同图表类型，例如 K 线图、深度图

后续做扩展时，尽量顺着这套组合模型做，不要把页面业务逻辑直接塞进 Drawing 或 Render。

## 7. 常见功能应该怎么加

### 新增一个绘制层 / 视觉能力

适用于新增标签、标记、辅助线、提示层等。

1. 在 `com.wk.chart.drawing` 下新增 Drawing
2. 继承 `AbsDrawing`
3. 实现计算和绘制钩子
4. 在 `ChartLayout` 对应模块的构建逻辑里注册
5. 如有需要，补充点击 ID 和宿主回调
6. 如有需要，在 `attrs.xml` 和 `BaseAttribute` 中补属性

### 新增一个技术指标

适用于新增均线、震荡指标、趋势指标等。

1. 在 `IndexType` 中补类型定义
2. 如果指标可配置，在 `IndexBuildConfig` 中补默认参数
3. 在 `CandleDataCalculate` 中实现指标算法
4. 在 `CandleAdapter.buildData(...)` 中接入计算
5. 新增对应的 Drawing 来画线、柱、文字
6. 在 `ChartLayout` 里注册模块和 Drawing
7. 如果用户可以切换该指标，还要扩展 Tab / 指标设置页 / 持久化链路

### 修改手势或交互行为

优先从这里开始：

- `ChartView`
- `InteractiveHandler`
- `AbsRender`

常见场景：

- 长按高亮逻辑
- 单击选中逻辑
- 左滑 / 右滑加载逻辑
- fling 和越界滚动规则
- 实时模式下的游标行为

### 修改图表样式或主题

优先从这里开始：

- `BaseAttribute`
- `CandleAttribute`
- `DepthAttribute`
- `attrs.xml`
- `app/src/main/res/layout` 下的图表布局

除非某个样式天然只属于单个 Drawing，否则不要优先把颜色或尺寸硬编码进绘制类里。

## 8. 状态模型

这个项目的状态分布在多个层次：

- View / 布局状态：尺寸、可见数量、当前缩放、矩阵
- 模块状态：哪些模块启用，哪些附加指标启用
- 数据状态：当前 entry 集合，以及计算后的指标值
- 宿主状态：当前时间周期、数据展示模式、图表缓存
- 用户设置状态：指标配置的持久化结果

`ChartCache` 用来保存图表运行时状态，主要包括：

- 当前时间周期
- 当前缩放比例
- 当前滚动偏移
- 当前启用的模块 / 指标组合

恢复入口是 `ChartLayout.loadChartCache(...)`。

## 9. 代码风格与工程特征

这是一个 Java + Kotlin 混合工程，但图表核心引擎主要是 Java。

当前风格特征：

- 核心渲染和数据链路偏面向对象、类层级较多
- 通过继承暴露扩展点
- 配置对象大量使用 public field，而不是不可变模型
- XML attrs 被广泛用于控制 View 行为和视觉风格
- 仍然保留不少传统 Android 写法：`Handler`、`HandlerThread`、`PropertyChangeSupport`、`EventBus`、`AsyncTask`、`GlobalScope`

对后续开发的含义：

- 局部改动时优先保持现有风格一致
- 除非明确要求，不要突然把局部改成完全不同的架构流派
- 新增能力时，尽量沿用现有引擎分层，而不是绕开它单独写页面逻辑

## 10. 需要重点警惕的技术点

后续开发时，最容易踩坑的主要是这些：

### 异步时序比较脆弱

当前项目里已经存在通过 `postDelayed` 来规避初始化时序冲突的代码，说明初始化顺序是敏感点。

修改这些逻辑时要特别谨慎：

- Adapter 初始化顺序
- `setBuildConfig(...)`
- `setData(...)`
- `onViewInit()` 的调用时机
- 图表缓存恢复时机

### 渲染状态不是单点管理

一个视觉改动可能同时受这些因素影响：

- Adapter 数据状态
- Render 矩阵状态
- Module 启用状态
- 附加指标集合
- XML 属性配置

如果“代码改了但画面没变化”，不要只盯一个类，通常要从整条链路排查。

### 实时模式和分页模式行为不同

`DataDisplayType.REAL_TIME` 会改变以下行为：

- 禁用右侧加载
- 自动插入游标 Drawing
- 右侧滚动偏移不同
- 预期会接收推送更新

涉及加载、滚动、游标的改动，至少要在两种模式下都验证一次。

### 横竖屏切换是手动管理的

`ChartActivity` 不是完全依赖系统重建，而是手动保存图表缓存，再重建 UI 并恢复状态。不要默认它遵循标准的 Activity 重建模型。

### 指标配置是异步加载和异步保存的

`IndexManager` 会异步加载和异步保存指标配置，并在完成后通知监听者。因此不要假设第一次请求时配置一定立刻可用。

## 11. 建议阅读顺序

第一次进入仓库，建议按下面顺序读：

1. `app/src/main/java/com/wk/demo/activity/ChartActivity.java`
2. `WKChart/src/main/java/com/wk/chart/ChartLayout.java`
3. `WKChart/src/main/java/com/wk/chart/ChartView.java`
4. `WKChart/src/main/java/com/wk/chart/render/AbsRender.java`
5. `WKChart/src/main/java/com/wk/chart/adapter/AbsAdapter.java`
6. `WKChart/src/main/java/com/wk/chart/adapter/CandleAdapter.java`
7. `WKChart/src/main/java/com/wk/chart/calculate/CandleDataCalculate.java`
8. `WKChart/src/main/java/com/wk/chart/drawing/base/AbsDrawing.java`
9. `WKChart/src/main/java/com/wk/chart/compat/attribute/BaseAttribute.java`
10. `WKChart/src/main/java/com/wk/view/tab/ChartTabLayout.kt`
11. `WKChart/src/main/java/com/wk/view/indexSetting/IndexManager.kt`

这个顺序能最快把“页面怎么接图表”和“图表内部怎么运转”串起来。

## 12. 实战开发建议

落功能时，建议按下面的判断方式找切入点：

- 改“画什么”，优先判断应该落在 `Drawing`、`Module`、`Render` 还是 `Adapter`
- 改“切换逻辑”，优先看 `ChartActivity` 和 `ChartLayout`
- 改“数据结构或指标计算”，优先看 `CandleAdapter` 和计算类
- 改“样式”，优先看 attrs 和 attribute 类
- 改“横竖屏切换后是否保留”，优先检查 `ChartCache` 和恢复链路
- 如果 bug 只在加载更多或实时推送时出现，先怀疑异步时序，再去怀疑绘制代码

## 13. 构建环境概况

当前工程配置大致如下：

- Android Gradle Plugin：`8.13.2`
- Kotlin Android 插件：`2.3.0`
- Java 目标版本：`21`
- `compileSdkVersion`：`36`
- `minSdkVersion`：`26`

也就是说，构建工具链比较新，但应用架构风格仍偏传统 Android 自定义 View 体系。

## 14. 建议维护方式

给开发者和 AI 协作者：

- 先读这份文档
- 再按第 11 节的顺序读关键代码
- 除非明确要做架构重构，否则优先保持这套“图表引擎式”的设计方式
- `Drawing` 中禁止声明内部类、静态嵌套类、局部类和匿名类。某个 Drawing 专用的逻辑留在该 Drawing 中；公用逻辑可以提取为顶层类型。
- 把异步时序和状态恢复当成高敏感区域

给维护者：

- 一旦 Render、Adapter、Module、状态恢复链路有较大调整，及时更新此文档
- 如果将来新增新的图表类型，需要同步更新第 2、4、5、7 节
