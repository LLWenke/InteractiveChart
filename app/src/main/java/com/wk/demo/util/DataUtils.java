
package com.wk.demo.util;

import android.content.res.AssetManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.wk.chart.adapter.DepthAdapter;
import com.wk.chart.compat.Utils;
import com.wk.chart.entry.AbsEntry;
import com.wk.chart.entry.CandleEntry;
import com.wk.chart.entry.DepthEntry;
import com.wk.chart.enumeration.OrderMarkingTagType;
import com.wk.demo.model.DepthWrapper;

import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Random;
import java.util.concurrent.FutureTask;

/**
 * <p>股票测试数据</p>
 */

public class DataUtils {

    private static final String TAG = "DataUtils";
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());
    private static FutureTask<Void> task;
    private static int loadVersion;
    public static List<CandleEntry> candleEntries = Collections.emptyList();
    public static List<DepthEntry> depthEntries = Collections.emptyList();

    public static void loadData(AssetManager assets, LoadingListener listener) {
        if (task != null) task.cancel(true);
        int version = ++loadVersion;
        var cachedCandles = candleEntries;
        var cachedDepth = depthEntries;
        task = new FutureTask<>(() -> {
            var candles = Utils.listIsEmpty(cachedCandles) ? getCandleData(assets) : cachedCandles;
            var depth = Utils.listIsEmpty(cachedDepth) ? getDepthData(assets) : cachedDepth;
            mainHandler.post(() -> {
                if (version != loadVersion) return;
                task = null;
                candleEntries = candles;
                depthEntries = depth;
                listener.loadComplete();
            });
            return null;
        });
        new Thread(task, "DemoDataLoader").start();
    }

    private static String readAsset(AssetManager assets, String name) throws IOException {
        try (var reader = new InputStreamReader(assets.open(name), StandardCharsets.UTF_8)) {
            StringBuilder text = new StringBuilder();
            char[] buffer = new char[8192];
            int count;
            while ((count = reader.read(buffer)) != -1) text.append(buffer, 0, count);
            return text.toString();
        }
    }

    private static List<CandleEntry> getCandleData(AssetManager assets) {
        List<CandleEntry> dataList = new ArrayList<>();
        try {
            String kLineData = readAsset(assets, "kline1.txt");
            List<List<String>> lists = (new Gson()).fromJson(kLineData, new TypeToken<List<List<String>>>() {
            }.getType());
            Random random = new Random();
            for (List<String> list : lists) {
                String close = list.get(0);
                String high = list.get(1);
                String low = list.get(2);
                String open = list.get(3);
                long date = Long.parseLong(list.get(4));
                String volume = list.get(5);
                CandleEntry entry = new CandleEntry(open, high, low, close, volume, new Date(date));
                entry.setMarkerPointType(switch (random.nextInt(20)) {
                    case 1 -> OrderMarkingTagType.BUY;
                    case 2 -> OrderMarkingTagType.SELL;
                    default -> OrderMarkingTagType.NORMAL;
                });
                dataList.add(entry);
            }
        } catch (Exception e) {
            Log.e(TAG, "Unable to load candle data", e);
        }

        dataList.sort(Comparator.comparing(AbsEntry::getTime));

        return dataList;
    }

    private static List<DepthEntry> getDepthData(AssetManager assets) {
        try {
            String json = readAsset(assets, "depth_data.json");
            Gson gson = new Gson();
            DepthWrapper data = gson.fromJson(json, DepthWrapper.class);

            data.getBids().sort((arg1, arg0) -> arg0.getPrice()
                    .compareTo(arg1.getPrice()));

            data.getAsks().sort(Comparator.comparing(DepthWrapper.Depth::getPrice));

            List<DepthEntry> depthData = new ArrayList<>();
            BigDecimal totalAmount = BigDecimal.ZERO;
            for (int i = 0; i < data.getBids().size(); i++) {
                DepthWrapper.Depth item = data.getBids().get(i);
                totalAmount = totalAmount.add(item.getAmount());
                depthData.add(new DepthEntry(
                        item.getPrice().toPlainString(), item.getAmount().toPlainString(),
                        totalAmount.toPlainString(), DepthAdapter.BID, new Date()));
            }
            totalAmount = BigDecimal.ZERO;
            for (int i = 0; i < data.getAsks().size(); i++) {
                DepthWrapper.Depth item = data.getAsks().get(i);
                totalAmount = totalAmount.add(item.getAmount());
                depthData.add(new DepthEntry(
                        item.getPrice().toPlainString(), item.getAmount().toPlainString(),
                        totalAmount.toPlainString(), DepthAdapter.ASK, new Date()));
            }
            return depthData;
        } catch (Exception e) {
            Log.e(TAG, "Unable to load depth data", e);
        }
        return Collections.emptyList();
    }

    public static void destroy() {
        loadVersion++;
        if (null != task) {
            task.cancel(true);
            task = null;
        }
        candleEntries = Collections.emptyList();
        depthEntries = Collections.emptyList();
    }
}
