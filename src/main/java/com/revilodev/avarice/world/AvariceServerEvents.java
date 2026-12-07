package com.revilodev.avarice.world;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.revilodev.avarice.Avarice;
import com.revilodev.avarice.currency.Coins;
import com.revilodev.avarice.dungeon.DungeonOperationResult;
import com.revilodev.avarice.dungeon.DungeonRunManager;
import com.revilodev.avarice.inventory.AvariceInventoryMenu;
import com.revilodev.avarice.inventory.AvariceInventorySlots;
import com.revilodev.avarice.devtools.DevEnv;
import com.revilodev.avarice.room.RoomAssembler;
import com.revilodev.avarice.room.RoomAuthoring;
import com.revilodev.avarice.room.RoomCapture;
import com.revilodev.avarice.room.RoomFixtures;
import com.revilodev.avarice.room.RoomStore;
import com.revilodev.avarice.room.RoomMarkerType;
import com.revilodev.avarice.room.RoomType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.level.storage.LevelData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import java.util.UUID;

@EventBusSubscriber(modid = Avarice.MODID)
public final class AvariceServerEvents {
    private AvariceServerEvents() { }

    @SubscribeEvent
    public static void registerCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("coins")
                .executes(context -> showCoins(context.getSource().getPlayerOrException(), context.getSource()))
                .then(Commands.literal("set").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("amount", LongArgumentType.longArg(0)).executes(context -> coins(context.getSource().getPlayerOrException(), LongArgumentType.getLong(context, "amount"), true))))
                .then(Commands.literal("add").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("amount", LongArgumentType.longArg(1)).executes(context -> coins(context.getSource().getPlayerOrException(), LongArgumentType.getLong(context, "amount"), false)))));
        event.getDispatcher().register(Commands.literal("transfer")
                .then(Commands.argument("amount", IntegerArgumentType.integer(1))
                        .then(Commands.argument("id", StringArgumentType.word()).executes(context -> {
                            ServerPlayer sender = context.getSource().getPlayerOrException();
                            ServerPlayer target;
                            try { target = context.getSource().getServer().getPlayerList().getPlayer(UUID.fromString(StringArgumentType.getString(context, "id"))); }
                            catch (IllegalArgumentException exception) { context.getSource().sendFailure(Component.literal("Invalid player id")); return 0; }
                            if (target == null || !Coins.transfer(sender, target, IntegerArgumentType.getInteger(context, "amount"))) { context.getSource().sendFailure(Component.literal("Coin transfer failed")); return 0; }
                            return Command.SINGLE_SUCCESS;
                        }))));
        if (!developmentEnabled()) return;
        event.getDispatcher().register(
                Commands.literal("avarice")
                        .then(Commands.literal("dev")
                                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .then(Commands.literal("abyss").executes(context -> execute(
                                        context.getSource(),
                                        DungeonRunManager.get(context.getSource().getServer()).enterAbyss(context.getSource().getPlayerOrException())
                                )))
                                .then(Commands.literal("inventory").executes(context -> {
                                    ServerPlayer player = context.getSource().getPlayerOrException();
                                    player.openMenu(new SimpleMenuProvider((containerId, inventory, ignored) -> new AvariceInventoryMenu(containerId, inventory), Component.literal("Avarice Inventory")));
                                    return Command.SINGLE_SUCCESS;
                                }))
                                .then(Commands.literal("room")
                                        .then(Commands.literal("selection")
                                                .then(Commands.literal("info").executes(context -> {
                                                    RoomAuthoring.report(context.getSource().getPlayerOrException());
                                                    return Command.SINGLE_SUCCESS;
                                                }))
                                                .then(Commands.literal("clear").executes(context -> {
                                                    RoomAuthoring.clear(context.getSource().getPlayerOrException());
                                                    return Command.SINGLE_SUCCESS;
                                                })))
                                        .then(Commands.literal("save")
                                                .then(Commands.argument("id", StringArgumentType.word())
                                                        .then(Commands.argument("type", StringArgumentType.word()).executes(context -> saveRoom(
                                                                context.getSource().getPlayerOrException(),
                                                                StringArgumentType.getString(context, "id"),
                                                                StringArgumentType.getString(context, "type"))))))
                                        .then(Commands.literal("controller")
                                                .then(Commands.literal("set")
                                                        .then(Commands.argument("id", StringArgumentType.word())
                                                                .then(Commands.argument("type", StringArgumentType.word()).executes(context -> configureController(
                                                                        context.getSource().getPlayerOrException(),
                                                                        StringArgumentType.getString(context, "id"),
                                                                        StringArgumentType.getString(context, "type")))))))
                                        .then(Commands.literal("marker")
                                                .then(Commands.literal("set")
                                                        .then(Commands.argument("type", StringArgumentType.word())
                                                                .then(Commands.argument("data", StringArgumentType.word())
                                                                        .executes(context -> configureMarker(
                                                                                context.getSource().getPlayerOrException(),
                                                                                StringArgumentType.getString(context, "type"),
                                                                                StringArgumentType.getString(context, "data"), ""))
                                                                        .then(Commands.argument("connection", StringArgumentType.word()).executes(context -> configureMarker(
                                                                                context.getSource().getPlayerOrException(),
                                                                                StringArgumentType.getString(context, "type"),
                                                                                StringArgumentType.getString(context, "data"),
                                                                                StringArgumentType.getString(context, "connection"))))))))
                                        .then(Commands.literal("load")
                                                .then(Commands.argument("id", StringArgumentType.word()).executes(context -> loadRoom(
                                                        context.getSource().getPlayerOrException(), StringArgumentType.getString(context, "id")))))
                                        .then(Commands.literal("generate")
                                                .executes(context -> generateFloor(context.getSource().getPlayerOrException(), context.getSource().getLevel().getGameTime()))
                                                .then(Commands.argument("seed", LongArgumentType.longArg()).executes(context -> generateFloor(
                                                        context.getSource().getPlayerOrException(), LongArgumentType.getLong(context, "seed"))))))
                                .then(Commands.literal("debug").then(Commands.literal("coins")
                                        .then(Commands.literal("set").then(Commands.argument("amount", IntegerArgumentType.integer(0)).executes(context -> coins(context.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(context, "amount"), true))))
                                        .then(Commands.literal("add").then(Commands.argument("amount", IntegerArgumentType.integer(1)).executes(context -> coins(context.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(context, "amount"), false))))
                                        .then(Commands.literal("reset").executes(context -> coins(context.getSource().getPlayerOrException(), 0, true)))))
                                .then(Commands.literal("run")
                                        .then(Commands.literal("start").executes(context -> execute(
                                                context.getSource(),
                                                DungeonRunManager.get(context.getSource().getServer()).startRun(context.getSource().getPlayerOrException())
                                        )))
                                        .then(Commands.literal("next").executes(context -> execute(
                                                context.getSource(),
                                                DungeonRunManager.get(context.getSource().getServer()).advanceFloor(context.getSource().getPlayerOrException())
                                        )))
                                        .then(Commands.literal("return").executes(context -> execute(
                                                context.getSource(),
                                                DungeonRunManager.get(context.getSource().getServer()).abandonRun(context.getSource().getPlayerOrException())
                                        )))
                                        .then(Commands.literal("status").executes(context -> status(context.getSource()))))
                        )
        );
    }

    @SubscribeEvent
    public static void playerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            DungeonRunManager.get(player.level().getServer()).reconcile(player);
            syncDaylight(player);
            com.revilodev.avarice.network.Network.sendPlayerData(player, com.revilodev.avarice.persistence.PlayerDataStore.get(player.level().getServer()).getOrCreate(player.getUUID()));
        }
    }

    @SubscribeEvent
    public static void playerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) syncDaylight(player);
    }

    private static void syncDaylight(ServerPlayer player) {
        if (player.level().dimension().equals(AvariceDimensions.ABYSS)) Daylight.get(player.level()).sync(player);
    }

    @SubscribeEvent
    public static void serverStarted(ServerStartedEvent event) {
        DungeonRunManager manager = DungeonRunManager.get(event.getServer());
        if (!manager.initializeAbyss()) {
            Avarice.LOGGER.error("The Abyss could not be initialized as the default spawn dimension");
            return;
        }
        event.getServer().setRespawnData(LevelData.RespawnData.of(AvariceDimensions.ABYSS, AvariceDimensions.ABYSS_SPAWN, 180.0F, 0.0F));
    }

    @SubscribeEvent
    public static void entityJoinedLevel(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide()
                && event.getEntity() instanceof Mob
                && event.getLevel().dimension().equals(AvariceDimensions.ABYSS)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void removeHunger(PlayerTickEvent.Post event) {
        if (event.getEntity().level().isClientSide()) return;
        var player = event.getEntity();
        AvariceInventorySlots.updateWeaponModifiers(player, player.getInventory().getSelectedSlot());
        player.getFoodData().setFoodLevel(20);
        event.getEntity().getFoodData().setSaturation(20.0F);
    }

    @SubscribeEvent
    public static void collectCoinPile(PlayerInteractEvent.RightClickBlock event) {
        if (authoring(event.getEntity(), event.getItemStack())) {
            if (!event.getLevel().isClientSide()) RoomAuthoring.selectSecond((ServerPlayer) event.getEntity(), event.getPos());
            event.setCanceled(true);
            return;
        }
        if (event.getLevel().isClientSide() || !event.getLevel().getBlockState(event.getPos()).is(com.revilodev.avarice.registry.AvariceBlocks.COIN_PILE.get())) return;
        ServerPlayer player = (ServerPlayer) event.getEntity();
        Coins.add(player, 20 + player.getRandom().nextInt(31));
        event.getLevel().removeBlock(event.getPos(), false);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void selectRoomCorner(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START || !authoring(event.getEntity(), event.getItemStack())) return;
        if (!event.getLevel().isClientSide()) RoomAuthoring.selectFirst((ServerPlayer) event.getEntity(), event.getPos());
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void awardDungeonMobCoins(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide() || !event.getEntity().level().dimension().equals(AvariceDimensions.DUNGEON) || !(event.getEntity() instanceof Mob)) return;
        if (event.getSource().getEntity() instanceof ServerPlayer player) Coins.add(player, 1 + player.getRandom().nextInt(5));
    }

    private static int execute(CommandSourceStack source, DungeonOperationResult result) {
        Component message = Component.translatable(result.messageKey(), result.run() == null ? 0 : result.run().currentFloor());
        if (result.success()) source.sendSuccess(() -> message, false);
        else source.sendFailure(message);
        return result.success() ? Command.SINGLE_SUCCESS : 0;
    }

    private static int status(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        DungeonRunManager.get(source.getServer()).diagnostics(player).forEach(source::sendSystemMessage);
        return Command.SINGLE_SUCCESS;
    }

    private static boolean developmentEnabled() {
        return Boolean.getBoolean("avarice.devtools");
    }

    private static int showCoins(ServerPlayer player, CommandSourceStack source) {
        source.sendSuccess(() -> Component.literal("Coins: " + Coins.balance(player)), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int coins(ServerPlayer player, long amount, boolean set) {
        if (set) Coins.set(player, amount); else Coins.add(player, amount);
        player.sendSystemMessage(Component.literal("Coins: " + Coins.balance(player)));
        return Command.SINGLE_SUCCESS;
    }

    private static int saveRoom(ServerPlayer player, String id, String typeId) {
        try {
            var selection = RoomAuthoring.selection(player);
            if (selection == null) throw new IllegalArgumentException("select two corners first");
            var snapshot = RoomCapture.capture((ServerLevel) player.level(), selection, id, RoomType.parse(typeId), RoomAuthoring.markers(player));
            new RoomStore(player.level().getServer().getWorldPath(LevelResource.ROOT).resolve("config/avarice-dev/rooms")).save(snapshot);
            player.sendSystemMessage(Component.literal("Saved room " + id + " with " + snapshot.blocks().size() + " blocks."));
            return Command.SINGLE_SUCCESS;
        } catch (Exception exception) {
            player.sendSystemMessage(Component.literal("Room save failed: " + exception.getMessage()));
            Avarice.LOGGER.warn("Room save failed", exception);
            return 0;
        }
    }

    private static int generateFloor(ServerPlayer player, long seed) {
        try {
            var placements = RoomAssembler.planFloor(RoomFixtures.load(), player.blockPosition().offset(2, 0, 2), seed);
            int blocks = RoomAssembler.placeFloor((ServerLevel) player.level(), placements);
            player.sendSystemMessage(Component.literal("Generated floor one with " + placements.size() + " rooms, " + blocks + " blocks, seed " + seed + "."));
            return Command.SINGLE_SUCCESS;
        } catch (Exception exception) {
            player.sendSystemMessage(Component.literal("Floor generation failed: " + exception.getMessage()));
            Avarice.LOGGER.warn("Floor generation failed", exception);
            return 0;
        }
    }

    private static int loadRoom(ServerPlayer player, String id) {
        try {
            var snapshot = new RoomStore(player.level().getServer().getWorldPath(LevelResource.ROOT).resolve("config/avarice-dev/rooms")).load(id);
            player.sendSystemMessage(Component.literal("Loaded room " + id + ": " + snapshot.definition().width() + "x" + snapshot.definition().height() + "x" + snapshot.definition().depth()
                    + ", " + snapshot.blocks().size() + " blocks."));
            return Command.SINGLE_SUCCESS;
        } catch (Exception exception) {
            player.sendSystemMessage(Component.literal("Room load failed: " + exception.getMessage()));
            return 0;
        }
    }

    private static int configureController(ServerPlayer player, String id, String typeId) {
        try {
            RoomAuthoring.configureController(player, id, RoomType.parse(typeId));
            return Command.SINGLE_SUCCESS;
        } catch (Exception exception) {
            player.sendSystemMessage(Component.literal("Controller configuration failed: " + exception.getMessage()));
            return 0;
        }
    }

    private static int configureMarker(ServerPlayer player, String typeId, String dataId, String connectionId) {
        try {
            RoomAuthoring.configureMarker(player, RoomMarkerType.valueOf(typeId.toUpperCase(java.util.Locale.ROOT)), dataId, connectionId);
            return Command.SINGLE_SUCCESS;
        } catch (Exception exception) {
            player.sendSystemMessage(Component.literal("Marker configuration failed: " + exception.getMessage()));
            return 0;
        }
    }

    private static boolean authoring(net.minecraft.world.entity.player.Player player, net.minecraft.world.item.ItemStack stack) {
        return DevEnv.enabled() && player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER) && stack.is(Items.WOODEN_AXE);
    }
}
