package cn.aeth520.yuki.check.type;

import cn.aeth520.yuki.api.AbstractCheck;
import cn.aeth520.yuki.util.update.RotationUpdate;

public interface RotationCheck extends AbstractCheck {

    default void process(final RotationUpdate rotationUpdate) {
    }
}
