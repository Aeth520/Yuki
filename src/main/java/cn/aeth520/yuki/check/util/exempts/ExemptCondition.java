package cn.aeth520.yuki.check.util.exempts;

/**
 * Dynamic condition for exempt evaluation.
 * Evaluated per-check, per-packet to determine if the check should be skipped.
 */
@FunctionalInterface
public interface ExemptCondition {
    /**
     * @param context arbitrary context object (e.g. PlayerSession, PacketReceiveEvent)
     * @return true if the check should be exempt
     */
    boolean assume(Object context);
}
