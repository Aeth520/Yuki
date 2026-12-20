package cn.aeth520.yuki.data.util;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public final class KeyedPair<X, Y> {
    private X x;
    private Y y;
}
