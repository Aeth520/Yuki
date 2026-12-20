package cn.aeth520.yuki.util.lists;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Predicate;

/**
 * A bounded list that drops its oldest entries once it reaches capacity.
 *
 * <p>Detection code keeps sliding windows of samples: recent click intervals, rotation deltas,
 * ping differences. This class is that window. Adding beyond {@code maxSize} evicts from the
 * front, so {@code size()} never exceeds the configured capacity and iteration order stays
 * oldest to newest.
 *
 * <p>Backed by {@link ArrayList}: windows here are small (tens to a few hundred entries), so the
 * shifting cost of front eviction is cheaper than pointer chasing, and indexed access stays O(1).
 */
public final class EvictingList<T> extends ArrayList<T> {

    private final int maxSize;

    public EvictingList(int maxSize) {
        super(Math.max(1, maxSize));
        this.maxSize = Math.max(1, maxSize);
    }

    public EvictingList(Collection<? extends T> initial, int maxSize) {
        this(maxSize);
        addAll(initial);
    }

    public int getMaxSize() {
        return maxSize;
    }

    @Override
    public boolean add(T item) {
        boolean added = super.add(item);
        trim();
        return added;
    }

    @Override
    public boolean addAll(Collection<? extends T> items) {
        boolean added = super.addAll(items);
        trim();
        return added;
    }

    /**
     * True once the window holds at least {@code maxSize} samples, i.e. the analysis that follows
     * is no longer running on a partial window.
     */
    public boolean isFull() {
        return size() >= maxSize;
    }

    /** Arithmetic mean of the samples, or {@code 0.0} for an empty or non-numeric window. */
    public double average() {
        double sum = 0.0;
        int count = 0;
        for (T value : this) {
            if (value instanceof Number number) {
                sum += number.doubleValue();
                count++;
            }
        }
        return count == 0 ? 0.0 : sum / count;
    }

    /** The window as doubles, skipping non-numeric entries. */
    public List<Double> getAllValuesAsDouble() {
        List<Double> values = new ArrayList<>(size());
        for (T value : this) {
            if (value instanceof Number number) {
                values.add(number.doubleValue());
            }
        }
        return values;
    }

    /** A copy of the last {@code count} samples, oldest first. */
    public List<T> last(int count) {
        int from = Math.max(0, size() - count);
        return new ArrayList<>(subList(from, size()));
    }

    /** A copy of the window, oldest first. */
    public List<T> asList() {
        return new ArrayList<>(this);
    }

    /** Drop every sample matching the predicate, leaving the window otherwise intact. */
    public void evictIf(Predicate<? super T> predicate) {
        removeIf(predicate);
    }

    private void trim() {
        int excess = size() - maxSize;
        if (excess > 0) {
            subList(0, excess).clear();
        }
    }
}
