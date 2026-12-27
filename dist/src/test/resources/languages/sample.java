package sample;

import java.util.List;
import java.util.function.Function;

/** Shapes. */
public abstract class Shape<T extends Comparable<T>> implements Runnable {
    // A constant.
    protected static final int MAX = 0x10;

    enum Color { RED, GREEN }

    @Deprecated
    <R> R[] map(List<? extends T> items, Function<T, R> function, R[] results) throws IllegalStateException {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i) == null || !(i < MAX))
                throw new IllegalStateException("bad" + i);
            results[i] = function.apply(items.get(i));
        }
        return results;
    }

    String describe(Object o, Color color) {
        Runnable r = () -> System.out.println("é");
        try {
            r.run();
        } catch (IllegalStateException | IllegalArgumentException e) {
            this.run();
        } finally {
            r = null;
        }
        switch (color) {
            case RED:
                return o instanceof String ? (String) o : "red";
            default:
                return new Object() { }.toString();
        }
    }
}
