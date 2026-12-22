package com.revilodev.avarice.item;

import java.util.List;
import net.minecraft.world.item.ItemStack;

public final class MagnetItem extends TierItem {
    private final int rangeBonus;
    private final int pullSpeed;

    public MagnetItem(Properties properties, List<String> stats, int rangeBonus, int pullSpeed) {
        super(properties, stats);
        this.rangeBonus = rangeBonus;
        this.pullSpeed = pullSpeed;
    }

    public int rangeBonus(ItemStack stack) {
        return rangeBonus;
    }

    public int pullSpeed(ItemStack stack) {
        return pullSpeed;
    }

    public double attractionRange(ItemStack stack) {
        return (3.0D + rangeBonus(stack)) * (1 + net.revilodev.runic.stat.RuneStats.get(stack).get(net.revilodev.runic.stat.RuneStatType.MAGNET_RANGE) / 100D);
    }

    public double attractionForce(ItemStack stack) {
        return (0.025D + pullSpeed(stack) * 0.03D) * (1 + net.revilodev.runic.stat.RuneStats.get(stack).get(net.revilodev.runic.stat.RuneStatType.MAGNET_PULL_SPEED) / 100D);
    }
    public static void configure(ItemStack stack, boolean junk) {
        var filter = MagnetFilter.read(stack);
        (junk ? filter.toggleJunk() : filter.next()).write(stack);
    }
    @Override public net.minecraft.world.InteractionResult use(net.minecraft.world.level.Level level,
            net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand) {
        if (!level.isClientSide() && player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
            configure(player.getItemInHand(hand), player.isShiftKeyDown());
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
            serverPlayer.sendOverlayMessage(net.minecraft.network.chat.Component.literal(MagnetFilter.read(player.getItemInHand(hand)).summary()));
        }
        return net.minecraft.world.InteractionResult.SUCCESS;
    }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context,
            net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<net.minecraft.network.chat.Component> lines,
            net.minecraft.world.item.TooltipFlag flag) {
        super.appendHoverText(stack, context, display, lines, flag);
        lines.accept(net.minecraft.network.chat.Component.literal(MagnetFilter.read(stack).summary()));
        lines.accept(net.minecraft.network.chat.Component.literal("Right-click: cycle minimum rarity"));
        lines.accept(net.minecraft.network.chat.Component.literal("Shift + right-click: toggle ignore junk"));
        lines.accept(net.minecraft.network.chat.Component.literal("Equip and enable to automatically collect matching items"));
    }
}
