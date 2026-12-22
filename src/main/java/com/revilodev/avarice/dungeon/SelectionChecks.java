package com.revilodev.avarice.dungeon;

import com.revilodev.avarice.combat.Shields;
import com.revilodev.avarice.currency.Coins;
import com.revilodev.avarice.inventory.AvariceInventoryMenu;
import com.revilodev.avarice.registry.AvariceItems;
import java.util.*;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.revilodev.runic.stat.*;

public final class SelectionChecks {
    private SelectionChecks() { }
    private static void require(boolean value, String message) { if (!value) throw new IllegalStateException(message); }
    public static void check(GameTestHelper helper) {
        var player = (net.minecraft.server.level.ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        var channel = new io.netty.channel.embedded.EmbeddedChannel(connection);
        var server = helper.getLevel().getServer();
        new net.minecraft.server.network.ServerGamePacketListenerImpl(server, connection, player,
                net.minecraft.server.network.CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet) { }
        };
        var manager = DungeonRunManager.get(server);
        var location = DungeonLocation.fromPlayer(player);
        var run = DungeonRun.create(player.getUUID(), 100, location, location, 0).changeStatus(DungeonRunStatus.PREPARING, 0)
                .beginFloorTransition(1, 0).completeFloorTransition(0);
        var data = DungeonRunSavedData.get(server);
        data.put(run);
        try {
            var shield = new ItemStack(Items.SHIELD);
            player.setItemSlot(EquipmentSlot.OFFHAND, shield);
            require(Math.abs(Shields.chance(player) - .05F) < .0001, "shield base chance is not five percent");
            var bonuses = new EnumMap<RuneStatType, Float>(RuneStatType.class);
            bonuses.put(RuneStatType.BLOCK_CHANCE, 20F);
            RuneStats.set(shield, new RuneStats(bonuses));
            require(Math.abs(Shields.chance(player) - .25F) < .0001, "runic block chance did not add to the base chance");
            try {
                var total = Class.forName("net.revilodev.runic.stat.RuneStatEvents").getDeclaredMethod("getTotal", net.minecraft.world.entity.LivingEntity.class, RuneStatType.class);
                total.setAccessible(true);
                require((float)total.invoke(null, player, RuneStatType.BLOCK_CHANCE) == 0, "runic still performs a duplicate shield roll");
            } catch (ReflectiveOperationException exception) { throw new IllegalStateException(exception); }
            player.startUsingItem(net.minecraft.world.InteractionHand.OFF_HAND);
            require(!player.isUsingItem(), "manual shield blocking remains enabled");

            var inventory = new AvariceInventoryMenu(45, player.getInventory());
            var toolSlot = inventory.getSlot(31 + AvariceInventoryMenu.PAXEL_SLOT);
            require(toolSlot.x == 80 && toolSlot.y == 26, "paxel slot is not above the magnet");
            require(toolSlot.mayPlace(new ItemStack(AvariceItems.MANA_STEEL_PAXEL.get())) && !toolSlot.mayPlace(new ItemStack(Items.DIAMOND)), "paxel slot accepts other items");
            require(com.revilodev.avarice.inventory.SlotRules.equipment(AvariceInventoryMenu.PAXEL_SLOT), "stash does not protect the equipped paxel");
            require(!com.revilodev.avarice.inventory.SlotRules.accepts(AvariceInventoryMenu.PAXEL_SLOT, new ItemStack(Items.DIAMOND)), "inventory routing fills the paxel slot with loot");
            player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            var pos = helper.absolutePos(net.minecraft.core.BlockPos.ZERO);
            var block = new net.neoforged.neoforge.event.level.block.BreakBlockEvent(helper.getLevel(), pos, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), player);
            com.revilodev.avarice.world.AvariceServerEvents.weaponBreaking(block);
            require(block.isCanceled(), "weapons can still break blocks");
            player.getInventory().setItem(AvariceInventoryMenu.PAXEL_SLOT, new ItemStack(AvariceItems.MANA_STEEL_PAXEL.get()));
            player.getInventory().setSelectedSlot(AvariceInventoryMenu.PAXEL_SLOT);
            var mining = new net.neoforged.neoforge.event.level.block.BreakBlockEvent(helper.getLevel(), pos, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), player);
            com.revilodev.avarice.world.AvariceServerEvents.weaponBreaking(mining);
            require(!mining.isCanceled() && com.revilodev.avarice.inventory.AvariceInventorySlots.canUseWeapon(player, net.minecraft.world.InteractionHand.MAIN_HAND), "equipped paxel is prevented from mining");
            player.getInventory().setSelectedSlot(0);
            player.getInventory().setItem(0, ItemStack.EMPTY);
            player.getInventory().setItem(AvariceInventoryMenu.PRIMARY_SLOT, new ItemStack(Items.IRON_SWORD));
            var stats = com.revilodev.avarice.combat.BuildStats.read(player, com.revilodev.avarice.combat.RangedBalance.current());
            require(stats.summary().get(0).label().equals("Damage") && stats.summary().get(0).value() > 1, "empty hand did not fall back to primary weapon damage");
            require(stats.summary().get(1).label().equals("Health"), "summary power was not replaced with health");

            var state = new DungeonDeck.RunState(player.getUUID(), Set.of(player.getUUID()));
            DungeonDeck.rollBoosterOptions(state, player.getRandom());
            Coins.set(player, 0);
            var menu = (DungeonWaveMenu)DungeonWaveMenu.provider(state, 1).createMenu(46, player.getInventory(), player);
            player.containerMenu = menu;
            int paid = 1;
            require(state.boosterOptions().get(paid).cost() > 0, "paid booster fixture is free");
            require(!menu.clickMenuButton(player, paid) && state.hand().isEmpty(), "unaffordable booster was granted");
            Coins.set(player, 100000);
            int cost = state.boosterOptions().get(paid).cost();
            var cards = state.boosterOptions().get(paid).cards();
            require(menu.clickMenuButton(player, paid), "affordable booster could not be purchased");
            require(Coins.balance(player) == 100000 - cost, "booster price was not deducted once");
            require(state.hand().size() == cards.size() && state.hand().containsAll(cards), "revealed cards differ from purchased cards");
            require(menu.stillValid(player), "booster menu closed before its animation completed");
            require(!menu.clickMenuButton(player, paid) && Coins.balance(player) == 100000 - cost, "replayed purchase charged twice");
            var deck = DeckMenu.provider(state).createMenu(47, player.getInventory(), player);
            require(deck.clickMenuButton(player, 4096 + 512 * 513), "drag move from hand to deck was rejected");
            require(state.cards().size() == 1 && state.hand().size() == cards.size() - 1, "drag move did not transfer the card");
            deck = DeckMenu.provider(state).createMenu(48, player.getInventory(), player);
            require(deck.clickMenuButton(player, 512) && state.cards().isEmpty(), "deck card could not return to the hand");
            coinMarkers(helper);
            com.revilodev.avarice.combat.BossChecks.check(helper);
            com.revilodev.avarice.Avarice.LOGGER.info("Selection checks passed purchases drag transfers shields tool slot stats coin markers and floor one boss damage");
        } finally {
            data.put(run.terminate(DungeonRunStatus.ABANDONED, 0));
            channel.finishAndReleaseAll();
        }
        helper.succeed();
    }

    private static void coinMarkers(GameTestHelper helper) {
        var level = helper.getLevel();
        var origin = helper.absolutePos(net.minecraft.core.BlockPos.ZERO).offset(16, 0, 16);
        for (int x = -4; x <= 10; x++) for (int z = -4; z <= 4; z++) {
            level.setBlock(origin.offset(x, 0, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(origin.offset(x, 1, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        }
        var coins = new com.revilodev.avarice.room.RoomMarker(com.revilodev.avarice.room.RoomMarkerType.LOOT_SPAWN, 0, 1, 0, "north", "", "", 1, 1, 3, 25, "coins", 100);
        var crates = new com.revilodev.avarice.room.RoomMarker(com.revilodev.avarice.room.RoomMarkerType.LOOT_SPAWN, 6, 1, 0, "north", "", "", 1, 1, 3, 100, "common", 100);
        var def = new com.revilodev.avarice.room.RoomDefinition(1, "coin-check", com.revilodev.avarice.room.RoomType.ROOM, 12, 3, 9, 0, 0, 0,
                List.of("minecraft:air"), List.of(coins, crates), List.of(com.revilodev.avarice.room.RoomRotation.NONE), List.of(), 1);
        var placement = new com.revilodev.avarice.room.RoomPlacement(new com.revilodev.avarice.room.RoomSnapshot(def, List.of()), origin, com.revilodev.avarice.room.RoomRotation.NONE);
        var steps = com.revilodev.avarice.room.RoomAssembler.runtimeMarkers(level, List.of(placement), new com.revilodev.avarice.room.FloorLayout(List.of(placement), List.of()), 721, "coin-check", 1);
        while (!steps.advance()) { }
        require(level.getBlockState(origin.above()).is(com.revilodev.avarice.registry.AvariceBlocks.COIN_PILE.get()), "explicit coin marker did not spawn a coin pile");
        require(level.getBlockState(origin.offset(6, 1, 0)).is(com.revilodev.avarice.registry.AvariceBlocks.LOOT_CRATE.get()), "common loot marker did not spawn a crate");
        int nearby = 0;
        for (int x = 3; x <= 9; x++) for (int z = -3; z <= 3; z++)
            if (level.getBlockState(origin.offset(x, 1, z)).is(com.revilodev.avarice.registry.AvariceBlocks.COIN_PILE.get())) nearby++;
        require(nearby > 0, "crates have no nearby coin piles");
    }
}
