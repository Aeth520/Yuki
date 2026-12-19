package cn.aeth520.yuki.util.lists;

import lombok.Getter;

@Getter
public class Tuple<X, Y> {
    private final X x;
    private final Y y;

    public Tuple(X first, Y second) {
        this.x = first;
        this.y = second;
    }

}
