package com.revilodev.avarice.network;

import com.revilodev.avarice.Avarice;
import com.google.gson.Gson;
import com.revilodev.avarice.room.RoomAuthoring;
import com.revilodev.avarice.room.RoomLibrary;
import com.revilodev.avarice.room.RoomMarker;
import com.revilodev.avarice.registry.AvariceBlocks;
import com.revilodev.avarice.world.StructureWorld;
import com.revilodev.avarice.world.block.RoomEditData;
import net.minecraft.server.level.ServerLevel;
import com.revilodev.avarice.devtools.items.ItemDefs;
import com.revilodev.avarice.devtools.Profiler;
import com.revilodev.avarice.persistence.PlayerData;
import com.revilodev.avarice.inventory.AvariceInventoryMenu;
import com.revilodev.avarice.dungeon.DungeonDeck;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class Network {
    public static final String PROTOCOL_VERSION = "23";

    private static final Gson GSON = new Gson();

    private Network() { }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar(PROTOCOL_VERSION)
                .playToClient(StationUpdate.TYPE, StationUpdate.CODEC, (payload, context) -> context.enqueueWork(() -> invokeClient("com.revilodev.avarice.client.StationClient", "apply", StationUpdate.class, payload)))
                .playToClient(BoosterDrawPayload.TYPE, BoosterDrawPayload.CODEC, (payload, context) -> context.enqueueWork(() ->
                        invokeClient("com.revilodev.avarice.client.BoosterClient", "apply", BoosterDrawPayload.class, payload)))
                .playBidirectional(CompletionStash.TYPE, CompletionStash.CODEC, (payload, context) -> context.enqueueWork(() -> {
                    if (payload.count() == -2 && context.player() instanceof ServerPlayer player) com.revilodev.avarice.dungeon.RespawnLoadouts.open(player);
                    if (payload.count() == -1 && context.player() instanceof ServerPlayer player)
                        PacketDistributor.sendToPlayer(player, new CompletionStash(com.revilodev.avarice.stash.RunStash.collect(player)));
                }))
                .playBidirectional(BailPayload.TYPE, BailPayload.CODEC, (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) com.revilodev.avarice.dungeon.Portals.answer(player, payload);
                }))
                .playToClient(KeysPayload.TYPE, KeysPayload.CODEC, (payload, context) -> context.enqueueWork(() -> invokeClient("com.revilodev.avarice.client.KeysClient", "apply", KeysPayload.class, payload)))
                .playToClient(DebugPayload.TYPE, DebugPayload.CODEC, (payload, context) -> context.enqueueWork(() -> invokeClient("com.revilodev.avarice.client.DebugMenu", "apply", DebugPayload.class, payload)))
                .playToClient(SurveyPayload.TYPE, SurveyPayload.CODEC, (payload, context) -> context.enqueueWork(() ->
                        invokeClient("com.revilodev.avarice.client.SurveyClient", "apply", SurveyPayload.class, payload)))
                .playToClient(KnowledgePayload.TYPE, KnowledgePayload.CODEC, (payload, context) -> context.enqueueWork(() ->
                        invokeClient("com.revilodev.avarice.client.KnowledgeClient", "apply", KnowledgePayload.class, payload)))
                .playToServer(KnowledgeAction.TYPE, KnowledgeAction.CODEC, (payload, context) -> context.enqueueWork(() -> {
                    if (!(context.player() instanceof ServerPlayer player)) return;
                    if (payload.action().equals("open")) com.revilodev.avarice.knowledge.Archive.sync(player, true, "");
                    else if (payload.action().equals("research")) com.revilodev.avarice.knowledge.Archive.research(player, payload.id());
                }))
                .playToClient(SlotCooldown.TYPE, SlotCooldown.CODEC, (payload, context) -> context.enqueueWork(() ->
                        com.revilodev.avarice.inventory.AvariceInventorySlots.syncCooldown(context.player(), payload.role(), payload.ticks())))
                .playToClient(QuiverPayload.TYPE, QuiverPayload.CODEC, (payload, context) -> context.enqueueWork(() -> QuiverState.apply(payload)))
                .playToClient(DaylightPayload.TYPE, DaylightPayload.CODEC, (payload, context) ->
                        context.enqueueWork(() -> ClientDaylight.apply(payload)))
                .playToClient(CoinBurstPayload.TYPE, CoinBurstPayload.STREAM_CODEC, (payload, context) -> context.enqueueWork(() -> {
                    try {
                        Class.forName("com.revilodev.avarice.client.CoinBurstClient")
                                .getMethod("apply", CoinBurstPayload.class).invoke(null, payload);
                    } catch (ReflectiveOperationException exception) {
                        Avarice.LOGGER.warn("Could not show coin burst", exception);
                    }
                }))
                .playToClient(SaleFeedbackPayload.TYPE, SaleFeedbackPayload.STREAM_CODEC, (payload, context) -> context.enqueueWork(() -> {
                    try {
                        Class.forName("com.revilodev.avarice.client.SaleFeedbackClient")
                                .getMethod("show", long.class).invoke(null, payload.amount());
                    } catch (ReflectiveOperationException exception) {
                        Avarice.LOGGER.warn("Could not show sale feedback", exception);
                    }
                }))
                .playToClient(ItemDefinitionsPayload.TYPE, ItemDefinitionsPayload.STREAM_CODEC, Network::handleItemDefinitions)
                .playToClient(PlayerDataPayload.TYPE, PlayerDataPayload.STREAM_CODEC, Network::handlePlayerData)
                .playToClient(PartyHudPayload.TYPE, PartyHudPayload.STREAM_CODEC, (payload, context) -> context.enqueueWork(() -> {
                    try {
                        Class.forName("com.revilodev.avarice.client.PartyHudClient")
                                .getMethod("apply", PartyHudPayload.class).invoke(null, payload);
                    } catch (ReflectiveOperationException exception) {
                        Avarice.LOGGER.warn("Could not update party hud", exception);
                    }
                }))
                .playToClient(DungeonLoadingPayload.TYPE, DungeonLoadingPayload.STREAM_CODEC, (payload, context) -> context.enqueueWork(() -> invokeClient("com.revilodev.avarice.client.DungeonLoadingClient", "apply", DungeonLoadingPayload.class, payload)))
                .playToClient(DungeonModifiersPayload.TYPE, DungeonModifiersPayload.STREAM_CODEC, (payload, context) -> context.enqueueWork(() -> invokeClient("com.revilodev.avarice.client.DungeonModifiersClient", "apply", DungeonModifiersPayload.class, payload)))
                .playToClient(EnemyCounterPayload.TYPE, EnemyCounterPayload.STREAM_CODEC, (payload, context) -> context.enqueueWork(() -> invokeClient("com.revilodev.avarice.client.EnemyCounterClient", "apply", EnemyCounterPayload.class, payload)))
                .playToClient(DungeonCompletePayload.TYPE, DungeonCompletePayload.STREAM_CODEC, (payload, context) -> context.enqueueWork(() -> invokeClient("com.revilodev.avarice.client.DungeonCompleteClient", "open", DungeonCompletePayload.class, payload)))
                .playToClient(RoomAuthoringPayload.TYPE, RoomAuthoringPayload.CODEC, (payload, context) -> context.enqueueWork(() -> openClientRoomEditor(payload)))
                .playToServer(ItemDefinitionsRequestPayload.TYPE, ItemDefinitionsRequestPayload.STREAM_CODEC, Network::handleItemDefinitionsRequest)
                .playToServer(StashSearch.TYPE, StashSearch.CODEC, (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player
                            && player.containerMenu instanceof com.revilodev.avarice.stash.StashMenu menu
                            && menu.containerId == payload.menuId()) {
                        menu.search(player, payload.query());
                    }
                }))
                .playToServer(StashDeposit.TYPE, StashDeposit.CODEC, (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player
                            && player.containerMenu instanceof com.revilodev.avarice.stash.StashMenu menu
                            && menu.containerId == payload.menuId()) {
                        menu.depositAll(player);
                    }
                }))
                .playToServer(SellAllPayload.TYPE, SellAllPayload.CODEC, (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player
                            && player.containerMenu instanceof AvariceInventoryMenu menu
                            && menu.containerId == payload.menuId()) {
                        menu.sellAll(player, payload.slotIndex());
                    }
                }))
                .playToServer(ToggleMagnetPayload.TYPE, ToggleMagnetPayload.CODEC, (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) {
                        var data = com.revilodev.avarice.persistence.PlayerDataStore.get(player.level().getServer());
                        boolean enabled = !data.magnetEnabled(player.getUUID());
                        data.setMagnetEnabled(player.getUUID(), enabled);
                        player.sendSystemMessage(Component.literal(enabled ? "Magnet enabled" : "Magnet disabled"));
                    }
                }))
                .playToServer(OpenAvariceInventoryPayload.TYPE, OpenAvariceInventoryPayload.STREAM_CODEC, Network::handleOpenInventory)
                .playToServer(RoomAuthoringRequestPayload.TYPE, RoomAuthoringRequestPayload.CODEC, Network::handleRoomAuthoring);

    }

    public static void sendCoinBurst(ServerPlayer player, CoinBurstPayload payload) {
        PacketDistributor.sendToPlayer(player, payload);
    }

    public static void sendSaleFeedback(ServerPlayer player, long amount) {
        PacketDistributor.sendToPlayer(player, new SaleFeedbackPayload(amount));
    }

    public static void sendItemDefinitions(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new ItemDefinitionsPayload(ItemDefs.serializeCurrent()));
    }

    public static void broadcastItemDefinitions(MinecraftServer server) {
        PacketDistributor.sendToAllPlayers(new ItemDefinitionsPayload(ItemDefs.serializeCurrent()));
    }

    public static void sendPlayerData(ServerPlayer player, PlayerData data) {
        PacketDistributor.sendToPlayer(player, new PlayerDataPayload(data.playerId(), data.revision(), com.revilodev.avarice.currency.Coins.balance(player)));
    }

    public static void sendPartyHud(ServerPlayer player, PartyHudPayload payload) {
        PacketDistributor.sendToPlayer(player, payload);
    }

    public static void sendDungeonLoading(ServerPlayer player, boolean loading, int floor) {
        PacketDistributor.sendToPlayer(player, new DungeonLoadingPayload(loading, floor));
    }

    public static void sendDungeonModifiers(ServerPlayer player, DungeonDeck.RunState state) {
        int[] counts = state.deckCardCounts();
        java.util.ArrayList<Integer> values = new java.util.ArrayList<>(counts.length);
        for (int count : counts) values.add(Math.max(0, count));
        PacketDistributor.sendToPlayer(player, new DungeonModifiersPayload(state.phase() == DungeonDeck.Phase.ACTIVE, DungeonDeck.deckCapacity(state), DungeonDeck.deckCardCount(state), values, state.cards()));
    }

    public static void clearDungeonModifiers(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new DungeonModifiersPayload(false, 0, 0, java.util.List.of()));
    }

    public static void sendEnemyCounter(ServerPlayer player, boolean visible, int remaining) {
        PacketDistributor.sendToPlayer(player, new EnemyCounterPayload(visible, remaining));
    }

    public static void sendDungeonComplete(ServerPlayer player, DungeonCompletePayload payload) {
        com.revilodev.avarice.stash.RunStash.offer(player, payload.survived());
        PacketDistributor.sendToPlayer(player, payload);
    }

    public static void openRoomAuthoring(ServerPlayer player, RoomEditData editor, int mode) {
        var marker = editor.marker() == null ? new RoomMarker(com.revilodev.avarice.room.RoomMarkerType.CONNECTION,
                0, 0, 0, "north", "", "forgotten_archives_1", 3, 4) : editor.marker();
        var connections = mode == 0 ? java.util.List.<String>of() : connectionIds((ServerLevel) player.level(), editor);
        PacketDistributor.sendToPlayer(player, new RoomAuthoringPayload(editor.getBlockPos(), mode,
                GSON.toJson(mode == 0 ? editor.controller() : marker), java.util.Optional.ofNullable(editor.first()),
                java.util.Optional.ofNullable(editor.second()), editor.editing(), connections, miniDefinitions(player)));
    }

    private static String miniDefinitions(ServerPlayer player) {
        try { return GSON.toJson(RoomLibrary.rooms(player.level().getServer()).stream().map(room -> room.definition()).filter(def -> def.type() == com.revilodev.avarice.room.RoomType.MINI_STRUCTURE).toList()); }
        catch (java.io.IOException error) { throw new IllegalArgumentException("Cannot load mini structures", error); }
    }

    private static java.util.List<String> connectionIds(ServerLevel level, RoomEditData editor) {
        var ids = new java.util.TreeSet<String>();
        ids.add("forgotten_archives_1");
        try {
            for (var room : RoomLibrary.rooms(level.getServer())) {
                for (var marker : room.definition().markers()) {
                    if (marker.type() == com.revilodev.avarice.room.RoomMarkerType.CONNECTION) ids.add(marker.connectionId());
                }
            }
        } catch (RuntimeException | java.io.IOException e) {
            Avarice.LOGGER.warn("Could not read the structure library for connection IDs: {}", e.getMessage());
        }
        for (var nearby : RoomEditData.nearby(level, editor.getBlockPos(), RoomAuthoring.AXE_RANGE)) {
            if (nearby.marker() != null && nearby.marker().type() == com.revilodev.avarice.room.RoomMarkerType.CONNECTION) {
                ids.add(nearby.marker().connectionId());
            }
        }
        return ids.stream().filter(id -> !id.isBlank() && id.length() <= 64).limit(128).toList();
    }

    private static void handleItemDefinitions(ItemDefinitionsPayload payload, net.neoforged.neoforge.network.handling.IPayloadContext context) {
        context.enqueueWork(() -> {
            long start = System.nanoTime();
            try {
                var candidate = ItemDefs.parse(payload.json());
                ItemDefs.validate(candidate);
                ItemDefs.apply(candidate);
            } catch (RuntimeException exception) {
                Avarice.LOGGER.warn("Rejected synchronized item definitions", exception);
            } finally {
                Profiler.record("network.item_definitions", start);
            }
        });
    }

    private static void handleItemDefinitionsRequest(ItemDefinitionsRequestPayload payload, net.neoforged.neoforge.network.handling.IPayloadContext context) {
        context.enqueueWork(() -> {
            long start = System.nanoTime();
            if (context.player() instanceof ServerPlayer player) sendItemDefinitions(player);
            Profiler.record("network.item_definitions_request", start);
        });
    }

    private static void handlePlayerData(PlayerDataPayload payload, net.neoforged.neoforge.network.handling.IPayloadContext context) {
        context.enqueueWork(() -> {
            long start = System.nanoTime();
            ClientDevelopmentState.apply(payload.playerId(), payload.revision(), payload.coins());
            Profiler.record("network.player_development", start);
        });
    }

    private static void handleOpenInventory(OpenAvariceInventoryPayload payload, net.neoforged.neoforge.network.handling.IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                sendPlayerData(player, com.revilodev.avarice.persistence.PlayerDataStore.get(player.level().getServer()).getOrCreate(player.getUUID()));
                player.openMenu(new net.minecraft.world.SimpleMenuProvider((containerId, inventory, ignored) -> new AvariceInventoryMenu(containerId, inventory), Component.literal("Avarice Inventory")));
            }
        });
    }

    private static void handleRoomAuthoring(RoomAuthoringRequestPayload payload, net.neoforged.neoforge.network.handling.IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !RoomAuthoring.enabled(player)
                    || !player.blockPosition().closerThan(payload.pos(), 8.0D)) return;
            var level = (ServerLevel) player.level();
            if (!level.hasChunkAt(payload.pos()) || !(level.getBlockEntity(payload.pos()) instanceof RoomEditData editor)) return;
            var state = editor.getBlockState();
            try {
                if (payload.mode() == 1 && state.is(AvariceBlocks.ROOM_MARKER.get()) && payload.action().equals("apply")) {
                    var marker = GSON.fromJson(payload.form(), RoomMarker.class);
                    if (marker == null) throw new IllegalArgumentException("Marker settings are required.");
                    if (marker.type() == com.revilodev.avarice.room.RoomMarkerType.CONNECTION
                            && (marker.connectionId().isBlank() || marker.connectionId().length() > 64)) {
                        throw new IllegalArgumentException("Enter a connection ID with 1 to 64 characters.");
                    }
                    editor.setMarker(marker);
                    RoomAuthoring.message(player, "Marker updated at " + payload.pos().toShortString());
                } else if (payload.mode() == 0 && (state.is(AvariceBlocks.ROOM_CONTROLLER.get()) || editor.isController() && payload.action().equals("delete"))) {
                    if (payload.action().equals("delete")) {
                        var expected = GSON.fromJson(payload.form(), RoomEditData.Controller.class);
                        if (!editor.controller().equals(expected) || !java.util.Objects.equals(payload.first().orElse(null), editor.first())
                                || !java.util.Objects.equals(payload.second().orElse(null), editor.second()))
                            throw new IllegalArgumentException("Structure settings changed. Reopen the editor before deleting.");
                        RoomAuthoring.delete(player, editor);
                        return;
                    }
                    if (payload.action().equals("refresh")) {
                        if (StructureWorld.isGallery(level)) StructureWorld.refresh(level, player, false);
                        else {
                            RoomLibrary.refresh(level.getServer());
                            RoomAuthoring.message(player, "Structure library refreshed");
                        }
                        return;
                    }
                    if (payload.action().equals("rebuild")) {
                        StructureWorld.refresh(level, player, true);
                        return;
                    }
                    if (payload.action().equals("edit_off")) {
                        RoomAuthoring.editMode(player, editor, false);
                        return;
                    }
                    var settings = GSON.fromJson(payload.form(), RoomEditData.Controller.class);
                    com.revilodev.avarice.room.RoomDefinition.id(settings.theme(), settings.name(), settings.variant());
                    var bounds = editor.selection();
                    if (!editor.editing()) {
                        boolean first = payload.first().isPresent();
                        boolean second = payload.second().isPresent();
                        if (first != second) throw new IllegalArgumentException("Enter both corners or leave both blank.");
                        if (first) bounds = new com.revilodev.avarice.room.Selection(payload.first().get(), payload.second().get());
                    }
                    if (bounds != null) RoomAuthoring.checkBounds(level, bounds);
                    switch (payload.action()) {
                        case "edit_on" -> {
                            if (!editor.editing()) {
                                if (bounds != null || editor.first() == null && editor.second() == null) editor.setController(settings, bounds);
                                RoomAuthoring.editMode(player, editor, true);
                            }
                        }
                        case "corners" -> RoomAuthoring.applyCorners(player, editor, settings,
                                payload.first().isPresent() && payload.second().isPresent() ? bounds : null);
                        case "load" -> RoomAuthoring.load(player, editor, settings, bounds);
                        case "save", "save_as", "validate" -> {
                            if (bounds == null) throw new IllegalArgumentException("Set both structure corners first.");
                            RoomAuthoring.save(player, editor, settings, bounds, payload.action().equals("validate"), payload.action().equals("save_as"));
                        }
                        default -> throw new IllegalArgumentException("Unknown structure action.");
                    }
                }
            } catch (RuntimeException | java.io.IOException exception) {
                RoomAuthoring.message(player, "Structure operation failed: " + exception.getMessage());
            }
        });
    }

    private static void openClientRoomEditor(RoomAuthoringPayload payload) {
        try {
            Class.forName("com.revilodev.avarice.client.ui.ClientRoomAuthoring")
                    .getMethod("open", RoomAuthoringPayload.class)
                    .invoke(null, payload);
        } catch (ReflectiveOperationException exception) {
            Avarice.LOGGER.warn("Could not open room authoring screen", exception);
        }
    }

    private static void invokeClient(String className, String method, Class<?> payloadType, Object payload) {
        try {
            Class.forName(className).getMethod(method, payloadType).invoke(null, payload);
        } catch (ReflectiveOperationException exception) {
            Avarice.LOGGER.warn("Could not update client tower state", exception);
        }
    }
}
