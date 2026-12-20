package cn.aeth520.yuki.util.lists;

import java.util.ArrayList;
import java.util.Collection;

/**
 * A bounded list that keeps the most recent {@code maxSize} entries.
 *
 * <p>Same windowing contract as {@link EvictingList}, but without any numeric analysis: this is
 * the plain "remember the last N things" container used for debug output and small histories.
 * Indexed access and iteration follow insertion order, oldest first.
 */
public final class EvictingQueue<T> extends ArrayList<T> {

    private final int maxSize;

    public EvictingQueue(int maxSize) {
        super(Math.max(1, maxSize));
        this.maxSize = Math.max(1, maxSize);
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

    private void trim() {
        int excess = size() - maxSize;
        if (excess > 0) {
            subList(0, excess).clear();
        }
    }
}
