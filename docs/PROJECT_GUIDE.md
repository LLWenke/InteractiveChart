# InteractiveChart Project Guide

## 1. Project Purpose

This repository is an Android charting project with two clear layers:

- `WKChart`: the reusable chart engine/library
- `app`: the demo shell used to load sample data, host screens, and exercise chart interactions

If you are making product or feature changes, most of the real work will happen in `WKChart`. The `app` module is mainly a reference integration.

## 2. Module Layout

### `WKChart`

Core chart engine.

Key packages:

- `com.wk.chart`: core view, render, module, adapter, data, and enum abstractions
- `com.wk.chart.drawing`: concrete drawing units for candles, depth, grid, labels, highlight, cursor, indicators, etc.
- `com.wk.chart.module`: chart module containers such as main chart, index chart, depth chart, float overlays
- `com.wk.chart.render`: render coordinators (`CandleRender`, `DepthRender`)
- `com.wk.chart.adapter`: data adapters and async data-build pipeline
- `com.wk.chart.calculate`: indicator calculations
- `com.wk.chart.compat.attribute`: chart style/config objects
- `com.wk.view.tab`: tab UI for time period / index switching
- `com.wk.view.indexSetting`: indicator setting UI and persistence

### `app`

Demo and test harness.

Key areas:

- `MainActivity`: loads demo data and chooses history vs realtime mode
- `ChartActivity`: connects UI, adapters, chart layout, interaction callbacks, and state recovery
- `DataUtils`: loads local sample K-line and depth data from assets
- `PushService`: simulates realtime candle pushes

## 3. High-Level Architecture

The runtime architecture is layered like this:

1. `ChartActivity` or host screen wires data, tabs, loading state, and callbacks
2. `ChartLayout` builds and toggles chart modules for each `ChartView`
3. `ChartView` handles gestures, scale, fling, highlight, delayed actions, and invalidation
4. `AbsRender` computes visible ranges, matrices, layout, scroll bounds, and draw orchestration
5. `AbsModule` groups a set of drawings into one logical chart area
6. `AbsDrawing` subclasses do the actual visual work
7. `AbsAdapter` and concrete adapters prepare render data asynchronously
8. Indicator calculators enrich entries before render

This is not a typical MVVM page architecture. It is a custom rendering engine built around self-drawn views and runtime-composed drawing modules.

## 4. Core Runtime Flow

### App startup flow

1. `MainActivity` loads demo data with `DataUtils`
2. User chooses history or realtime mode
3. `ChartActivity` creates adapters and binds them to `ChartView`
4. `ChartLayout.initChart()` builds module trees for candle and depth charts
5. `ChartActivity.recoveryChartState()` applies default or cached tab/index/time state
6. `CandleAdapter` / `DepthAdapter` build render data asynchronously
7. Adapter state changes notify `ChartView`, which triggers layout or redraw

### Data-to-render flow

1. Host calls adapter methods such as `setData`, `addHeaderData`, `changeItem`
2. `AbsAdapter` schedules async work on `WorkThread`
3. Concrete adapter `buildData(...)` computes scale, time text, and indicators
4. UI-thread handler replaces `renderData`
5. Adapter fires `ObserverArg`
6. `ChartView` reacts by re-layout, data update, or redraw depending on event type

`CONFIG_UPDATE` refreshes indicators without resetting the viewport. `ChartView` removes its listener when detached and restores it when reattached. The host that owns the adapter calls `onDestroy()` once after the last chart has finished using it (see `ChartActivity`).

### Interaction flow

1. `ChartView` receives gesture input
2. It delegates zoom / scroll / highlight work to `AbsRender`
3. `AbsRender` updates matrices and visible indices
4. Optional callbacks bubble out through `InteractiveHandler`
5. `ChartActivity` uses these callbacks for left-load-more and other host behaviors

## 5. Most Important Classes

### Host and integration

- `app/src/main/java/com/wk/demo/activity/MainActivity.java`
  - Demo entry point
- `app/src/main/java/com/wk/demo/activity/ChartActivity.java`
  - Main integration example
  - Best file to read first when understanding how the engine is used

### Core view layer

- `WKChart/src/main/java/com/wk/chart/ChartView.java`
  - Interactive custom view
  - Handles gesture detector, scale detector, fling, highlight, loading state, and redraw entry points

- `WKChart/src/main/java/com/wk/chart/ChartLayout.java`
  - Builds chart modules
  - Enables/disables modules and attached indices
  - Caches and restores chart state

### Render layer

- `WKChart/src/main/java/com/wk/chart/render/AbsRender.java`
  - Core render coordinator
  - Owns matrices, scroll range, visible window, module layout, and draw sequencing

- `WKChart/src/main/java/com/wk/chart/render/CandleRender.java`
  - Candle-specific visible range and zoom behavior

- `WKChart/src/main/java/com/wk/chart/render/DepthRender.java`
  - Depth-specific rendering logic

### Module and drawing layer

- `WKChart/src/main/java/com/wk/chart/module/AbsModule.java`
  - Base module container

- `WKChart/src/main/java/com/wk/chart/drawing/base/AbsDrawing.java`
  - Base drawing unit
  - New visuals are usually added here via new drawing classes plus module wiring

### Data and indicator layer

- `WKChart/src/main/java/com/wk/chart/adapter/AbsAdapter.java`
  - Async data preparation, state propagation, animation bridge

- `WKChart/src/main/java/com/wk/chart/adapter/CandleAdapter.java`
  - Candle data model orchestration
  - Computes indicators and handles realtime push behavior

- `WKChart/src/main/java/com/wk/chart/calculate/CandleDataCalculate.java`
  - Indicator math implementation

### Configuration layer

- `WKChart/src/main/java/com/wk/chart/compat/attribute/BaseAttribute.java`
  - Main visual and interaction config object

- `WKChart/src/main/res/values/attrs.xml`
  - XML attributes for `ChartView`

- `WKChart/src/main/java/com/wk/chart/compat/config/IndexBuildConfig.java`
  - Indicator config and default parameter definitions

### Settings and tab UI

- `WKChart/src/main/java/com/wk/view/tab/ChartTabLayout.kt`
  - Time and index switching UI

- `WKChart/src/main/java/com/wk/view/indexSetting/IndexManager.kt`
  - Indicator config persistence and listeners

## 6. Design Philosophy

The project is built around these ideas:

- Self-drawn chart engine instead of standard list-based or declarative UI composition
- Clear separation between interaction, render orchestration, data preparation, and low-level drawing
- Runtime composition of chart capabilities through `Module + Drawing`
- Heavy use of configuration objects and XML attrs for styling
- Async data enrichment before draw, especially for indicators
- Reuse of the same engine for different chart modes such as candle and depth

When extending the project, prefer preserving this composition model instead of introducing page-level logic directly into drawing or render classes.

## 7. How Features Are Usually Added

### Add a new visual overlay or drawing

Use this route when adding labels, markers, guide lines, or other drawable features.

1. Create a new drawing under `com.wk.chart.drawing`
2. Extend `AbsDrawing`
3. Implement computation and draw hooks
4. Register it in the relevant module builder inside `ChartLayout`
5. If needed, add a click ID and host callback handling
6. If needed, add attrs to `attrs.xml` and fields to `BaseAttribute`

### Add a new indicator

Use this route when adding a new technical index.

1. Add enum/type support in `IndexType`
2. Extend `IndexBuildConfig` default config if the indicator is configurable
3. Extend `CandleDataCalculate` with the indicator algorithm
4. Populate indicator values in `CandleAdapter.buildData(...)`
5. Add drawings for line/bar/label representation
6. Register module/drawing behavior in `ChartLayout`
7. If the indicator should be user-selectable, extend tab/index-setting UI and persistence

### Change gesture or interaction behavior

Start from:

- `ChartView`
- `InteractiveHandler`
- `AbsRender`

Typical examples:

- long press behavior
- single-tap selection
- load-more behavior
- fling or overscroll rules
- cursor behavior in realtime mode

### Change chart style or theme

Start from:

- `BaseAttribute`
- `CandleAttribute`
- `DepthAttribute`
- `attrs.xml`
- chart XML layouts in `app/src/main/res/layout`

Avoid hardcoding style values inside drawing code unless the style is truly intrinsic.

## 8. State and Configuration Model

There are several layers of state:

- View/layout state: size, visible count, current scale, matrices
- Module state: enabled module set and attached index set
- Data state: current entries and derived indicator values
- Host state: selected time type, loading mode, cached chart state
- User settings state: persisted indicator configuration

`ChartCache` stores runtime chart state such as:

- selected time type
- current scale
- scroll offsets
- enabled module/index combination

This cache is restored through `ChartLayout.loadChartCache(...)`.

## 9. Code Style and Conventions

The codebase is mixed Java + Kotlin, but the core engine is primarily Java.

Observed conventions:

- Core rendering and data pipeline are object-oriented and class-heavy
- Inheritance is used for engine extension points
- Configuration is often public-field based instead of immutable models
- XML attrs are used extensively for view behavior and style
- Android legacy patterns are still present: `Handler`, `HandlerThread`, `PropertyChangeSupport`, `EventBus`, `AsyncTask`, `GlobalScope`

Implications for future work:

- Match the existing style when making local changes
- Do not force a partial migration to a completely different architecture unless explicitly requested
- Keep new features consistent with the existing engine layering

## 10. Important Technical Caveats

These are the main risk areas for future AI contributors.

### Async timing is fragile

The project already contains timing-based coordination in `ChartActivity`, including delayed recovery after adapter setup. This suggests initialization ordering is sensitive.

Be careful when changing:

- adapter initialization order
- `setBuildConfig(...)`
- `setData(...)`
- immediate calls to `onViewInit()`
- chart state recovery timing

### Rendering state is distributed

A visible change may require touching multiple places:

- adapter data state
- render matrices
- module enable flags
- attached indicator sets
- XML attributes

If a change “does not show up”, verify all layers instead of editing only one class.

### Realtime and paging modes differ

`DataDisplayType.REAL_TIME` changes behavior:

- right-load is disabled
- a cursor drawing is inserted
- scroll offsets differ
- push updates are expected

Any change around loading or cursor behavior should be tested in both modes.

### Orientation changes are custom-managed

`ChartActivity` manually saves chart cache and rebuilds UI on configuration changes. Do not assume standard fragment/activity recreation patterns are being used.

### Indicator settings are persisted asynchronously

`IndexManager` loads and saves indicator config asynchronously and notifies listeners later. Do not assume settings are immediately available on first request.

## 11. Recommended Reading Order For New AI Agents

If you are new to the repository, read in this order:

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

This gives the fastest path from integration to engine internals.

## 12. Practical Development Guidance

When implementing changes, follow these heuristics:

- If the feature changes what is displayed, first identify whether it belongs to `Drawing`, `Module`, `Render`, or `Adapter`
- If the feature changes chart switching behavior, start from `ChartActivity` and `ChartLayout`
- If the feature changes data shape or indicator calculation, start from `CandleAdapter` and calculator classes
- If the feature changes style, start from attrs and attribute classes
- If a change must survive rotation or screen mode switch, inspect `ChartCache` and state recovery
- If a bug appears only after loading more or realtime push, inspect async ordering before changing rendering code

## 13. Build Environment Snapshot

Current project configuration:

- Android Gradle Plugin: `8.13.2`
- Kotlin Android plugin: `2.3.0`
- Java target: `21`
- `compileSdkVersion`: `36`
- `minSdkVersion`: `26`

This means the build toolchain is modern even though parts of the app architecture are legacy in style.

## 14. Suggested Documentation Usage

For AI collaborators and developers:

- Read this file first
- Then read the files listed in section 11
- Preserve the project’s engine-oriented architecture unless a deliberate refactor is requested
- Treat async timing and state restoration as sensitive areas

For human maintainers:

- Keep this file updated whenever major render, adapter, module, or state-flow changes are made
- If a new chart type is added, update sections 2, 4, 5, and 7
