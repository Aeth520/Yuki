package cn.aeth520.yuki.util.team;

import cn.aeth520.yuki.player.PlayerSession;

import com.github.retrooper.packetevents.protocol.player.UserProfile;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerTeams;
import lombok.Getter;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

public final class EntityTeam {
    @Getter
    private final String name;
    @Getter
    private final Set<String> entries = new HashSet<>();
    private final PlayerSession player;
    @Getter
    private WrapperPlayServerTeams.CollisionRule collisionRule;

    public EntityTeam(PlayerSession player, String name) {
        this.player = player;
        this.name = name;
    }

    public void update(WrapperPlayServerTeams teams) {
        teams.getTeamInfo().ifPresent(info -> this.collisionRule = info.getCollisionRule());

        final TeamRegistry teamRegistry = player.checkIndex.getCheck(TeamRegistry.class);
        final WrapperPlayServerTeams.TeamMode mode = teams.getTeamMode();
        if (mode == WrapperPlayServerTeams.TeamMode.ADD_ENTITIES || mode == WrapperPlayServerTeams.TeamMode.CREATE) {
            label:
            for (String teamPlayer : teams.getPlayers()) {
                if (teamPlayer.equals(player.user.getName())) {
                    teamRegistry.setPlayerTeam(this);
                    continue;
                }

                for (UserProfile profile : player.clientEntities.profiles.values()) {
                    if (profile.getName() != null && profile.getName().equals(teamPlayer)) {
                        teamRegistry.addEntityToTeam(profile.getUUID().toString(), this);
                        continue label;
                    }
                }
                teamRegistry.addEntityToTeam(teamPlayer, this);

            }
        } else if (mode == WrapperPlayServerTeams.TeamMode.REMOVE_ENTITIES) {
            label:
            for (String teamPlayer : teams.getPlayers()) {
                if (teamPlayer.equals(player.user.getName())) {
                    teamRegistry.setPlayerTeam(null);
                    continue;
                }
                for (UserProfile profile : player.clientEntities.profiles.values()) {
                    if (profile.getName() != null && profile.getName().equals(teamPlayer)) {
                        String uuid = profile.getUUID().toString();
                        entries.remove(uuid);
                        teamRegistry.removeEntityFromTeam(uuid);
                        continue label;
                    }
                }

                teamRegistry.removeEntityFromTeam(teamPlayer);
                entries.remove(teamPlayer);
            }
        } else if (mode == WrapperPlayServerTeams.TeamMode.REMOVE) {
            EntityTeam playersTeam = teamRegistry.getPlayerTeam();

            if (playersTeam != null && playersTeam.name.equals(name)) {
                teamRegistry.setPlayerTeam(null);
            }

            for (String entry : entries) {
                teamRegistry.removeEntityFromTeam(entry);
            }
            entries.clear();
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof EntityTeam)) return false;
        return Objects.equals(getName(), ((EntityTeam) o).getName());
    }

    @Override
    public int hashCode() {
        return Objects.hash(getName());
    }
}
