package cn.aeth520.yuki.util.team;

import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTeams;

public final class EntityPredicates {

    private EntityPredicates() {
    }

    public static boolean canBePushedBy(EntityTeam entityTeam, EntityTeam playersTeam) {
        final WrapperPlayServerTeams.CollisionRule sourceRule = resolveRule(entityTeam);
        if (sourceRule == WrapperPlayServerTeams.CollisionRule.NEVER) return false;

        final WrapperPlayServerTeams.CollisionRule targetRule = resolveRule(playersTeam);
        if (targetRule == WrapperPlayServerTeams.CollisionRule.NEVER) return false;

        final boolean sameTeam = entityTeam != null && entityTeam.equals(playersTeam);

        final boolean pushesOwnTeam = sourceRule == WrapperPlayServerTeams.CollisionRule.PUSH_OWN_TEAM
                || targetRule == WrapperPlayServerTeams.CollisionRule.PUSH_OWN_TEAM;
        if (pushesOwnTeam && sameTeam) return false;

        final boolean pushesOtherTeams = sourceRule == WrapperPlayServerTeams.CollisionRule.PUSH_OTHER_TEAMS
                || targetRule == WrapperPlayServerTeams.CollisionRule.PUSH_OTHER_TEAMS;
        return !pushesOtherTeams || sameTeam;
    }

    private static WrapperPlayServerTeams.CollisionRule resolveRule(EntityTeam team) {
        return team == null ? WrapperPlayServerTeams.CollisionRule.ALWAYS : team.getCollisionRule();
    }
}
