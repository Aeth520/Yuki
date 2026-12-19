package cn.aeth520.yuki.data.block;

import com.github.retrooper.packetevents.util.Vector3d;
import com.github.retrooper.packetevents.util.Vector3i;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@AllArgsConstructor
@Getter
@Setter
public class BlockPrediction {
    private List<Vector3i> forBlockUpdate;
    private Vector3i blockPosition;
    int originalBlockId;
    private Vector3d playerPosition;
}
