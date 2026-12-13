package cn.aeth520.yuki.check.type;

import cn.aeth520.yuki.api.AbstractCheck;
import cn.aeth520.yuki.util.update.VehiclePositionUpdate;

public interface VehicleCheck extends AbstractCheck {

    void process(final VehiclePositionUpdate vehicleUpdate);
}
