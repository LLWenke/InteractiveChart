package com.wk.chart.animator;

import android.animation.ValueAnimator;

import androidx.annotation.NonNull;

import com.wk.chart.entry.ValueEntry;
import com.wk.chart.interfaces.IAnimator;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

public class ChartAnimator<T extends IAnimator> extends ValueAnimator
        implements ValueAnimator.AnimatorUpdateListener {
    private final List<ValueEntry> targets = new ArrayList<>();
    private double[] values = new double[0]; // 每项的起点和终点
    private final AnimationListener<T> animationListener;
    private List<T> newList;
    private int position;

    public ChartAnimator(@NonNull AnimationListener<T> animationListener, long duration) {
        this.animationListener = animationListener;
        setDuration(duration);
        setFloatValues(0, 1);
        addUpdateListener(this);
    }

    public void startAnimator(List<T> oldList, List<T> newList, int position) {
        if (isRunning()) cancel();
        else clearAnimationData();
        this.position = position;
        if (getDuration() != 0L) {
            Map<Integer, ValueEntry[]> previous = oldList.get(position).getAnimatableValues();
            for (Map.Entry<Integer, ValueEntry[]> group : newList.get(position).getAnimatableValues().entrySet()) {
                addValues(previous.get(group.getKey()), group.getValue());
            }
        }
        if (targets.isEmpty()) {
            this.animationListener.onAnimation(position, newList);
        } else {
            this.newList = newList;
            start();
        }
    }

    @Override
    public void cancel() {
        clearAnimationData();
        super.cancel();
    }

    private void addValues(ValueEntry[] previous, ValueEntry[] next) {
        if (previous == null || next == null) return;
        for (int i = 0, size = Math.min(previous.length, next.length); i < size; i++) {
            ValueEntry begin = previous[i];
            ValueEntry end = next[i];
            if (begin == null || end == null || !Double.isFinite(end.value - begin.value)) continue;
            int offset = targets.size() * 2;
            if (offset == values.length) values = Arrays.copyOf(values, Math.max(16, offset * 2));
            values[offset] = begin.value;
            values[offset + 1] = end.value;
            targets.add(end);
        }
    }

    @Override
    public void onAnimationUpdate(ValueAnimator animation) {
        float fraction = animation.getAnimatedFraction();
        if (fraction == 0f || targets.isEmpty()) return;
        boolean finished = fraction == 1f;
        for (int i = 0, size = targets.size(); i < size; i++) {
            int offset = i * 2;
            double begin = values[offset];
            double end = values[offset + 1];
            targets.get(i).value = finished ? end : begin + (end - begin) * fraction;
        }
        List<T> data = newList;
        if (finished) clearAnimationData();
        this.animationListener.onAnimation(position, data);
    }

    private void clearAnimationData() {
        targets.clear();
        newList = null;
    }

    public interface AnimationListener<T extends IAnimator> {
        void onAnimation(int position, List<T> newList);
    }
}
