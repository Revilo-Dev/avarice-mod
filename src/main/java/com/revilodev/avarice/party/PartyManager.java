package com.revilodev.avarice.party;

import com.revilodev.avarice.dungeon.DungeonRunManager;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class PartyManager {
    private static final Map<MinecraftServer, State> STATES = new WeakHashMap<>();

    private PartyManager() { }

    public static boolean create(ServerPlayer leader, String name) {
        State state = state(leader.level().getServer());
        if (state.memberToLeader.containsKey(leader.getUUID()) || name == null || name.isBlank()) return false;
        Party party = new Party(name.trim(), leader.getUUID());
        state.partiesByLeader.put(leader.getUUID(), party);
        state.memberToLeader.put(leader.getUUID(), leader.getUUID());
        refreshHud(leader);
        return true;
    }

    public static boolean invite(ServerPlayer leader, ServerPlayer target) {
        Party party = partyOf(leader);
        if (party == null || !party.leader.equals(leader.getUUID())
                || state(leader.level().getServer()).memberToLeader.containsKey(target.getUUID())) return false;
        state(leader.level().getServer()).invites.put(target.getUUID(), leader.getUUID());
        target.sendSystemMessage(Component.literal(leader.getName().getString() + " invited you to party " + party.name + ". ")
                .append(Component.literal("[ACCEPT]").withStyle(style -> style.withColor(ChatFormatting.GREEN)
                        .withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand("/party accept"))
                        .withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(Component.literal("Join " + party.name))))));
        return true;
    }

    public static boolean accept(ServerPlayer player) {
        State state = state(player.level().getServer());
        UUID leaderId = state.invites.remove(player.getUUID());
        Party party = leaderId == null ? null : state.partiesByLeader.get(leaderId);
        if (party == null || state.memberToLeader.containsKey(player.getUUID())) return false;
        party.members.add(player.getUUID());
        state.memberToLeader.put(player.getUUID(), leaderId);
        broadcast(player.level().getServer(), party, Component.literal(player.getName().getString() + " joined the party.").withStyle(ChatFormatting.GREEN));
        refreshHud(player);
        return true;
    }

    public static boolean decline(ServerPlayer player) {
        return state(player.level().getServer()).invites.remove(player.getUUID()) != null;
    }

    public static boolean leave(ServerPlayer player) {
        State state = state(player.level().getServer());
        Party party = partyOf(player);
        if (party == null || party.leader.equals(player.getUUID())) return false;
        DungeonRunManager.get(player.level().getServer()).removeParticipant(player);
        party.members.remove(player.getUUID());
        state.memberToLeader.remove(player.getUUID());
        broadcast(player.level().getServer(), party, Component.literal(player.getName().getString() + " left the party.").withStyle(ChatFormatting.YELLOW));
        refreshHud(player);
        refreshHud(player.level().getServer(), party);
        return true;
    }

    public static boolean disband(ServerPlayer leader) {
        State state = state(leader.level().getServer());
        Party party = partyOf(leader);
        if (party == null || !party.leader.equals(leader.getUUID())) return false;
        DungeonRunManager.get(leader.level().getServer()).abandonRun(leader);
        state.partiesByLeader.remove(leader.getUUID());
        for (UUID member : party.members) state.memberToLeader.remove(member);
        broadcast(leader.level().getServer(), party, Component.literal("Party disbanded.").withStyle(ChatFormatting.RED));
        refreshHud(leader.level().getServer(), party);
        return true;
    }

    public static Component status(ServerPlayer player) {
        Party party = partyOf(player);
        if (party == null) return Component.literal("You are not in a party.").withStyle(ChatFormatting.GRAY);
        String members = party.members.stream().map(id -> {
            ServerPlayer online = player.level().getServer().getPlayerList().getPlayer(id);
            return online == null ? "Offline" : online.getName().getString();
        }).reduce((first, second) -> first + ", " + second).orElse("None");
        return Component.literal("Party " + party.name + ": " + members).withStyle(ChatFormatting.AQUA);
    }

    public static boolean isInParty(ServerPlayer player) {
        return state(player.level().getServer()).memberToLeader.containsKey(player.getUUID());
    }

    public static boolean areInSameParty(ServerPlayer first, ServerPlayer second) {
        return areInSameParty(first.level().getServer(), first.getUUID(), second.getUUID());
    }

    public static boolean areInSameParty(MinecraftServer server, UUID first, UUID second) {
        UUID firstLeader = state(server).memberToLeader.get(first);
        return firstLeader != null && firstLeader.equals(state(server).memberToLeader.get(second));
    }

    public static UUID dungeonOwner(ServerPlayer player, UUID requestedOwner) {
        UUID leader = leaderOf(player.level().getServer(), player.getUUID());
        if (requestedOwner == null) return leader == null ? player.getUUID() : leader;
        if (requestedOwner.equals(player.getUUID())) return leader == null ? player.getUUID() : leader;
        return areInSameParty(player.level().getServer(), player.getUUID(), requestedOwner)
                ? leader : player.getUUID();
    }

    public static boolean canEnterDungeon(ServerPlayer player, UUID ownerId) {
        return ownerId == null || player.getUUID().equals(ownerId) || areInSameParty(player.level().getServer(), player.getUUID(), ownerId);
    }

    public static UUID leaderOf(MinecraftServer server, UUID member) {
        return state(server).memberToLeader.get(member);
    }

    public static int partySize(MinecraftServer server, UUID ownerId) {
        Party party = state(server).partiesByLeader.get(ownerId);
        return party == null ? 1 : party.members.size();
    }

    public static PartyHudData hudData(ServerPlayer viewer) {
        var manager = DungeonRunManager.get(viewer.level().getServer());
        var run = manager.findActiveRun(viewer.getUUID()).orElse(null);
        if (run == null) return new PartyHudData("", List.of());
        var players = manager.towerPlayers(run.runId());
        if (players.size() < 2 || !players.contains(viewer)) return new PartyHudData("", List.of());
        var ids = run.participants().stream().sorted().toList();
        var members = players.stream().filter(player -> player != viewer)
                .map(player -> new com.revilodev.avarice.network.PartyHudPayload.Member(player.getName().getString(),
                        player.getHealth(), player.getMaxHealth(), com.revilodev.avarice.knowledge.Survey.peerColor(ids.indexOf(player.getUUID()))))
                .toList();
        var party = partyOf(viewer);
        return new PartyHudData(party == null ? "Party" : party.name, members);
    }

    public static void refreshHud(ServerPlayer player) {
        refreshHud(player.level().getServer(), partyOf(player));
        if (partyOf(player) == null) DungeonRunManager.get(player.level().getServer()).refreshPartyHud(player);
    }

    public static void refreshHud(MinecraftServer server, Party party) {
        if (party == null) return;
        for (UUID member : party.members) {
            ServerPlayer online = server.getPlayerList().getPlayer(member);
            if (online != null) DungeonRunManager.get(server).refreshPartyHud(online);
        }
    }

    public static void handleDisconnect(ServerPlayer player) {
        Party party = partyOf(player);
        if (party == null) return;
        if (party.leader.equals(player.getUUID())) DungeonRunManager.get(player.level().getServer()).abandonRun(player);
        else DungeonRunManager.get(player.level().getServer()).removeParticipant(player.getUUID());
        refreshHud(player.level().getServer(), party);
    }

    public static Party partyOf(ServerPlayer player) {
        UUID leader = leaderOf(player.level().getServer(), player.getUUID());
        return leader == null ? null : state(player.level().getServer()).partiesByLeader.get(leader);
    }

    private static void broadcast(MinecraftServer server, Party party, Component message) {
        for (UUID member : party.members) {
            ServerPlayer online = server.getPlayerList().getPlayer(member);
            if (online != null) online.sendSystemMessage(message);
        }
    }

    private static State state(MinecraftServer server) {
        return STATES.computeIfAbsent(server, ignored -> new State());
    }

    public record PartyHudData(String name, List<com.revilodev.avarice.network.PartyHudPayload.Member> members) {
        public PartyHudData {
            members = List.copyOf(members);
        }
    }

    public static final class Party {
        private final String name;
        private final UUID leader;
        private final Set<UUID> members = new HashSet<>();

        private Party(String name, UUID leader) {
            this.name = name;
            this.leader = leader;
            members.add(leader);
        }
    }

    private static final class State {
        private final Map<UUID, Party> partiesByLeader = new HashMap<>();
        private final Map<UUID, UUID> memberToLeader = new HashMap<>();
        private final Map<UUID, UUID> invites = new HashMap<>();
    }
}
