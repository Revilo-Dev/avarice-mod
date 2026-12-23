package com.revilodev.avarice.dungeon;

import java.util.*;
import com.revilodev.avarice.combat.Quiver;
import com.revilodev.avarice.persistence.PlayerDataStore;
import net.minecraft.nbt.*;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.revilodev.aura.skills.SkillsAttachments;
import net.revilodev.aura.abilities.AbilitiesAttachments;

@net.neoforged.fml.common.EventBusSubscriber(modid = "avarice")
public final class Bailout {
    private static final String KEY = "avarice_bailout";
    private Bailout() { }
    public static void begin(ServerPlayer player, UUID run) {
        if (player.getPersistentData().getCompoundOrEmpty(KEY).getStringOr("run", "").equals(run.toString())) return;
        var tag = new CompoundTag();
        tag.putString("run", run.toString());
        tag.putLong("xp", com.revilo.levelup.api.LevelUpApi.getXp(player));
        tag.putInt("vanilla_xp", player.totalExperience);
        tag.putInt("vanilla_level", player.experienceLevel);
        tag.putFloat("vanilla_progress", player.experienceProgress);
        tag.put("skills", player.getData(SkillsAttachments.PLAYER_SKILLS).serializeNBT());
        tag.put("abilities", player.getData(AbilitiesAttachments.PLAYER_ABILITIES).serializeNBT());
        player.getPersistentData().put(KEY, tag);
    }
    public static void loadout(ServerPlayer player) {
        var run = DungeonRunManager.get(player.level().getServer()).findActiveRun(player.getUUID()).orElse(null);
        if (run == null) return;
        begin(player, run.runId());
        captureLoadout(player);
    }
    public static void captureLoadout(ServerPlayer player) {
        var tag = player.getPersistentData().getCompoundOrEmpty(KEY);
        if (!tag.contains("run") || tag.contains("items")) return;
        var ops = player.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        var items = new ArrayList<ItemStack>();
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) items.add(player.getInventory().getItem(slot).copy());
        tag.put("items", ItemStack.OPTIONAL_CODEC.listOf().encodeStart(ops, items).getOrThrow());
        tag.put("magnet", ItemStack.OPTIONAL_CODEC.encodeStart(ops, PlayerDataStore.get(player.level().getServer()).magnetSlot(player.getUUID())).getOrThrow());
        tag.put("arrows", Quiver.Arrow.CODEC.listOf().encodeStart(ops, Quiver.get(player).arrows(player.getUUID())).getOrThrow());
        tag.putInt("selected", player.getInventory().getSelectedSlot());
        player.getPersistentData().put(KEY, tag);
    }
    public static boolean ready(ServerPlayer player, UUID run) {
        var tag = player.getPersistentData().getCompoundOrEmpty(KEY);
        if (!tag.getStringOr("run", "").equals(run.toString()) || !tag.contains("items") || !tag.contains("magnet") || !tag.contains("arrows")) return false;
        var ops = player.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        return ItemStack.OPTIONAL_CODEC.listOf().parse(ops, tag.get("items")).result().filter(items -> items.size() == player.getInventory().getContainerSize()).isPresent()
                && ItemStack.OPTIONAL_CODEC.parse(ops, tag.get("magnet")).result().isPresent()
                && Quiver.Arrow.CODEC.listOf().parse(ops, tag.get("arrows")).result().isPresent();
    }
    public static void restore(ServerPlayer player, UUID run) {
        if (!ready(player, run)) throw new IllegalStateException("starting loadout snapshot is missing");
        var tag = player.getPersistentData().getCompoundOrEmpty(KEY);
        var ops = player.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        var items = ItemStack.OPTIONAL_CODEC.listOf().parse(ops, tag.get("items")).getOrThrow();
        var magnet = ItemStack.OPTIONAL_CODEC.parse(ops, tag.get("magnet")).getOrThrow();
        var arrows = Quiver.Arrow.CODEC.listOf().parse(ops, tag.get("arrows")).getOrThrow();
        player.closeContainer();
        com.revilodev.avarice.combat.DualWield.restore(player);
        player.getInventory().clearContent();
        for (int slot = 0; slot < Math.min(items.size(), player.getInventory().getContainerSize()); slot++) player.getInventory().setItem(slot, items.get(slot).copy());
        player.getInventory().setSelectedSlot(Math.clamp(tag.getIntOr("selected", 0), 0, 8));
        PlayerDataStore.get(player.level().getServer()).setMagnetSlot(player.getUUID(), magnet);
        Quiver.get(player).setArrows(player.getUUID(), arrows);
        restoreProgress(player, tag);
        if (!player.level().dimension().equals(com.revilodev.avarice.world.AvariceDimensions.DUNGEON)) PlayerDataStore.get(player.level().getServer()).setMagnetSlot(player.getUUID(), ItemStack.EMPTY);
        Quiver.sync(player);
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
        player.getPersistentData().remove(KEY);
    }
    private static void restoreProgress(ServerPlayer player, CompoundTag tag) {
        com.revilo.levelup.api.LevelUpApi.setExperience(player, tag.getLongOr("xp", 0), Identifier.parse("avarice:bail"));
        player.getData(SkillsAttachments.PLAYER_SKILLS).deserializeNBT(tag.getCompoundOrEmpty("skills"));
        player.getData(AbilitiesAttachments.PLAYER_ABILITIES).deserializeNBT(tag.getCompoundOrEmpty("abilities"));
        player.totalExperience = tag.getIntOr("vanilla_xp", 0);
        player.experienceLevel = tag.getIntOr("vanilla_level", 0);
        player.experienceProgress = tag.getFloatOr("vanilla_progress", 0);
        if (player.connection != null) {
            player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetExperiencePacket(player.experienceProgress, player.totalExperience, player.experienceLevel));
            net.revilodev.aura.skills.SkillsNetwork.syncTo(player);
            net.revilodev.aura.abilities.AbilitiesNetwork.syncTo(player);
        }
    }
    public static void died(ServerPlayer player) {
        var tag = player.getPersistentData().getCompoundOrEmpty(KEY);
        if (tag.contains("run")) { tag.putBoolean("death", true); player.getPersistentData().put(KEY, tag); }
    }
    @net.neoforged.bus.api.SubscribeEvent public static void clone(net.neoforged.neoforge.event.entity.player.PlayerEvent.Clone event) {
        var tag = event.getOriginal().getPersistentData().getCompoundOrEmpty(KEY);
        if (event.isWasDeath() && tag.getBooleanOr("death", false)) event.getEntity().getPersistentData().put(KEY, tag.copy());
    }
    @net.neoforged.bus.api.SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST) public static void respawn(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        completeDeath(player);
    }
    public static void completeDeath(ServerPlayer player) {
        var tag = player.getPersistentData().getCompoundOrEmpty(KEY);
        if (!tag.getBooleanOr("death", false)) return;
        restoreProgress(player, tag);
        player.getPersistentData().putBoolean("avarice_choose_loadout", true);
        player.getPersistentData().remove(KEY);
    }
}
