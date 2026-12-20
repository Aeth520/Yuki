package cn.aeth520.yuki.check.movement.phase;

import cn.aeth520.yuki.block.collision.shape.CuboidShape;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Locks down the geometric predicate behind {@link Phase}.
 *
 * <p>Phase flags only when the new bounding box intersects a block box <b>and</b> the old one does
 * not. Both halves matter:</p>
 * <ul>
 *   <li>Dropping the new-box test makes every tick a flag.</li>
 *   <li>Dropping the old-box test turns every player standing on a slab, stair or snow layer into a
 *       cheater, because their box legitimately overlaps the partial block's collision shape.</li>
 * </ul>
 *
 * <p>{@link CuboidShape#isIntersected(CuboidShape)} is strict (epsilon-inclusive edges do not
 * count), which is what keeps "standing exactly on top of a block" out of the flag.</p>
 */
class PhaseCollisionTest {

    /** A full block occupying (0,0,0)-(1,1,1). */
    private static CuboidShape fullBlock() {
        return new CuboidShape(0, 0, 0, 1, 1, 1);
    }

    /** Standing player: 0.6 x 1.8 centred on the block centre, feet at y = 1. */
    private static CuboidShape standingOnTop() {
        return new CuboidShape(0.2, 1.0, 0.2, 0.8, 2.8, 0.8);
    }

    /** Same player one block lower — i.e. inside the block. */
    private static CuboidShape insideBlock() {
        return new CuboidShape(0.2, 0.0, 0.2, 0.8, 1.8, 0.8);
    }

    private static boolean shouldFlag(CuboidShape oldBB, CuboidShape newBB, CuboidShape box) {
        return newBB.isIntersected(box) && !oldBB.isIntersected(box);
    }

    @Test
    @DisplayName("moving from above the block into it is a phase")
    void enteringBlockFlags() {
        assertTrue(shouldFlag(standingOnTop(), insideBlock(), fullBlock()),
                "old box above the block, new box inside it — this is the phase case");
    }

    @Test
    @DisplayName("standing on top of a block is not a phase")
    void standingOnBlockDoesNotFlag() {
        final CuboidShape bb = standingOnTop();
        assertFalse(shouldFlag(bb, bb, fullBlock()),
                "a stationary player must never flag; the old-box half of the predicate prevents it");
    }

    @Test
    @DisplayName("already inside the block last tick is not a phase")
    void alreadyInsideDoesNotFlag() {
        final CuboidShape bb = insideBlock();
        assertFalse(shouldFlag(bb, bb, fullBlock()),
                "the flag means 'just entered'; if the old box was already intersecting, the "
                        + "client did not phase this tick");
    }

    @Test
    @DisplayName("partial block: standing on a slab is not a phase")
    void standingOnSlabDoesNotFlag() {
        // Bottom slab: collision shape (0,0,0)-(1,0.5,1).
        final CuboidShape slab = new CuboidShape(0, 0, 0, 1, 0.5, 1);
        final CuboidShape bb = new CuboidShape(0.2, 0.5, 0.2, 0.8, 2.3, 0.8);

        assertFalse(shouldFlag(bb, bb, slab),
                "feet exactly at the slab top must not count as an intersection");
    }

    @Test
    @DisplayName("horizontal phase into a wall flags")
    void enteringWallFlags() {
        final CuboidShape wall = new CuboidShape(1, 0, 0, 2, 2, 1);
        final CuboidShape before = new CuboidShape(0.2, 0, 0.2, 0.8, 1.8, 0.8);
        final CuboidShape after = new CuboidShape(0.9, 0, 0.2, 1.5, 1.8, 0.8);

        assertTrue(shouldFlag(before, after, wall));
    }

    @Test
    @DisplayName("moving away from a block does not flag")
    void leavingBlockDoesNotFlag() {
        final CuboidShape before = new CuboidShape(0.9, 0, 0.2, 1.5, 1.8, 0.8);
        final CuboidShape after = new CuboidShape(0.2, 0, 0.2, 0.8, 1.8, 0.8);
        final CuboidShape wall = new CuboidShape(1, 0, 0, 2, 2, 1);

        assertFalse(shouldFlag(before, after, wall),
                "leaving a block is the reverse transition and must not flag");
    }

    @Test
    @DisplayName("edge-adjacent boxes do not intersect")
    void touchingEdgesAreNotIntersection() {
        final CuboidShape a = new CuboidShape(0, 0, 0, 1, 1, 1);
        final CuboidShape b = new CuboidShape(1, 0, 0, 2, 1, 1);

        assertFalse(a.isIntersected(b), "shared face is contact, not penetration");
    }
}
