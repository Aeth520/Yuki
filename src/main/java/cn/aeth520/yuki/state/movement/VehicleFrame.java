package cn.aeth520.yuki.state.movement;

import cn.aeth520.yuki.state.util.Pair;
import cn.aeth520.yuki.util.enums.BoatEntityStatus;

import com.github.retrooper.packetevents.util.Vector3d;

import java.util.concurrent.ConcurrentLinkedQueue;

public class VehicleFrame {
    public boolean boatUnderwater = false;
    public double lastYd;
    public double midTickY;
    public float landFriction;
    public BoatEntityStatus status;
    public BoatEntityStatus oldStatus;
    public double waterLevel;
    public float nextVehicleHorizontal = 0f;
    public float nextVehicleForward = 0f;
    public float vehicleHorizontal = 0f;
    public float vehicleForward = 0f;
    public boolean lastDummy = false;
    public boolean wasVehicleSwitch = false;
    public ConcurrentLinkedQueue<Pair<Integer, Vector3d>> vehicleTeleports = new ConcurrentLinkedQueue<>();
    public float nextHorseJump = 0;
    public float horseJump = 0;
    public boolean horseJumping = false;
    public int camelDashCooldown;
}
