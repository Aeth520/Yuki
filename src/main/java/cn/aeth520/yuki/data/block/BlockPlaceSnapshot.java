package cn.aeth520.yuki.data.block;

import com.github.retrooper.packetevents.wrapper.PacketWrapper;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class BlockPlaceSnapshot {
    PacketWrapper<?> wrapper;
    boolean sneaking;
}
