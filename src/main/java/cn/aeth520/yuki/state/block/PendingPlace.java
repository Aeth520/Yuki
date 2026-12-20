package cn.aeth520.yuki.state.block;

import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class PendingPlace {
    PacketWrapper<?> wrapper;
    boolean sneaking;
}
