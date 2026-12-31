package com.wk.demo;

import android.app.Application;

import com.wk.demo.util.DataUtils;

public class MyApp extends Application {
  @Override public void onLowMemory() {
    super.onLowMemory();
    DataUtils.destroy();
  }
}
