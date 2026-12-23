package com.revilodev.avarice.dungeon;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

public final class SummonMenu extends AbstractContainerMenu {
    public record Ally(UUID id, String name) { }
    public final List<Ally> allies;
    public final long wallet, cost;
    private final ServerPlayer owner;
    private final BlockPos pos;
    public SummonMenu(int id, Inventory inventory, RegistryFriendlyByteBuf data) {
        super(com.revilodev.avarice.registry.AvariceMenus.SUMMON.get(), id);
        owner = null; pos = data.readBlockPos(); wallet = data.readVarLong(); cost = data.readVarLong();
        int count = data.readVarInt();
        if (count < 0 || count > 64) throw new IllegalArgumentException("invalid summon count");
        var entries = new ArrayList<Ally>();
        for (int i = 0; i < count; i++) entries.add(new Ally(UUID.fromString(data.readUtf(36)), data.readUtf(128)));
        allies = List.copyOf(entries);
    }
    private SummonMenu(int id, ServerPlayer player, BlockPos pos) {
        super(com.revilodev.avarice.registry.AvariceMenus.SUMMON.get(), id);
        owner = player; this.pos = pos;
        wallet = com.revilodev.avarice.currency.Coins.balance(player); cost = Summons.COST;
        allies = Summons.get(player.level().getServer()).allies(player).stream().map(ally -> new Ally(ally.getUUID(), ally.getName().getString())).toList();
    }
    @Override public boolean stillValid(Player player) { return owner == null || owner == player && Summons.get(owner.level().getServer()).available(owner, pos); }
    @Override public boolean clickMenuButton(Player player, int button) {
        if (owner == null || !stillValid(player) || button < 0 || button >= allies.size()) return false;
        boolean success = Summons.get(owner.level().getServer()).summon(owner, allies.get(button).id(), pos);
        owner.sendOverlayMessage(Component.literal(success ? "Ally summoned" : "Cannot summon: check coins and ally availability"));
        if (success) owner.closeContainer();
        return success;
    }
    @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
    public record Provider(BlockPos pos) implements net.minecraft.world.MenuProvider, net.neoforged.neoforge.common.extensions.IMenuProviderExtension {
        @Override public Component getDisplayName() { return Component.literal("Summoning Altar"); }
        @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) { return new SummonMenu(id, (ServerPlayer)player, pos); }
        @Override public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf data) {
            var summon = (SummonMenu)menu;
            data.writeBlockPos(pos); data.writeVarLong(summon.wallet); data.writeVarLong(summon.cost); data.writeVarInt(summon.allies.size());
            for (var ally : summon.allies) { data.writeUtf(ally.id().toString(), 36); data.writeUtf(ally.name(), 128); }
        }
    }
}
