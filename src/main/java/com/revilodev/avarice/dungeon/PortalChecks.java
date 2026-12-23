package com.revilodev.avarice.dungeon;

import com.revilodev.avarice.registry.AvariceBlocks;
import com.revilodev.avarice.combat.Quiver;
import java.util.*;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.GameType;
import net.minecraft.world.item.*;
import net.minecraft.resources.Identifier;
import net.revilodev.aura.skills.*;

public final class PortalChecks {
    private PortalChecks() { }
    private static void require(boolean condition, String message) { if (!condition) throw new IllegalStateException(message); }
    public static void check(GameTestHelper helper) {
        for (var portal : List.of(AvariceBlocks.DUNGEON_GATEWAY, AvariceBlocks.DUNGEON_EXIT, AvariceBlocks.NEXT_FLOOR, AvariceBlocks.EARLY_EXIT)) {
            var state = portal.get().defaultBlockState();
            require(state.getCollisionShape(helper.getLevel(), helper.absolutePos(net.minecraft.core.BlockPos.ZERO)).isEmpty(), "portal blocks movement");
            require(state.rotate(net.minecraft.world.level.block.Rotation.CLOCKWISE_90).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_AXIS)
                    != state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_AXIS), "portal did not rotate with its structure");
        }
        var player = (net.minecraft.server.level.ServerPlayer) helper.makeMockServerPlayer(GameType.SURVIVAL);
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        var channel = new io.netty.channel.embedded.EmbeddedChannel(connection);
        new net.minecraft.server.network.ServerGamePacketListenerImpl(helper.getLevel().getServer(), connection, player,
                net.minecraft.server.network.CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet) { }
        };
        var run = UUID.randomUUID();
        player.getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
        var skills = player.getData(SkillsAttachments.PLAYER_SKILLS);
        skills.adminAddLevel(SkillId.STRENGTH, 1);
        long xp = com.revilo.levelup.api.LevelUpApi.getXp(player);
        Quiver.get(player).setArrows(player.getUUID(), List.of(new Quiver.Arrow(new ItemStack(Items.ARROW), 5)));
        Bailout.begin(player, run);
        Bailout.captureLoadout(player);
        require(Bailout.ready(player, run), "starting loadout was not saved");
        player.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
        player.getInventory().setItem(1, new ItemStack(Items.DIAMOND, 20));
        player.containerMenu.setCarried(new ItemStack(Items.DIAMOND, 7));
        player.getInventory().setSelectedSlot(2);
        skills.adminAddLevel(SkillId.STRENGTH, 2);
        com.revilo.levelup.api.LevelUpApi.setExperience(player, xp + 400, Identifier.parse("avarice:test"));
        Quiver.get(player).setArrows(player.getUUID(), List.of(new Quiver.Arrow(new ItemStack(Items.ARROW), 100)));
        Portals.answer(player, new com.revilodev.avarice.network.BailPayload(999, true));
        require(player.getInventory().getItem(1).getCount() == 20, "unsolicited bail reply removed items");
        Bailout.restore(player, run);
        require(player.getInventory().getItem(0).is(Items.IRON_SWORD), "bailing did not restore the starting weapon");
        require(player.getInventory().getItem(1).isEmpty(), "bailing kept dungeon loot");
        require(player.containerMenu.getCarried().isEmpty(), "bailing kept cursor loot");
        require(player.getInventory().getSelectedSlot() == 0, "bailing did not restore the selected loadout slot");
        require(com.revilo.levelup.api.LevelUpApi.getXp(player) == xp, "bailing retained run xp");
        require(skills.level(SkillId.STRENGTH) == 1, "bailing retained run skill gains");
        require(Quiver.get(player).arrows(player.getUUID()).getFirst().count() == 5, "bailing kept collected ammunition");
        require(!Bailout.ready(player, run), "bailout snapshot could be claimed twice");
        Bailout.begin(player, java.util.UUID.randomUUID());
        var beforeAbilities = player.getData(net.revilodev.aura.abilities.AbilitiesAttachments.PLAYER_ABILITIES).serializeNBT();
        skills.adminAddLevel(SkillId.STRENGTH, 4);
        player.getData(net.revilodev.aura.abilities.AbilitiesAttachments.PLAYER_ABILITIES).setRank(net.revilodev.aura.abilities.AbilityId.FIRE, 3);
        com.revilo.levelup.api.LevelUpApi.setExperience(player, xp + 900, Identifier.parse("avarice:test"));
        player.getInventory().setItem(1, new ItemStack(Items.DIAMOND, 3));
        Bailout.died(player);
        Bailout.completeDeath(player);
        require(com.revilo.levelup.api.LevelUpApi.getXp(player) == xp && skills.level(SkillId.STRENGTH) == 1, "death retained dungeon xp or purchased skills");
        require(beforeAbilities.equals(player.getData(net.revilodev.aura.abilities.AbilitiesAttachments.PLAYER_ABILITIES).serializeNBT()), "death retained dungeon ability purchases");
        require(player.getInventory().getItem(1).is(Items.DIAMOND), "progress rollback unexpectedly restored starting gear");
        var pouches = java.util.List.of(com.revilodev.avarice.registry.AvariceItems.POUCH, com.revilodev.avarice.registry.AvariceItems.POUCH_8,
                com.revilodev.avarice.registry.AvariceItems.POUCH_16, com.revilodev.avarice.registry.AvariceItems.POUCH_32);
        var packed = new java.util.ArrayList<ItemStack>();
        for (int i = 0; i < pouches.size(); i++) {
            var pouch = new ItemStack(pouches.get(i).get());
            com.revilodev.avarice.item.Pouch.setContents(pouch, java.util.List.of(new ItemStack(Items.COBBLESTONE, i + 3)));
            packed.add(pouch.copy());
            player.getInventory().setItem(9 + i, pouch);
        }
        LoadoutPresetRegistry.grant(player, LoadoutPresetRegistry.buildOption(LoadoutPresetRegistry.byId("knight").orElseThrow(), player.getRandom()));
        for (int i = 0; i < packed.size(); i++) require(ItemStack.matches(packed.get(i), player.getInventory().getItem(9 + i)), "loadout selection removed a pouch or changed its contents");
        var magnet = new ItemStack(com.revilodev.avarice.registry.AvariceItems.MANA_STEEL_MAGNET.get());
        require(!LoadoutPresetRegistry.extractionAllowed(magnet, 41) && LoadoutPresetRegistry.extracted(magnet, 41).isEmpty(), "magnet can be extracted");
        var filledPouch = new ItemStack(com.revilodev.avarice.registry.AvariceItems.POUCH.get());
        com.revilodev.avarice.item.Pouch.setContents(filledPouch, List.of(magnet, new ItemStack(Items.DIAMOND)));
        var extractedPouch = LoadoutPresetRegistry.extracted(filledPouch, 9);
        require(com.revilodev.avarice.item.Pouch.contentsCopy(extractedPouch).size() == 1 && com.revilodev.avarice.item.Pouch.contentsCopy(extractedPouch).getFirst().is(Items.DIAMOND), "pouch bypassed magnet extraction or lost ordinary loot");
        require(!RespawnLoadouts.select(player, 0), "unsolicited respawn selection granted gear");
        channel.finishAndReleaseAll();
    }
}
