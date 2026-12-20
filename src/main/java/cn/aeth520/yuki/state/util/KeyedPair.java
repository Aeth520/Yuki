package cn.aeth520.yuki.state.util;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public final class KeyedPair<X, Y> {
    private X x;
    private Y y;
}
