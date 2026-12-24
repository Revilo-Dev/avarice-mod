package com.revilodev.avarice.loot;

import com.revilodev.avarice.registry.AvariceBlocks;
import com.revilodev.avarice.registry.AvariceItems;
import com.revilodev.avarice.runic.Gear;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

public final class PickupChecks {
    private PickupChecks() { }
    private static void require(boolean value, String message) { if (!value) throw new IllegalStateException(message); }

    public static void check(GameTestHelper helper) {
        var level = helper.getLevel();
        var random = RandomSource.create(22031);
        var junk = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM, net.minecraft.resources.Identifier.parse("avarice:junk"));
        int trash = 0, mana = 0, boosted = 0;
        for (int i = 0; i < 2000; i++) {
            var base = Gear.loot(level, "common", random, 1, false, false);
            if (base.is(junk)) trash++;
            if (base.is(AvariceItems.MANA_STEEL_INGOT.get()) || base.is(AvariceItems.MANA_STEEL_SCRAP.get())) mana++;
            if (base.is(Gear.METALS)) boosted--;
            var extra = Gear.loot(level, "common", random, 1, false, false, .25);
            if (extra.is(Gear.METALS)) boosted++;
            var guaranteed = Gear.loot(level, "legendary", random, 1, false, false, 1);
            require(guaranteed.is(Gear.METALS), "metal modifier did not select a metal");
            var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(guaranteed.getItem()).toString();
            require(com.revilodev.avarice.runic.GearData.current().progression().itemWeight(id, 1) > 0, "metal modifier bypassed floor restriction");
        }
        require(trash > 1200 && mana < 120, "floor one resource balance produced " + trash + " junk and " + mana + " mana steel in 2000 rolls");
        require(boosted > 200, "metal modifier did not improve metal drops");
        var player = (ServerPlayer)helper.makeMockServerPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        var channel = new io.netty.channel.embedded.EmbeddedChannel(connection);
        new net.minecraft.server.network.ServerGamePacketListenerImpl(level.getServer(), connection, player,
                net.minecraft.server.network.CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet) { }
        };
        var pos = helper.absolutePos(new BlockPos(1, 2, 1));
        player.setPos(pos.getX(), pos.getY(), pos.getZ());
        player.getInventory().setSelectedSlot(com.revilodev.avarice.inventory.AvariceInventoryMenu.PRIMARY_SLOT);
        var weapon = new ItemStack(net.minecraft.world.item.Items.IRON_SWORD);
        player.getInventory().setItem(com.revilodev.avarice.inventory.AvariceInventoryMenu.PRIMARY_SLOT, weapon);
        player.getInventory().setItem(com.revilodev.avarice.inventory.AvariceInventoryMenu.PAXEL_SLOT, new ItemStack(AvariceItems.MANA_STEEL_PAXEL.get()));
        try {
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            var tool = player.getInventory().getItem(com.revilodev.avarice.inventory.AvariceInventoryMenu.PAXEL_SLOT);
            require(player.getDestroySpeed(level.getBlockState(pos), pos) > 1 && player.hasCorrectToolForDrops(level.getBlockState(pos), level, pos), "slotted paxel did not supply mining speed and harvest tier");
            require(player.gameMode.destroyBlock(pos), "slotted paxel could not mine while holding a weapon");
            require(tool.getDamageValue() > 0 && player.getMainHandItem() == weapon && weapon.getDamageValue() == 0, "mining damaged or replaced the held weapon");
            var coins = com.revilodev.avarice.currency.Coins.balance(player);
            level.setBlock(pos, AvariceBlocks.COIN_PILE.get().defaultBlockState(), 3);
            require(level.getBlockState(pos).getDestroyProgress(player, level, pos) >= 1, "coin pile is not instant with paxel");
            require(player.gameMode.destroyBlock(pos) && level.getBlockState(pos).isAir(), "paxel did not break coin pile");
            require(com.revilodev.avarice.currency.Coins.balance(player) > coins, "breaking coin pile lost its coins");
            level.setBlock(pos, AvariceBlocks.KNOWLEDGE_BOOK_BLOCK.get().defaultBlockState(), 3);
            require(level.getBlockState(pos).getDestroyProgress(player, level, pos) >= 1, "book is not instant with paxel");
            int before = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(1)).size();
            require(player.gameMode.destroyBlock(pos) && level.getBlockState(pos).isAir(), "paxel did not break book");
            require(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(1)).size() == before + 1, "book break lost or duplicated knowledge");
            tool.setDamageValue(tool.getMaxDamage() - 1);
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            require(player.gameMode.destroyBlock(pos), "nearly broken paxel could not mine");
            require(player.getInventory().getItem(com.revilodev.avarice.inventory.AvariceInventoryMenu.PAXEL_SLOT).isEmpty()
                    && player.getMainHandItem() == weapon, "broken paxel removed the held weapon");
            var heart = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse("avarice:heart")));
            var boundHeart = heart.copy();
            net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, boundHeart, tag -> {
                var root = new net.minecraft.nbt.CompoundTag(); root.putBoolean("dungeon_bound", true); tag.put("avarice", root);
            });
            com.revilodev.avarice.inventory.Stacks.apply(player, heart);
            com.revilodev.avarice.inventory.Stacks.apply(player, boundHeart);
            require(ItemStack.isSameItemSameComponents(heart, boundHeart), "loadout heart stones still cannot stack with loot");
        } finally {
            level.removeBlock(pos, false);
            channel.finishAndReleaseAll();
        }
        helper.succeed();
    }
}
