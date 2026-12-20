package cn.aeth520.yuki.state.movement;

import cn.aeth520.yuki.math.vector.Vec3d;
import cn.aeth520.yuki.player.PlayerSession;

import lombok.Getter;
import org.checkerframework.checker.nullness.qual.MonotonicNonNull;

import java.util.Objects;

public class MovementFrame {
    public FrameKind frameKind;
    public MovementFrame lastVector;
    public MovementFrame preUncertainty;
    public Vec3d vector;
    public @MonotonicNonNull Vec3d input;

    @Getter
    protected boolean isKnockback, firstBreadKb, isExplosion, firstBreadExplosion, isTrident, isZeroPointZeroThree, isSwimHop, isFlipSneaking, isFlipItem, isJump, isAttackSlow = false, isWithInput;

    public MovementFrame(Vec3d vector, MovementFrame lastVector, FrameKind frameKind) {
        this.vector = vector;
        this.lastVector = lastVector;
        this.frameKind = frameKind;

        if (lastVector != null) {
            isKnockback = lastVector.isKnockback;
            firstBreadKb = lastVector.firstBreadKb;
            isExplosion = lastVector.isExplosion;
            firstBreadExplosion = lastVector.firstBreadExplosion;
            isTrident = lastVector.isTrident;
            isZeroPointZeroThree = lastVector.isZeroPointZeroThree;
            isSwimHop = lastVector.isSwimHop;
            isFlipSneaking = lastVector.isFlipSneaking;
            isFlipItem = lastVector.isFlipItem;
            isJump = lastVector.isJump;
            preUncertainty = lastVector.preUncertainty;
            isAttackSlow = lastVector.isAttackSlow;
            input = lastVector.input;
            isWithInput = lastVector.isWithInput;
        }

        addVectorType(frameKind);
    }

    public MovementFrame(Vec3d vector, FrameKind frameKind) {
        this.vector = vector;
        this.frameKind = frameKind;
        addVectorType(frameKind);
    }

    /**
     * Whether this tick's knockback comes from a setback the plugin issued itself.
     * <p>
     * Setback knockback is server-forced displacement, and the client may already have moved at its
     * original velocity during the tick before receiving it, so it must never be used to punish the
     * player.
     */
    public boolean isSetbackKb(PlayerSession player) {
        if (!isKnockback) {
            return false;
        }
        final VelocityUpdate velocityUpdate = firstBreadKb ? player.firstBreadKB : player.likelyKB;
        return velocityUpdate != null && velocityUpdate.isSetback;
    }

    public MovementFrame returnNewModified(FrameKind type) {
        return new MovementFrame(vector, this, type);
    }

    public MovementFrame returnNewModified(Vec3d newVec, FrameKind type) {
        return new MovementFrame(newVec, this, type);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MovementFrame that = (MovementFrame) o;
        return isKnockback == that.isKnockback && firstBreadKb == that.firstBreadKb && isExplosion == that.isExplosion && firstBreadExplosion == that.firstBreadExplosion && isTrident == that.isTrident && isZeroPointZeroThree == that.isZeroPointZeroThree && isSwimHop == that.isSwimHop && isFlipSneaking == that.isFlipSneaking && isFlipItem == that.isFlipItem && isJump == that.isJump && isAttackSlow == that.isAttackSlow && frameKind == that.frameKind && Objects.equals(lastVector, that.lastVector) && Objects.equals(preUncertainty, that.preUncertainty) && Objects.equals(vector, that.vector);
    }

    @Override
    public int hashCode() {
        return Objects.hash(frameKind, lastVector, preUncertainty, vector, isKnockback, firstBreadKb, isExplosion, firstBreadExplosion, isTrident, isZeroPointZeroThree, isSwimHop, isFlipSneaking, isFlipItem, isJump, isAttackSlow, input, isWithInput);
    }

    public void addVectorType(FrameKind type) {
        switch (type) {
            case Knockback -> isKnockback = true;
            case FirstBreadKnockback -> firstBreadKb = true;
            case Explosion -> isExplosion = true;
            case FirstBreadExplosion -> firstBreadExplosion = true;
            case Trident -> isTrident = true;
            case ZeroPointZeroThree -> isZeroPointZeroThree = true;
            case Swimhop -> isSwimHop = true;
            case Flip_Sneaking -> isFlipSneaking = true;
            case Flip_Use_Item -> isFlipItem = true;
            case Jump -> isJump = true;
            case AttackSlow -> isAttackSlow = true;
            case WithInput -> isWithInput = true;
        }
    }

    @Override
    public String toString() {
        return "MovementFrame{" +
                "pointThree=" + isZeroPointZeroThree +
                ", vector=" + vector +
                '}';
    }

    public enum FrameKind {
        Normal,
        Swimhop,
        Climbable,
        Knockback,
        FirstBreadKnockback,
        HackyClimbable,
        Teleport,
        SkippedTicks,
        Explosion,
        FirstBreadExplosion,
        InputResult,
        WithInput,
        StuckMultiplier,
        Spectator,
        Dead,
        Jump,
        SurfaceSwimming,
        SwimmingSpace,
        BestVelPicked,
        Firework,
        Lenience,
        TridentJump,
        Trident,
        SlimePistonBounce,
        ZeroPointZeroThree,
        AttackSlow,
        Flip_Sneaking,
        Flip_Use_Item,
        EntityPushing
    }

    public static final class MoveVectorData extends MovementFrame {
        public int x;
        public int z;

        public MoveVectorData(Vec3d vector, MovementFrame lastVector, FrameKind frameKind, int x, int z) {
            super(vector, lastVector, frameKind);
            this.x = x;
            this.z = z;

            if (x != 0 || z != 0) {
                addVectorType(FrameKind.WithInput);
            }
        }

        public MoveVectorData(Vec3d vector, FrameKind frameKind, int x, int z) {
            super(vector, frameKind);
            this.x = x;
            this.z = z;

            if (x != 0 || z != 0) {
                addVectorType(FrameKind.WithInput);
            }
        }
    }
}
