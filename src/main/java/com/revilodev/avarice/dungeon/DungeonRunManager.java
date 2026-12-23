package com.revilodev.avarice.dungeon;

import com.revilodev.avarice.Avarice;
import com.revilodev.avarice.world.AbyssManager;
import com.revilodev.avarice.world.AvariceDimensions;
import com.revilodev.avarice.currency.Coins;
import com.revilodev.avarice.network.Network;
import com.revilodev.avarice.network.PartyHudPayload;
import com.revilodev.avarice.persistence.PlayerDataStore;
import com.revilodev.avarice.party.PartyManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.revilodev.aura.abilities.AbilitiesAttachments;
import net.revilodev.aura.abilities.PlayerAbilities;

public final class DungeonRunManager {
    private static final int TERMINAL_HISTORY_LIMIT = 32;
    private static final Map<MinecraftServer, DungeonRunManager> INSTANCES = new WeakHashMap<>();

    private final MinecraftServer server;
    private final DungeonRunSavedData data;
    private final DungeonAreaAllocator allocator;
    private final FloorBuilder floors;
    private final AbyssManager abyss;
    private final DungeonTransition transitions;
    private final DungeonReturn returns;
    private final Map<UUID, DungeonDeck.RunState> deckStates = new HashMap<>();
    private final Map<UUID, com.revilodev.avarice.network.DungeonCompletePayload> pendingCompletion = new HashMap<>();

    private DungeonRunManager(MinecraftServer server) {
        this.server = server;
        this.data = DungeonRunSavedData.get(server);
        this.allocator = new DungeonAreaAllocator();
        this.floors = new FloorBuilder();
        this.abyss = new AbyssManager(server, data);
        this.transitions = new DungeonTransition(server, data, allocator, floors);
        this.returns = new DungeonReturn(server, data, allocator, floors, abyss);
        validateRestoredRuns();
    }

    public static synchronized DungeonRunManager get(MinecraftServer server) {
        return INSTANCES.computeIfAbsent(server, DungeonRunManager::new);
    }

    public DungeonOperationResult enterRun(ServerPlayer player) {
        if (player.level().dimension().equals(AvariceDimensions.DUNGEON)) {
            DungeonRun run = findActiveRun(player.getUUID()).orElse(null);
            return run == null
                    ? DungeonOperationResult.failure("message.avarice.run.none", null)
                    : DungeonOperationResult.success("message.avarice.run.recovered", run);
        }
        if (!player.level().dimension().equals(AvariceDimensions.ABYSS)
                && !abyss.teleport(player)) {
            return DungeonOperationResult.failure("message.avarice.dimension.missing", null);
        }
        return startRun(player);
    }

    public DungeonOperationResult startRun(ServerPlayer player) {
        if (!player.level().dimension().equals(AvariceDimensions.ABYSS)) {
            return DungeonOperationResult.failure("message.avarice.run.requires_abyss", null);
        }
        UUID ownerId = PartyManager.dungeonOwner(player, null);
        var existing = findActiveRun(player.getUUID()).orElse(null);
        if (existing != null && existing.status() == DungeonRunStatus.ACTIVE) return joinRun(player, existing);
        if (!ownerId.equals(player.getUUID())) {
            DungeonRun partyRun = data.activeRunOwnedBy(ownerId).orElse(null);
            clearRunsForPlayer(player.getUUID(), partyRun == null ? null : partyRun.runId());
            if (partyRun == null) return DungeonOperationResult.failure("message.avarice.run.none", null);
            return joinRun(player, partyRun);
        }
        clearRunsForPlayer(player.getUUID(), null);
        if (!abyss.ensureInitialized()) return DungeonOperationResult.failure("message.avarice.dimension.missing", null);
        data.pruneTerminalRuns(TERMINAL_HISTORY_LIMIT);
        OptionalInt allocation = allocator.allocate(data.allRuns());
        if (allocation.isEmpty()) return DungeonOperationResult.failure("message.avarice.run.capacity_reached", null);
        var dungeon = server.getLevel(AvariceDimensions.DUNGEON);
        if (dungeon == null) return DungeonOperationResult.failure("message.avarice.dimension.missing", null);
        floors.reset(dungeon, allocator.area(allocation.getAsInt()));
        DungeonRun created = DungeonRun.create(player.getUUID(), allocation.getAsInt(), DungeonLocation.fromPlayer(player), abyss.returnLocation(), tick());
        data.put(created);
        RespawnLoadouts.forget(player);
        DungeonRun preparing = created.changeStatus(DungeonRunStatus.PREPARING, tick());
        data.put(preparing);
        fillSouls(player);
        DungeonDeck.RunState state = createDeckState(player).orElseThrow();
        String retainedLoadout = PlayerDataStore.get(server).retainedLoadout(player.getUUID());
        if (!retainedLoadout.isEmpty() && DungeonDeck.selectRetainedLoadout(state, player.getUUID(), retainedLoadout, player.getRandom())) {
            if (!player.getPersistentData().getBooleanOr("avarice_prepared_loadout", false)) LoadoutPresetRegistry.byId(retainedLoadout).ifPresent(definition ->
                    LoadoutPresetRegistry.grant(player, LoadoutPresetRegistry.buildOption(definition, player.getRandom())));
            player.getPersistentData().remove("avarice_prepared_loadout");
            saveDeck(state);
            openSelectionMenus(preparing, state);
            return DungeonOperationResult.success("message.avarice.run.selection_required", preparing);
        }
        if (!retainedLoadout.isEmpty()) PlayerDataStore.get(server).setRetainedLoadout(player.getUUID(), "");
        openSelectionMenu(player);
        return DungeonOperationResult.success("message.avarice.run.loadout_required", preparing);
    }

    public DungeonOperationResult advanceFloor(ServerPlayer player) {
        DungeonRun run = findActiveRun(player.getUUID()).orElse(null);
        if (run == null) return DungeonOperationResult.failure("message.avarice.run.none", null);
        int personalFloor = PlayerFloors.floor(player, run);
        if (personalFloor > 0 && personalFloor < run.currentFloor()) {
            if (!transitions.restorePlayer(player, run, personalFloor + 1)) return reject(run, "message.avarice.run.teleport_failed");
            fillSouls(player);
            player.setHealth(player.getMaxHealth());
            DeckEffects.refill(player);
            syncDungeonModifiers(player);
            return DungeonOperationResult.success("message.avarice.run.floor_entered", run);
        }
        if (!isRunOwner(player, run)) return reject(run, "message.avarice.run.owner_required");
        if (run.status() == DungeonRunStatus.TRANSITIONING) return reject(run, "message.avarice.run.transitioning");
        if (run.status() != DungeonRunStatus.ACTIVE) return reject(run, "message.avarice.run.invalid_transition");
        if (run.currentFloor() >= FloorBuilder.MAX_FLOOR) return reject(run, "message.avarice.run.final_floor");
        DungeonDeck.RunState state = deckStates.get(run.runId());
        if (state != null && state.phase() != DungeonDeck.Phase.ACTIVE) {
            openSelectionMenus(run, state);
            return reject(run, "message.avarice.run.selection_required");
        }
        if (state == null) return reject(run, "message.avarice.run.selection_required");
        DungeonDeck.prepareFloor(state, run.currentFloor() + 1, player.getRandom());
        saveDeck(state);
        openSelectionMenus(run, state);
        return DungeonOperationResult.success("message.avarice.run.selection_required", run);
    }

    public void floorEntered(DungeonRun run, List<ServerPlayer> participants) {
        for (ServerPlayer participant : participants) {
            fillSouls(participant);
            DeckEffects.refill(participant);
        }
        DungeonDeck.RunState state = deckStates.get(run.runId());
        if (state == null || participants.isEmpty()) return;
        saveDeck(state);
        openSelectionMenus(run, state);
    }

    public void replenishUtilities(DungeonRun run, List<ServerPlayer> participants) {
        DungeonDeck.RunState state = deckStates.get(run.runId());
        if (state == null) return;
        for (ServerPlayer participant : participants) {
            String loadoutId = state.activeLoadouts().get(participant.getUUID());
            if (loadoutId != null) {
                LoadoutPresetRegistry.replenishUtility(participant, loadoutId);
                LoadoutPresetRegistry.advanceTier(participant, loadoutId, run.currentFloor());
            }
        }
    }

    public DungeonOperationResult completeRun(ServerPlayer player) {
        DungeonRun run = findActiveRun(player.getUUID()).orElse(null);
        if (run == null) return DungeonOperationResult.failure("message.avarice.run.none", null);
        if (!isRunOwner(player, run)) return reject(run, "message.avarice.run.owner_required");
        if (run.status() != DungeonRunStatus.ACTIVE || run.currentFloor() != FloorBuilder.MAX_FLOOR) {
            return reject(run, "message.avarice.run.not_complete");
        }
        var payloads = completion(run, true);
        DungeonOperationResult result = returns.returnRun(run, DungeonRunStatus.COMPLETED);
        if (result.success()) {
            deckStates.remove(run.runId());
            sendCompletion(payloads);
        }
        return result;
    }

    public DungeonOperationResult exitDungeon(ServerPlayer player) {
        if (!player.level().dimension().equals(AvariceDimensions.DUNGEON)) {
            return DungeonOperationResult.failure("message.avarice.gateway.wrong_dimension", null);
        }
        DungeonRun run = findActiveRun(player.getUUID()).orElse(null);
        if (run == null) return DungeonOperationResult.failure("message.avarice.run.none", null);
        if (!isRunOwner(player, run)) return removeParticipant(player);
        var payloads = completion(run, true);
        DungeonOperationResult result = returns.returnRun(run, DungeonRunStatus.COMPLETED);
        if (result.success()) {
            deckStates.remove(run.runId());
            sendCompletion(payloads);
        }
        return result;
    }

    public DungeonOperationResult abandonRun(ServerPlayer player) {
        DungeonRun run = findActiveRun(player.getUUID()).orElse(null);
        if (run == null) return DungeonOperationResult.failure("message.avarice.run.none", null);
        if (!isRunOwner(player, run)) return removeParticipant(player);
        DungeonOperationResult result = returns.returnRun(run, DungeonRunStatus.ABANDONED);
        if (result.success()) deckStates.remove(run.runId());
        return result;
    }

    public DungeonOperationResult bail(ServerPlayer player) {
        DungeonRun run = findActiveRun(player.getUUID()).orElse(null);
        if (run == null || !player.level().dimension().equals(AvariceDimensions.DUNGEON) || run.status() != DungeonRunStatus.ACTIVE)
            return DungeonOperationResult.failure("message.avarice.run.none", run);
        if (!Bailout.ready(player, run.runId())) return DungeonOperationResult.failure("message.avarice.run.bail_snapshot_missing", run);
        if (!leaveDungeon(player)) return DungeonOperationResult.failure("message.avarice.run.teleport_failed", run);
        Coins.finish(player, false);
        if (run.participants().size() == 1) terminateAndReset(run, DungeonRunStatus.ABANDONED);
        else {
            DungeonRun updated = run.removeParticipant(player.getUUID(), tick());
            data.put(updated);
            var state = deckStates.get(run.runId());
            if (state != null) { state.removeParticipant(player.getUUID()); saveDeck(state); }
        }
        Bailout.restore(player, run.runId());
        syncDungeonModifiers(player);
        player.closeContainer();
        return DungeonOperationResult.success("message.avarice.run.bailed", run);
    }

    public DungeonOperationResult failRun(ServerPlayer player) {
        DungeonRun run = findActiveRun(player.getUUID()).orElse(null);
        if (run == null) return DungeonOperationResult.failure("message.avarice.run.none", null);
        DungeonOperationResult result = returns.returnRun(run, DungeonRunStatus.FAILED);
        if (result.success()) deckStates.remove(run.runId());
        return result;
    }

    public DungeonOperationResult failAfterDeath(ServerPlayer player) {
        Bailout.died(player);
        DungeonRun run = findActiveRun(player.getUUID()).orElse(null);
        if (run == null) return DungeonOperationResult.failure("message.avarice.run.none", null);
        PlayerDataStore store = PlayerDataStore.get(server);
        pendingCompletion.put(player.getUUID(), completion(run, false, player));
        Coins.finish(player, false);
        if (run.participants().size() > 1) {
            Summons.get(server).died(player, run);
            store.setRetainedLoadout(player.getUUID(), "");
            clearInventory(player);
            PlayerFloors.set(player, run, 0);
            var state = deckStates.get(run.runId());
            if (state != null && state.ownerId().equals(player.getUUID())) {
                towerPlayers(run.runId(), run.currentFloor()).stream().findFirst().ifPresent(member -> state.setOwner(member.getUUID()));
                saveDeck(state);
            }
            return DungeonOperationResult.success("message.avarice.run.failed", run);
        }
        for (UUID participant : run.participants()) {
            store.setRetainedLoadout(participant, "");
            ServerPlayer online = server.getPlayerList().getPlayer(participant);
            if (online != null) clearInventory(online);
        }
        DungeonRun terminal = terminateAndReset(run, DungeonRunStatus.FAILED, player.getUUID());
        return DungeonOperationResult.success("message.avarice.run.failed", terminal);
    }

    public void flushCompletion(ServerPlayer player) {
        var payload = pendingCompletion.remove(player.getUUID());
        if (payload != null) Network.sendDungeonComplete(player, payload);
    }

    public DungeonOperationResult endRun(ServerPlayer player) {
        DungeonRun result = null;
        for (DungeonRun run : data.allRuns()) {
            if (run.status().isTerminal() || !run.participants().contains(player.getUUID())) continue;
            if (isRunOwner(player, run)) {
                result = terminateAndReset(run, DungeonRunStatus.ABANDONED);
            } else {
                result = removeParticipantFromRun(run, player.getUUID());
            }
        }
        if (result == null) return DungeonOperationResult.success("message.avarice.run.returned", null);
        player.closeContainer();
        if (player.level().dimension().equals(AvariceDimensions.DUNGEON)) leaveDungeon(player);
        return DungeonOperationResult.success("message.avarice.run.returned", result);
    }

    public DungeonOperationResult restartRun(ServerPlayer player) {
        DungeonRun run = findActiveRun(player.getUUID()).orElse(null);
        if (run != null) {
            DungeonOperationResult ended = endRun(player);
            if (!ended.success()) return ended;
        }
        if (!player.level().dimension().equals(AvariceDimensions.ABYSS)) {
            if (!abyss.teleport(player)) return DungeonOperationResult.failure("message.avarice.dimension.missing", null);
        }
        return startRun(player);
    }

    public void reconcileOutsideRun(ServerPlayer player) {
        if (player.level().dimension().equals(AvariceDimensions.DUNGEON)) return;
        DungeonRun run = findActiveRun(player.getUUID()).orElse(null);
        if (run == null) return;
        if (PlayerFloors.returning(player, run) || player.getPersistentData().getBooleanOr("avarice_choose_loadout", false)) return;
        if (run.status() == DungeonRunStatus.ACTIVE
                || run.status() == DungeonRunStatus.TRANSITIONING && run.currentFloor() > 0) {
            if (isRunOwner(player, run)) terminateAndReset(run, DungeonRunStatus.FAILED);
            else removeParticipant(player.getUUID());
        }
    }

    public DungeonOperationResult removeParticipant(ServerPlayer player) {
        DungeonOperationResult result = removeParticipant(player.getUUID());
        if (result.success()) {
            player.closeContainer();
            leaveDungeon(player);
            Coins.finish(player, true);
        }
        return result;
    }

    public DungeonOperationResult removeParticipant(UUID playerId) {
        DungeonRun run = findActiveRun(playerId).orElse(null);
        if (run == null || isRunOwner(playerId, run)) return DungeonOperationResult.failure("message.avarice.run.none", run);
        DungeonRun updated = run.removeParticipant(playerId, tick());
        data.put(updated);
        DungeonDeck.RunState state = deckStates.get(run.runId());
        if (state != null) state.removeParticipant(playerId);
        if (state != null && state.participants().isEmpty()) deckStates.remove(run.runId());
        return DungeonOperationResult.success("message.avarice.run.returned", updated);
    }

    public DungeonOperationResult enterAbyss(ServerPlayer player) {
        Optional<DungeonRun> active = findActiveRun(player.getUUID());
        if (active.isPresent() && !isRunOwner(player, active.get())) return removeParticipant(player);
        if (active.isPresent()) {
            DungeonOperationResult result = returns.returnRun(active.get(), DungeonRunStatus.ABANDONED);
            if (result.success()) deckStates.remove(active.get().runId());
            return result;
        }
        if (!leaveDungeon(player)) return DungeonOperationResult.failure("message.avarice.dimension.missing", null);
        return DungeonOperationResult.success("message.avarice.abyss.entered", null);
    }

    public boolean initializeAbyss() {
        return abyss.ensureInitialized();
    }

    public DungeonOperationResult handleGateway(ServerPlayer player) {
        if (player.level().dimension().equals(AvariceDimensions.ABYSS)) return startRun(player);
        if (!player.level().dimension().equals(AvariceDimensions.DUNGEON)) {
            return DungeonOperationResult.failure("message.avarice.gateway.wrong_dimension", null);
        }
        DungeonRun run = findActiveRun(player.getUUID()).orElse(null);
        if (run == null) return DungeonOperationResult.failure("message.avarice.run.none", null);
        return PlayerFloors.floor(player, run) == FloorBuilder.MAX_FLOOR ? completeRun(player) : advanceFloor(player);
    }

    public boolean combatReady(UUID runId) {
        var state = deckStates.get(runId);
        return state != null && state.phase() == DungeonDeck.Phase.ACTIVE;
    }

    public boolean participant(UUID runId, UUID playerId) {
        var state = deckStates.get(runId);
        return state != null && state.participants().contains(playerId);
    }

    public boolean hasLoadout(UUID runId, UUID playerId) {
        var state = deckStates.get(runId);
        return state != null && state.activeLoadouts().containsKey(playerId);
    }

    public List<ServerPlayer> towerPlayers(UUID runId) {
        var run = data.get(runId).orElse(null);
        if (run == null || run.status() != DungeonRunStatus.ACTIVE) return List.of();
        return run.participants().stream().sorted().map(server.getPlayerList()::getPlayer)
                .filter(java.util.Objects::nonNull)
                .filter(player -> player.isAlive() && !player.isSpectator()
                        && !PlayerFloors.returning(player, run)
                        && player.level().dimension().equals(AvariceDimensions.DUNGEON))
                .toList();
    }

    public List<ServerPlayer> towerPlayers(UUID runId, int floor) {
        var run = data.get(runId).orElse(null);
        return run == null ? List.of() : towerPlayers(runId).stream().filter(player -> PlayerFloors.floor(player, run) == floor).toList();
    }

    public void readyLoadout(ServerPlayer player, String loadout) {
        var run = findActiveRun(player.getUUID()).orElse(null);
        if (run == null) return;
        var state = deckStates.get(run.runId());
        if (state == null) return;
        state.equipParticipant(player.getUUID(), loadout);
        saveDeck(state);
        RunStats.begin(player, run.runId());
        if (run.status() == DungeonRunStatus.ACTIVE) {
            int floor = PlayerFloors.returning(player, run) ? FloorBuilder.MIN_FLOOR : run.currentFloor();
            if (!transitions.restorePlayer(player, run, floor)) {
                player.sendSystemMessage(Component.translatable("message.avarice.run.teleport_failed"));
                return;
            }
            player.getPersistentData().remove("avarice_prepared_loadout");
            fillSouls(player);
            player.setHealth(player.getMaxHealth());
            syncDungeonModifiers(player);
            PartyManager.refreshHud(player);
        }
    }

    public boolean summonPlayer(ServerPlayer caller, ServerPlayer player) {
        var run = findActiveRun(caller.getUUID()).orElse(null);
        if (run == null || player == null || !player.isAlive() || !run.participants().contains(player.getUUID())) return false;
        boolean equip = PlayerFloors.returning(player, run);
        int previous = PlayerFloors.floor(player, run);
        PlayerFloors.set(player, run, PlayerFloors.floor(caller, run));
        if (!com.revilodev.avarice.world.AvariceTeleporter.teleport(player, caller.level(), DungeonLocation.fromPlayer(caller))) {
            PlayerFloors.set(player, run, previous); return false;
        }
        RunStats.begin(player, run.runId());
        RespawnLoadouts.forget(player);
        player.getPersistentData().remove("avarice_prepared_loadout");
        var state = deckStates.get(run.runId());
        if (equip && state != null) LoadoutPresetRegistry.byId(state.activeLoadouts().getOrDefault(player.getUUID(), ""))
                .ifPresent(loadout -> LoadoutPresetRegistry.grant(player, LoadoutPresetRegistry.buildOption(loadout, player.getRandom())));
        player.closeContainer();
        fillSouls(player); player.setHealth(player.getMaxHealth());
        syncDungeonModifiers(player);
        PartyManager.refreshHud(player);
        return true;
    }

    public double cardBonus(UUID runId, DungeonDeck.CardType type) {
        var state = deckStates.get(runId);
        if (state == null) return 0;
        return state.deckCardCounts()[type.ordinal()] * type.percentPerCopy() / 100.0;
    }

    public java.util.List<DungeonDeck.Card> cards(UUID runId) {
        var state = deckStates.get(runId);
        return state == null ? java.util.List.of() : state.cards();
    }

    public boolean consumeCards(ServerPlayer player, com.revilodev.avarice.card.BoosterRarity rarity, int amount) {
        var run = findActiveRun(player.getUUID()).orElse(null);
        var state = run == null ? null : deckStates.get(run.runId());
        if (state == null || !player.getUUID().equals(state.ownerId()) || !player.level().dimension().equals(AvariceDimensions.DUNGEON)
                || state.phase() == DungeonDeck.Phase.SELECTING_LOADOUT || state.phase() == DungeonDeck.Phase.SELECTING_BOOSTER
                || state.hand().size() + state.cards().size() + amount > 512) return false;
        for (int index = 0; index < amount; index++) DungeonDeck.addCard(state, DungeonDeck.pullCard(player.getRandom(), DungeonDeck.Rarity.valueOf(rarity.name())));
        DungeonDeck.editDeck(state);
        closeSelectionMenus(state);
        openSelectionMenus(run, state);
        return true;
    }

    public boolean consumeCard(ServerPlayer player, DungeonDeck.Card card) {
        var run = findActiveRun(player.getUUID()).orElse(null);
        var state = run == null ? null : deckStates.get(run.runId());
        if (state == null || !player.getUUID().equals(state.ownerId()) || !player.level().dimension().equals(AvariceDimensions.DUNGEON)
                || state.phase() != DungeonDeck.Phase.ACTIVE && state.phase() != DungeonDeck.Phase.EDITING_DECK || state.hand().size() + state.cards().size() >= 512) return false;
        DungeonDeck.addCard(state, card);
        DungeonDeck.editDeck(state);
        closeSelectionMenus(state);
        openSelectionMenus(run, state);
        return true;
    }

    public double lootChance(UUID runId) {
        var state = deckStates.get(runId);
        return state == null ? 0 : state.deckCardCounts()[DungeonDeck.CardType.LOOT_CHANCE.ordinal()] * .05;
    }
    public DungeonDeck.Modifiers lootModifiers(UUID runId) {
        var state = deckStates.get(runId);
        return state == null ? DungeonDeck.Modifiers.empty() : state.modifiers();
    }
    public double eliteBonus(UUID runId) {
        var state = deckStates.get(runId);
        return state == null ? 0 : state.deckCardCounts()[DungeonDeck.CardType.ELITES.ordinal()] * DungeonDeck.CardType.ELITES.percentPerCopy() / 100.0;
    }
    public Optional<DungeonRun> findActiveRun(UUID playerId) {
        return data.activeRunFor(playerId);
    }

    public Optional<DungeonDeck.RunState> createDeckState(ServerPlayer owner) {
        DungeonRun run = findActiveRun(owner.getUUID()).orElse(null);
        if (run == null || !run.participants().contains(owner.getUUID())) return Optional.empty();
        RunStats.begin(owner, run.runId());
        UUID runOwner = runOwner(run);
        DungeonDeck.RunState state = deckStates.computeIfAbsent(run.runId(), ignored -> restoredDeck(run, owner.getRandom()));
        for (UUID participant : run.participants()) state.addParticipant(participant);
        state.setParticipantLevel(owner.getUUID(), Math.max(1, com.revilo.levelup.api.LevelUpApi.getLevel(owner)));
        if (run.status() == DungeonRunStatus.PREPARING
                && state.loadoutOptions().isEmpty() && state.activeLoadouts().isEmpty()) {
            DungeonDeck.startRun(state, owner.getRandom());
        } else if (run.status() != DungeonRunStatus.PREPARING && state.phase() == DungeonDeck.Phase.SELECTING_LOADOUT) {
            DungeonDeck.resumeActiveRun(state);
        }
        if (state.phase() == DungeonDeck.Phase.ACTIVE) Network.sendDungeonModifiers(owner, state);
        saveDeck(state);
        return Optional.of(state);
    }

    private DungeonDeck.RunState restoredDeck(DungeonRun run, RandomSource random) {
        var state = new DungeonDeck.RunState(runOwner(run), run.participants());
        var saved = data.deck(run.runId()).orElse(null);
        if (saved != null) DungeonDeck.restore(state, saved, random);
        return state;
    }

    public void saveDeck(DungeonDeck.RunState state) {
        data.activeRunFor(state.ownerId()).ifPresent(run -> data.saveDeck(DungeonDeck.snapshot(run.runId(), state)));
    }

    public boolean selectLoadout(ServerPlayer player, int optionId) {
        if (RespawnLoadouts.select(player, optionId)) return true;
        DungeonRun run = findActiveRun(player.getUUID()).orElse(null);
        if (run == null || run.status() != DungeonRunStatus.PREPARING) return false;
        DungeonDeck.RunState state = deckStates.get(run.runId());
        if (state == null || !DungeonDeck.selectLoadout(state, player, optionId, state.loadoutOptions(), player.getRandom())) return false;
        fillSouls(player);
        PlayerDataStore.get(server).setRetainedLoadout(player.getUUID(), state.activeLoadouts().getOrDefault(player.getUUID(), ""));
        saveDeck(state);
        return true;
    }

    public boolean confirmDeck(ServerPlayer player, DungeonDeck.RunState state) {
        var run = findActiveRun(player.getUUID()).orElse(null);
        if (run == null || deckStates.get(run.runId()) != state || !player.getUUID().equals(state.ownerId())) return false;
        boolean refill = state.preparingFloor();
        int target = state.pendingFloor() > 0 ? state.pendingFloor() : 1;
        boolean generate = refill && (run.currentFloor() == 0 || state.pendingFloor() > run.currentFloor());
        DungeonDeck.resumeActiveRun(state);
        saveDeck(state);
        closeSelectionMenus(state);
        if (generate) {
            var result = transitions.transition(run.runId(), target);
            if (!result.success()) {
                DungeonDeck.retryFloor(state, target);
                saveDeck(state);
                openDeckMenus(state);
                player.sendSystemMessage(Component.translatable(result.messageKey()));
                return false;
            }
        }
        for (UUID id : state.participants()) {
            var participant = server.getPlayerList().getPlayer(id);
            if (participant != null) {
                if (refill && !generate) DeckEffects.refill(participant);
                syncDungeonModifiers(participant);
            }
        }
        return true;
    }

    public void recoverFloor(DungeonRun run, int target) {
        var state = deckStates.get(run.runId());
        if (state == null || run.status().isTerminal() || !floors.supports(target)) return;
        DungeonDeck.retryFloor(state, target);
        saveDeck(state);
        closeSelectionMenus(state);
        openDeckMenus(state);
    }
    public boolean selectBooster(ServerPlayer owner, DungeonDeck.RunState state, int optionId) {
        if (state.phase() != DungeonDeck.Phase.SELECTING_BOOSTER || !owner.getUUID().equals(state.ownerId()) || optionId < 0 || optionId >= state.boosterOptions().size()) return false;
        DungeonDeck.BoosterOption option = state.boosterOptions().get(optionId);
        if (!DungeonDeck.canApplyBooster(state, option)) return false;
        if (!Coins.trySpend(owner, option.cost())) return false;
        boolean applied = DungeonDeck.applyBooster(state, option);
        if (applied) {
            saveDeck(state);
            for (UUID participant : state.participants()) {
                ServerPlayer player = server.getPlayerList().getPlayer(participant);
                if (player != null) Network.sendDungeonModifiers(player, state);
            }
        }
        return applied;
    }

    public void openSelectionMenu(ServerPlayer player) {
        DungeonRun run = findActiveRun(player.getUUID()).orElse(null);
        if (run == null) return;
        if (PlayerFloors.returning(player, run)) return;
        DungeonDeck.RunState state = deckStates.get(run.runId());
        if (state == null || state.phase() == DungeonDeck.Phase.ACTIVE) return;
        if (!state.activeLoadouts().containsKey(player.getUUID()) && state.phase() != DungeonDeck.Phase.SELECTING_LOADOUT) return;
        refreshDeckLevels(state);
        saveDeck(state);
        if (player.containerMenu instanceof DeckMenu && state.phase() == DungeonDeck.Phase.SELECTING_BOOSTER) return;
        if (state.phase() == DungeonDeck.Phase.EDITING_DECK) {
            if (!(player.containerMenu instanceof DeckMenu)) player.openMenu(DeckMenu.provider(state));
            return;
        }
        int stage = state.phase() == DungeonDeck.Phase.SELECTING_BOOSTER ? DungeonWaveMenu.STAGE_BOOSTER : DungeonWaveMenu.STAGE_LOADOUT;
        if (player.containerMenu instanceof DungeonWaveMenu menu && menu.stage() == stage && menu.stillValid(player)) return;
        player.closeContainer();
        player.openMenu(DungeonWaveMenu.provider(state, state.preparingFloor() ? run.currentFloor() + 1 : displayFloor(run)));
    }

    private void refreshDeckLevels(DungeonDeck.RunState state) {
        for (UUID id : state.participants()) {
            var player = server.getPlayerList().getPlayer(id);
            if (player != null) state.setParticipantLevel(id, com.revilo.levelup.api.LevelUpApi.getLevel(player));
        }
        while (state.cards().size() > DungeonDeck.deckCapacity(state)) DungeonDeck.moveCard(state, false, state.cards().size() - 1);
    }

    public void refreshDeckLevel(ServerPlayer player) {
        var run = findActiveRun(player.getUUID()).orElse(null);
        var state = run == null ? null : deckStates.get(run.runId());
        if (state == null) return;
        refreshDeckLevels(state);
        for (UUID id : state.participants()) {
            var member = server.getPlayerList().getPlayer(id);
            if (member != null) syncDungeonModifiers(member);
        }
        if (state.phase() == DungeonDeck.Phase.EDITING_DECK) { closeSelectionMenus(state); openSelectionMenus(run, state); }
    }

    public void openSelectionMenus(DungeonRun run, DungeonDeck.RunState state) {
        if (state.phase() == DungeonDeck.Phase.ACTIVE) return;
        for (UUID participant : state.participants()) {
            ServerPlayer player = server.getPlayerList().getPlayer(participant);
            if (player != null) openSelectionMenu(player);
        }
    }

    public void openDeckMenus(DungeonDeck.RunState state) {
        refreshDeckLevels(state);
        for (UUID id : state.participants()) {
            var player = server.getPlayerList().getPlayer(id);
            if (player != null && !player.getPersistentData().getBooleanOr("avarice_choose_loadout", false)
                    && state.activeLoadouts().containsKey(id)) player.openMenu(DeckMenu.provider(state));
        }
    }

    public void syncDungeonModifiers(ServerPlayer player) {
        DungeonRun run = findActiveRun(player.getUUID()).orElse(null);
        DungeonDeck.RunState state = run == null ? null : deckStates.get(run.runId());
        if (state != null && state.phase() == DungeonDeck.Phase.ACTIVE) Network.sendDungeonModifiers(player, state);
        else Network.clearDungeonModifiers(player);
    }

    public boolean isGeneratedBlock(net.minecraft.server.level.ServerLevel level, net.minecraft.core.BlockPos pos) {
        return floors.isGenerated(level, pos);
    }

    private static void fillSouls(ServerPlayer player) {
        PlayerAbilities abilities = player.getData(AbilitiesAttachments.PLAYER_ABILITIES);
        abilities.setSouls(abilities.maxSouls());
    }

    public void closeSelectionMenus(DungeonDeck.RunState state) {
        for (UUID participant : state.participants()) {
            ServerPlayer player = server.getPlayerList().getPlayer(participant);
            if (player != null) player.closeContainer();
        }
    }

    public DungeonLoadoutMenu openLoadoutMenu(DungeonDeck.RunState state, RandomSource random) {
        return DungeonLoadoutMenu.open(state, random);
    }

    public void reconcile(ServerPlayer player) {
        DungeonRun run = findActiveRun(player.getUUID()).orElse(null);
        if (run == null) {
            Coins.finish(player, false);
            Network.clearDungeonModifiers(player);
            if (player.level().dimension().equals(AvariceDimensions.DUNGEON)) leaveDungeon(player);
            return;
        }
        createDeckState(player);
        if (PlayerFloors.returning(player, run)) {
            if (!player.level().dimension().equals(AvariceDimensions.ABYSS)) abyss.teleport(player);
            return;
        }
        DungeonOperationResult result;
        if (run.status() == DungeonRunStatus.PREPARING) {
            openSelectionMenu(player);
            return;
        } else if (run.status() == DungeonRunStatus.TRANSITIONING) {
            result = transitions.resume(run);
        } else if (run.status() == DungeonRunStatus.CREATED) {
            DungeonRun preparing = run.changeStatus(DungeonRunStatus.PREPARING, tick());
            data.put(preparing);
            openSelectionMenu(player);
            return;
        } else if (run.status() == DungeonRunStatus.ACTIVE && transitions.restorePlayer(player, run)) {
            result = DungeonOperationResult.success("message.avarice.run.recovered", run);
        } else {
            result = DungeonOperationResult.failure("message.avarice.run.recovery_failed", run);
        }
        if (result.success()) {
            player.sendSystemMessage(Component.translatable(result.messageKey(), result.run().currentFloor()));
            return;
        }
        DungeonRun current = data.get(run.runId()).orElse(run);
        if (!current.status().isTerminal()) data.put(current.terminate(DungeonRunStatus.FAILED, tick()));
        leaveDungeon(player);
        player.sendSystemMessage(Component.translatable("message.avarice.run.recovery_fallback"));
    }

    public List<Component> diagnostics(ServerPlayer player) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(
                "message.avarice.status.location",
                player.level().dimension().identifier().toString(),
                String.format(Locale.ROOT, "%.2f", player.getX()),
                String.format(Locale.ROOT, "%.2f", player.getY()),
                String.format(Locale.ROOT, "%.2f", player.getZ())
        ));
        DungeonRun run = findActiveRun(player.getUUID()).orElse(null);
        if (run == null) {
            lines.add(Component.translatable("message.avarice.status.no_run"));
        } else {
            DungeonArea area = allocator.area(run.allocationSlot());
            lines.add(Component.translatable("message.avarice.status.run", run.runId().toString(), run.status().name(), run.currentFloor()));
            lines.add(Component.translatable(
                    "message.avarice.status.area",
                    run.allocationSlot(), area.floorOrigin(Math.max(1, run.currentFloor())).toShortString(), run.participants().size()
            ));
            lines.add(Component.translatable(
                    "message.avarice.status.transition",
                    run.status() == DungeonRunStatus.TRANSITIONING, run.transitionTargetFloor()
            ));
        }
        lines.add(Component.translatable("message.avarice.status.persistence", data.isDirty(), data.allRuns().size()));
        return List.copyOf(lines);
    }

    public void refreshPartyHud(ServerPlayer player) {
        PartyManager.PartyHudData party = PartyManager.hudData(player);
        Network.sendPartyHud(player, new PartyHudPayload(party.name(), party.members()));
    }

    private DungeonOperationResult joinRun(ServerPlayer player, DungeonRun run) {
        if (run.status().isTerminal()) {
            return DungeonOperationResult.failure("message.avarice.run.already_active", run);
        }
        DungeonDeck.RunState state = deckStates.get(run.runId());
        if (state == null) {
            state = restoredDeck(run, player.getRandom());
            if (state.phase() == DungeonDeck.Phase.SELECTING_LOADOUT && state.loadoutOptions().isEmpty()) DungeonDeck.startRun(state, player.getRandom());
            deckStates.put(run.runId(), state);
        }
        DungeonRun updated = run.addParticipant(player.getUUID(), tick());
        data.put(updated);
        RunStats.begin(player, run.runId());
        state.addParticipant(player.getUUID());
        state.setParticipantLevel(player.getUUID(), Math.max(1, com.revilo.levelup.api.LevelUpApi.getLevel(player)));
        if (PlayerFloors.returning(player, updated) || !state.activeLoadouts().containsKey(player.getUUID()) && state.phase() != DungeonDeck.Phase.SELECTING_LOADOUT) {
            player.getPersistentData().putBoolean("avarice_choose_loadout", true);
            saveDeck(state);
            RespawnLoadouts.open(player);
            return DungeonOperationResult.success("message.avarice.run.loadout_required", updated);
        }
        if (run.status() == DungeonRunStatus.ACTIVE && !transitions.restorePlayer(player, updated)) {
            return DungeonOperationResult.failure("message.avarice.run.recovery_failed", updated);
        }
        openSelectionMenu(player);
        saveDeck(state);
        PartyManager.refreshHud(player);
        return DungeonOperationResult.success("message.avarice.run.recovered", updated);
    }

    private boolean isRunOwner(ServerPlayer player, DungeonRun run) {
        var state = deckStates.get(run.runId());
        if (state != null && !state.ownerId().equals(player.getUUID()) && run.status() == DungeonRunStatus.ACTIVE
                && player.level().dimension().equals(AvariceDimensions.DUNGEON) && PlayerFloors.floor(player, run) == run.currentFloor()) {
            var owner = server.getPlayerList().getPlayer(state.ownerId());
            if (owner == null || !owner.isAlive() || !owner.level().dimension().equals(AvariceDimensions.DUNGEON)
                    || PlayerFloors.floor(owner, run) < run.currentFloor()) state.setOwner(player.getUUID());
        }
        return isRunOwner(player.getUUID(), run);
    }

    private boolean isRunOwner(UUID playerId, DungeonRun run) {
        return runOwner(run).equals(playerId);
    }

    private UUID runOwner(DungeonRun run) {
        var state = deckStates.get(run.runId());
        if (state != null && run.participants().contains(state.ownerId())) return state.ownerId();
        for (UUID participant : run.participants()) {
            UUID leader = PartyManager.leaderOf(server, participant);
            if (leader != null && run.participants().contains(leader)) return leader;
        }
        return run.participants().stream().min(java.util.Comparator.naturalOrder()).orElseThrow();
    }

    private void clearRunsForPlayer(UUID playerId, UUID keepRunId) {
        for (DungeonRun run : data.allRuns()) {
            if (run.status().isTerminal()
                    || !run.participants().contains(playerId)
                    || run.runId().equals(keepRunId)) continue;
            if (isRunOwner(playerId, run)) terminateAndReset(run, DungeonRunStatus.FAILED);
            else removeParticipantFromRun(run, playerId);
        }
    }

    private DungeonRun removeParticipantFromRun(DungeonRun run, UUID playerId) {
        if (!run.participants().contains(playerId) || isRunOwner(playerId, run)) return run;
        DungeonRun updated = run.removeParticipant(playerId, tick());
        data.put(updated);
        DungeonDeck.RunState state = deckStates.get(run.runId());
        if (state != null) state.removeParticipant(playerId);
        if (state != null && state.participants().isEmpty()) deckStates.remove(run.runId());
        return updated;
    }

    private void validateRestoredRuns() {
        Set<Integer> activeSlots = new HashSet<>();
        Set<UUID> activePlayers = new HashSet<>();
        for (DungeonRun run : data.allRuns()) {
            if (run.status().isTerminal()) continue;
            boolean invalidFloor = run.currentFloor() < 0 || run.currentFloor() > FloorBuilder.MAX_FLOOR;
            boolean invalidTransition = run.status() == DungeonRunStatus.TRANSITIONING && !floors.supports(run.transitionTargetFloor());
            boolean duplicateSlot = activeSlots.contains(run.allocationSlot());
            boolean duplicatePlayer = run.participants().stream().anyMatch(activePlayers::contains);
            if (!allocator.isValidSlot(run.allocationSlot()) || invalidFloor || invalidTransition || duplicateSlot || duplicatePlayer) {
                data.put(run.terminate(DungeonRunStatus.FAILED, tick()));
                Avarice.LOGGER.warn("Invalid persisted tower run marked failed run={} slot={} status={}", run.runId(), run.allocationSlot(), run.status());
            } else {
                activeSlots.add(run.allocationSlot());
                activePlayers.addAll(run.participants());
            }
        }
    }

    private DungeonOperationResult reject(DungeonRun run, String messageKey) {
        Avarice.LOGGER.warn("Rejected tower operation run={} status={} floor={}", run.runId(), run.status(), run.currentFloor());
        return DungeonOperationResult.failure(messageKey, run);
    }

    private DungeonRun terminateAndReset(DungeonRun run, DungeonRunStatus outcome) {
        return terminateAndReset(run, outcome, null);
    }

    private DungeonRun terminateAndReset(DungeonRun run, DungeonRunStatus outcome, UUID deathPlayerId) {
        DungeonRun terminal = run.terminate(outcome, tick());
        data.put(terminal);
        DungeonDeck.RunState state = deckStates.remove(run.runId());
        if (state != null) closeSelectionMenus(state);
        com.revilodev.avarice.room.RoomTasks.cancel(server, run.runId());
        com.revilodev.avarice.room.RoomCombat.clearRun(server, run.runId());
        var dungeon = server.getLevel(AvariceDimensions.DUNGEON);
        if (dungeon != null && allocator.isValidSlot(run.allocationSlot())) floors.reset(dungeon, allocator.area(run.allocationSlot()));
        for (UUID participant : run.participants()) {
            ServerPlayer online = server.getPlayerList().getPlayer(participant);
            PlayerDataStore.get(server).finishCoins(participant, false);
            if (online != null) Network.sendPlayerData(online, PlayerDataStore.get(server).getOrCreate(participant));
            if (online != null && online.level().dimension().equals(AvariceDimensions.DUNGEON)
                    && !participant.equals(deathPlayerId)) leaveDungeon(online);
        }
        return terminal;
    }

    private boolean leaveDungeon(ServerPlayer player) {
        boolean moved = abyss.teleport(player);
        if (moved) player.setHealth(player.getMaxHealth());
        return moved;
    }

    private void sendCompletion(Map<UUID, com.revilodev.avarice.network.DungeonCompletePayload> payloads) {
        for (var entry : payloads.entrySet()) {
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            if (player != null) Network.sendDungeonComplete(player, entry.getValue());
        }
    }

    private Map<UUID, com.revilodev.avarice.network.DungeonCompletePayload> completion(DungeonRun run, boolean survived) {
        Map<UUID, com.revilodev.avarice.network.DungeonCompletePayload> payloads = new HashMap<>();
        for (UUID participant : run.participants()) {
            ServerPlayer player = server.getPlayerList().getPlayer(participant);
            if (player != null) payloads.put(participant, completion(run, survived, player));
        }
        return payloads;
    }

    private com.revilodev.avarice.network.DungeonCompletePayload completion(DungeonRun run, boolean survived, ServerPlayer player) {
        var stats = RunStats.read(player, run.runId());
        List<ItemStack> loot = inventoryStacks(player);
        long lootValue = loot.stream().mapToLong(com.revilodev.avarice.currency.LootValue::value).sum();
        return new com.revilodev.avarice.network.DungeonCompletePayload(
                survived,
                Math.max(0, run.currentFloor()),
                Math.max(0, run.currentFloor()),
                Math.max(0L, tick() - run.startedTick()),
                stats.get(1),
                Math.toIntExact(stats.get(0)),
                loot,
                lootValue, stats.subList(2, 7));
    }

    private static List<ItemStack> inventoryStacks(ServerPlayer player) {
        List<ItemStack> stacks = new ArrayList<>();
        for (int index = 0; index < 36; index++) {
            if (index >= 3 && index <= 5) continue;
            ItemStack stack = player.getInventory().getItem(index);
            if (!stack.isEmpty()) stacks.add(stack.copy());
        }
        return stacks;
    }

    private static void clearInventory(ServerPlayer player) {
        player.getInventory().clearContent();
        PlayerDataStore store = PlayerDataStore.get(player.level().getServer());
        store.setMagnetSlot(player.getUUID(), ItemStack.EMPTY);
        store.setRetainedLoadout(player.getUUID(), "");
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
    }

    private long tick() {
        return server.overworld().getGameTime();
    }

    private static int displayFloor(DungeonRun run) {
        return run.status() == DungeonRunStatus.TRANSITIONING && run.transitionTargetFloor() > 0
                ? run.transitionTargetFloor() : Math.max(FloorBuilder.MIN_FLOOR, run.currentFloor());
    }
}
