package com.revilodev.avarice.world;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.revilodev.avarice.Avarice;
import com.revilodev.avarice.currency.Coins;
import com.revilodev.avarice.currency.CoinEffects;
import com.revilodev.avarice.room.MobPool;
import com.revilodev.avarice.dungeon.DungeonOperationResult;
import com.revilodev.avarice.dungeon.DungeonPreview;
import com.revilodev.avarice.dungeon.DungeonRunManager;
import com.revilodev.avarice.dungeon.DungeonCommands;
import com.revilodev.avarice.party.PartyCommands;
import com.revilodev.avarice.party.PartyManager;
import com.revilodev.avarice.inventory.AvariceInventoryMenu;
import com.revilodev.avarice.inventory.AvariceInventorySlots;
import com.revilodev.avarice.devtools.DevEnv;
import com.revilodev.avarice.room.RoomAuthoring;
import com.revilodev.avarice.room.RoomLibrary;
import com.revilodev.avarice.room.RoomTasks;
import com.revilodev.avarice.room.RoomType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.level.storage.LevelData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import java.util.UUID;
import net.minecraft.world.level.gamerules.GameRules;

@EventBusSubscriber(modid = Avarice.MODID)
public final class AvariceServerEvents {
    private AvariceServerEvents() { }

    @SubscribeEvent
    public static void registerCommands(RegisterCommandsEvent event) {
        DungeonCommands.register(event.getDispatcher());
        PartyCommands.register(event.getDispatcher());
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
        event.getDispatcher().register(
                Commands.literal("avarice")
                        .then(Commands.literal("debug")
                                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                                .then(Commands.literal("coins")
                                        .then(Commands.literal("set").then(Commands.argument("amount", IntegerArgumentType.integer(0))
                                                .executes(context -> coins(context.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(context, "amount"), true))))
                                        .then(Commands.literal("add").then(Commands.argument("amount", IntegerArgumentType.integer(1))
                                                .executes(context -> coins(context.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(context, "amount"), false))))
                                        .then(Commands.literal("reset").executes(context -> coins(context.getSource().getPlayerOrException(), 0, true))))
                        )
                        .then(Commands.literal("dev")
                                .requires(source -> DevEnv.enabled() && Commands.hasPermission(Commands.LEVEL_GAMEMASTERS).test(source))
                                .then(Commands.literal("dungeon")
                                        .requires(source -> source.getEntity() instanceof ServerPlayer player && RoomAuthoring.enabled(player))
                                        .executes(context -> {
                                            context.getSource().sendSuccess(() -> Component.literal("Dungeon tools: enter, reset, exit, save all, reset all, validate"), false);
                                            return 1;
                                        })
                                        .then(Commands.literal("save").then(Commands.literal("all").executes(context -> structureAll(context.getSource(), true))))
                                        .then(Commands.literal("validate").executes(context -> validateStructures(context.getSource())))
                                        .then(Commands.literal("enter").executes(context -> preview(context.getSource(), DungeonPreview::enter)))
                                        .then(Commands.literal("reset").executes(context -> preview(context.getSource(), DungeonPreview::reset))
                                                .then(Commands.literal("all").executes(context -> structureAll(context.getSource(), false))))
                                        .then(Commands.literal("exit").executes(context -> preview(context.getSource(), DungeonPreview::exit))))
                                .then(Commands.literal("structure")
                                        .then(Commands.literal("doorways").then(Commands.literal("set").executes(context -> {
                                                    context.getSource().sendSuccess(() -> Component.literal("Usage: /avarice dev structure doorways set <floor number or connection id> <block>"), false);
                                                    return 1;
                                                })
                                                .then(Commands.argument("floor_id", StringArgumentType.word())
                                                        .then(Commands.argument("block", net.minecraft.commands.arguments.blocks.BlockStateArgument.block(event.getBuildContext()))
                                                                .executes(context -> {
                                                                    com.revilodev.avarice.room.Doorways.get(context.getSource().getServer()).set(StringArgumentType.getString(context, "floor_id"), net.minecraft.commands.arguments.blocks.BlockStateArgument.getBlock(context, "block").getState());
                                                                    context.getSource().sendSuccess(() -> Component.literal("Doorway block saved for " + StringArgumentType.getString(context, "floor_id") + "; applies to generated closures and combat rooms"), false);
                                                                    return 1;
                                                                })))))
                                        .then(Commands.literal("validate").executes(context -> validateStructures(context.getSource())))
                                        .then(Commands.literal("save").then(Commands.literal("all")
                                                .executes(context -> structureAll(context.getSource(), true))))
                                        .then(Commands.literal("reset").then(Commands.literal("all")
                                                .executes(context -> structureAll(context.getSource(), false)))))
                                .then(Commands.literal("abyss").executes(context -> execute(
                                        context.getSource(),
                                        DungeonRunManager.get(context.getSource().getServer()).enterAbyss(context.getSource().getPlayerOrException())
                                )))
                                .then(Commands.literal("inventory").executes(context -> {
                                    ServerPlayer player = context.getSource().getPlayerOrException();
                                    player.openMenu(new SimpleMenuProvider((containerId, inventory, ignored) -> new AvariceInventoryMenu(containerId, inventory), Component.literal("Avarice Inventory")));
                                    return Command.SINGLE_SUCCESS;
                                }))
                                .then(Commands.literal("structure")
                                        .then(Commands.literal("selection")
                                                .then(Commands.literal("info").executes(context -> {
                                                    RoomAuthoring.report(context.getSource().getPlayerOrException());
                                                    return Command.SINGLE_SUCCESS;
                                                }))
                                                .then(Commands.literal("clear").executes(context -> {
                                                    RoomAuthoring.clearCorners(context.getSource().getPlayerOrException());
                                                    return Command.SINGLE_SUCCESS;
                                                })))
                                        .then(Commands.literal("cancel").executes(context -> roomCommand(context.getSource(), "cancel")))
                                        .then(Commands.literal("refresh").executes(context -> roomCommand(context.getSource(), "refresh")))
                                        .then(Commands.literal("rebuild").executes(context -> roomCommand(context.getSource(), "rebuild")))
                                        .then(Commands.literal("migrate").executes(context -> roomCommand(context.getSource(), "migrate")))
                                        .then(Commands.literal("generate")
                                                .then(Commands.argument("seed", LongArgumentType.longArg())
                                                        .executes(context -> preview(context.getSource(), player -> DungeonPreview.enter(player, LongArgumentType.getLong(context, "seed"))))))
                                        .then(Commands.literal("export")
                                                .then(Commands.argument("type", StringArgumentType.word())
                                                        .then(Commands.argument("id", StringArgumentType.word())
                                                                .executes(context -> exportRoom(context.getSource(),
                                                                        StringArgumentType.getString(context, "type"),
                                                                        StringArgumentType.getString(context, "id")))))))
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
            com.revilodev.avarice.knowledge.Archive.sync(player, false, "");
            DungeonPreview.restoreGallery(player);
            if (StructureWorld.isGallery((ServerLevel) player.level())) {
                if (RoomAuthoring.enabled(player)) player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            } else DungeonRunManager.get(player.level().getServer()).reconcile(player);
            PartyManager.refreshHud(player);
            syncDaylight(player);
            com.revilodev.avarice.network.Network.sendPlayerData(player, com.revilodev.avarice.persistence.PlayerDataStore.get(player.level().getServer()).getOrCreate(player.getUUID()));
        }
    }

    @SubscribeEvent
    public static void playerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (event.getFrom().equals(AvariceDimensions.DUNGEON)) {
                com.revilodev.avarice.dungeon.LoadoutPresetRegistry.discardUnsecuredWeapons(player);
                com.revilodev.avarice.persistence.PlayerDataStore.get(player.level().getServer()).setMagnetSlot(player.getUUID(), net.minecraft.world.item.ItemStack.EMPTY);
            }
            RoomAuthoring.forget(player);
            PartyManager.refreshHud(player);
            if (player.level().dimension().equals(AvariceDimensions.DUNGEON)) {
                var manager = DungeonRunManager.get(player.level().getServer());
                manager.openSelectionMenu(player);
                manager.syncDungeonModifiers(player);
            }
            syncDaylight(player);
        }
    }

    @SubscribeEvent
    public static void playerRespawned(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var manager = DungeonRunManager.get(player.level().getServer());
        var run = manager.findActiveRun(player.getUUID()).orElse(null);
        if (run != null && !com.revilodev.avarice.dungeon.PlayerFloors.returning(player, run)) manager.failAfterDeath(player);
        manager.flushCompletion(player);
        com.revilodev.avarice.dungeon.LoadoutPresetRegistry.clearDungeonEquipment(player);
    }

    @SubscribeEvent
    public static void playerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        com.revilodev.avarice.inventory.AvariceInventorySlots.clearCooldowns(event.getEntity());
        if (event.getEntity() instanceof ServerPlayer player) {
            DungeonPreview.close(player);
            com.revilodev.avarice.knowledge.Survey.logout(player);
            RoomAuthoring.forget(player);
            RoomTasks.cancel(player.level().getServer(), player.getUUID());
            PartyManager.handleDisconnect(player);
        }
    }

    private static void syncDaylight(ServerPlayer player) {
        if (player.level().dimension().equals(AvariceDimensions.ABYSS)) Daylight.get(player.level()).sync(player);
    }

    @SubscribeEvent
    public static void serverStarted(ServerStartedEvent event) {
        if (StructureWorld.isGallery(event.getServer().overworld())) {
            StructureWorld.open(event.getServer().overworld());
            return;
        }
        DungeonRunManager manager = DungeonRunManager.get(event.getServer());
        ServerLevel dungeon = event.getServer().getLevel(AvariceDimensions.DUNGEON);
        if (dungeon != null) dungeon.getGameRules().set(GameRules.NATURAL_HEALTH_REGENERATION, false, event.getServer());
        if (!manager.initializeAbyss()) {
            Avarice.LOGGER.error("The Abyss could not be initialized as the default spawn dimension");
            return;
        }
        event.getServer().setRespawnData(LevelData.RespawnData.of(AvariceDimensions.ABYSS, AvariceDimensions.ABYSS_SPAWN, 180.0F, 0.0F));
    }

    @SubscribeEvent
    public static void entityJoinedLevel(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && blockMob(event.getEntity(), event.getLevel().dimension())) {
            event.setCanceled(true);
        }
    }
    public static boolean blockMob(net.minecraft.world.entity.Entity entity, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension) {
        return entity instanceof Mob && dimension.equals(AvariceDimensions.ABYSS)
                && !com.revilodev.avarice.workshop.Attendants.stationNpc(entity);
    }

    @SubscribeEvent
    public static void removeHunger(PlayerTickEvent.Post event) {
        if (event.getEntity().level().isClientSide()) return;
        var player = event.getEntity();
        AvariceInventorySlots.updateWeaponModifiers(player, player.getInventory().getSelectedSlot());
        player.getFoodData().setFoodLevel(20);
        event.getEntity().getFoodData().setSaturation(20.0F);
        if (player instanceof ServerPlayer serverPlayer && player.tickCount % 10 == 0
                && (PartyManager.isInParty(serverPlayer) || serverPlayer.level().dimension().equals(AvariceDimensions.DUNGEON)))
            DungeonRunManager.get(serverPlayer.level().getServer()).refreshPartyHud(serverPlayer);
        if (player instanceof ServerPlayer serverPlayer && player.tickCount % 10 == 0) {
            DungeonRunManager.get(serverPlayer.level().getServer()).reconcileOutsideRun(serverPlayer);
        }
    }

    @SubscribeEvent
    public static void collectCoinPile(PlayerInteractEvent.RightClickBlock event) {
        if (!AvariceInventorySlots.canUseWeapon(event.getEntity(), event.getHand())) {
            event.setCanceled(true);
            return;
        }
        if (event.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND
                && axeCorner(event.getEntity(), event.getItemStack(), event.getPos(), false)) {
            event.setCancellationResult(net.minecraft.world.InteractionResult.CONSUME);
            event.setCanceled(true);
            return;
        }
        if (event.getLevel().isClientSide() || !event.getLevel().getBlockState(event.getPos()).is(com.revilodev.avarice.registry.AvariceBlocks.COIN_PILE.get())) return;
        ServerPlayer player = (ServerPlayer) event.getEntity();
        com.revilodev.avarice.world.block.CoinPileBlock.reward(player, event.getPos());
        event.getLevel().removeBlock(event.getPos(), false);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void selectRoomCorner(PlayerInteractEvent.LeftClickBlock event) {
        if (!event.getEntity().isCreative() && !com.revilodev.avarice.inventory.Mining.equipped(event.getEntity()) && AvariceInventorySlots.isWeapon(event.getEntity().getMainHandItem())) { event.setCanceled(true); return; }
        if (event.getLevel() instanceof ServerLevel level && (com.revilodev.avarice.room.RoomCombat.locked(level, event.getPos()) || com.revilodev.avarice.dungeon.FloorKeys.locked(level, event.getPos())) && !event.getEntity().isCreative()) { event.setCanceled(true); return; }
        var block = event.getLevel().getBlockState(event.getPos()).getBlock();
        if (event.getEntity().level().dimension().equals(AvariceDimensions.DUNGEON) && !event.getEntity().isCreative()
                && (block instanceof net.minecraft.world.level.block.CarpetBlock || block instanceof net.minecraft.world.level.block.TorchBlock || block instanceof net.minecraft.world.level.block.WallTorchBlock)) {
            event.setCanceled(true); return;
        }
        if (!AvariceInventorySlots.canUseWeapon(event.getEntity(), event.getHand())) {
            event.setCanceled(true);
            return;
        }
        if (event.getLevel().getBlockState(event.getPos()).getBlock() instanceof com.revilodev.avarice.world.block.LootCrateBlock) {
            if (event.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START && event.getEntity() instanceof ServerPlayer player)
                com.revilodev.avarice.world.block.LootCrateBlock.hit((ServerLevel)event.getLevel(), event.getPos(), player);
            event.setCanceled(true);
            return;
        }
        if (event.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START
                && axeCorner(event.getEntity(), event.getItemStack(), event.getPos(), true)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void weaponBreaking(net.neoforged.neoforge.event.level.block.BreakBlockEvent event) {
        if (!event.getPlayer().isCreative() && !com.revilodev.avarice.inventory.Mining.equipped(event.getPlayer()) && AvariceInventorySlots.isWeapon(event.getPlayer().getMainHandItem())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void restrictWeaponItemUse(PlayerInteractEvent.RightClickItem event) {
        if (!AvariceInventorySlots.canUseWeapon(event.getEntity(), event.getHand())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void restrictWeaponEntityUse(PlayerInteractEvent.EntityInteract event) {
        if (!AvariceInventorySlots.canUseWeapon(event.getEntity(), event.getHand())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void restrictWeaponAttack(AttackEntityEvent event) {
        if (!AvariceInventorySlots.canUseWeapon(event.getEntity(), net.minecraft.world.InteractionHand.MAIN_HAND)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void awardDungeonMobCoins(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide() || !event.getEntity().level().dimension().equals(AvariceDimensions.DUNGEON)) return;
        if (event.getEntity() instanceof ServerPlayer player) {
            DungeonRunManager.get(player.level().getServer()).failAfterDeath(player);
            return;
        }
        if (!(event.getEntity() instanceof Mob mob) || !isDungeonMob(mob)) return;
        if (event.getSource().getEntity() instanceof ServerPlayer player && MobPool.isCoinMob(mob.getType())) {
            int value = 1 + player.getRandom().nextInt(5);
            Coins.add(player, value);
            CoinEffects.burst(player, mob.blockPosition(), value);
        }
        var level = (ServerLevel)mob.level();
        var manager = DungeonRunManager.get(level.getServer());
        var run = event.getSource().getEntity() instanceof ServerPlayer player ? manager.findActiveRun(player.getUUID()).orElse(null) : null;
        double metals = run == null ? 0 : manager.cardBonus(run.runId(), com.revilodev.avarice.dungeon.DungeonDeck.CardType.METALS_CHANCE);
        int floor = run == null ? 1 : com.revilodev.avarice.dungeon.PlayerFloors.floor((ServerPlayer)event.getSource().getEntity(), run);
        var loot = com.revilodev.avarice.runic.Gear.loot(level, "common", mob.getRandom(), floor, false, false, metals);
        if (!loot.isEmpty()) mob.spawnAtLocation((ServerLevel) mob.level(), loot);
    }

    private static boolean isDungeonMob(Mob mob) {
        return mob.entityTags().stream().anyMatch(tag -> tag.startsWith("avarice_floor_"));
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

    private static int showCoins(ServerPlayer player, CommandSourceStack source) {
        source.sendSuccess(() -> Component.literal("Coins: " + Coins.balance(player)), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int coins(ServerPlayer player, long amount, boolean set) {
        if (set) Coins.set(player, amount); else Coins.add(player, amount);
        player.sendSystemMessage(Component.literal("Coins: " + Coins.balance(player)));
        return Command.SINGLE_SUCCESS;
    }

    private static int roomCommand(CommandSourceStack source, String action) {
        try {
            var player = source.getPlayerOrException();
            switch (action) {
                case "cancel" -> RoomAuthoring.message(player, RoomTasks.cancel(source.getServer(),
                        player.getUUID()) ? "Structure job cancelled" : "No structure job to cancel");
                case "migrate" -> RoomAuthoring.message(player, "Imported " + RoomLibrary.migrate(source.getServer()) + " legacy structures");
                case "refresh" -> {
                    if (StructureWorld.isGallery(source.getLevel())) StructureWorld.refresh(source.getLevel(), player, false);
                    else {
                        RoomLibrary.refresh(source.getServer());
                        RoomAuthoring.message(player, "Structure library refreshed");
                    }
                }
                case "rebuild" -> StructureWorld.refresh(source.getLevel(), player, true);
                default -> throw new IllegalArgumentException("Unknown structure action");
            }
            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            source.sendFailure(Component.literal("Structure operation failed: " + e.getMessage()));
            return 0;
        }
    }

    private static int preview(CommandSourceStack source, PreviewAction action) {
        try {
            action.run(source.getPlayerOrException());
            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            source.sendFailure(Component.literal("Preview failed: " + e.getMessage()));
            return 0;
        }
    }

    @FunctionalInterface
    private interface PreviewAction {
        void run(ServerPlayer player) throws java.io.IOException;
    }

    private static int exportRoom(CommandSourceStack source, String type, String id) {
        try {
            var file = RoomLibrary.export(source.getServer(), RoomType.parse(type), id);
            source.sendSuccess(() -> Component.literal("Exported " + file), false);
            return Command.SINGLE_SUCCESS;
        } catch (Exception e) {
            source.sendFailure(Component.literal("Export failed: " + e.getMessage()));
            return 0;
        }
    }

    private static int validateStructures(CommandSourceStack source) {
        var errors = RoomLibrary.validateAll(source.getServer());
        if (errors.isEmpty()) {
            source.sendSuccess(() -> Component.literal("All tower structures are valid."), false);
            return Command.SINGLE_SUCCESS;
        }
        source.sendFailure(Component.literal("Structure validation found " + errors.size() + " error(s):"));
        errors.forEach(error -> source.sendFailure(Component.literal(error)));
        return 0;
    }

    private static int structureAll(CommandSourceStack source, boolean save) {
        try {
            var player = source.getPlayerOrException();
            if (save) RoomAuthoring.saveAll(player);
            else RoomAuthoring.resetAll(player);
            return Command.SINGLE_SUCCESS;
        } catch (Exception exception) {
            source.sendFailure(Component.literal("Structure operation failed: " + exception.getMessage()));
            return 0;
        }
    }

    private static boolean axeCorner(net.minecraft.world.entity.player.Player player,
                                     net.minecraft.world.item.ItemStack stack, net.minecraft.core.BlockPos pos, boolean first) {
        if (!stack.is(Items.COPPER_AXE)) return false;
        if (player instanceof ServerPlayer serverPlayer) return RoomAuthoring.select(serverPlayer, pos, first);
        return DevEnv.clientEnabled() && (player.isCreative() || player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
                && com.revilodev.avarice.world.block.RoomEditData.nearestEditing(player.level(), pos, RoomAuthoring.AXE_RANGE) != null;
    }
}
