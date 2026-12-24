package com.revilodev.avarice.item;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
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
    public static Component feedback(ItemStack stack) {
        var filter = MagnetFilter.read(stack);
        String rarity = filter.minimum().name().toLowerCase(java.util.Locale.ROOT);
        return Component.literal(Character.toUpperCase(rarity.charAt(0)) + rarity.substring(1) + "+").withStyle(rarityColor(filter))
                .append(Component.literal(" | Junk: ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(filter.ignoreJunk() ? "Ignore" : "Collect").withStyle(ChatFormatting.RED));
    }
    @Override public net.minecraft.world.InteractionResult use(net.minecraft.world.level.Level level,
            net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand) {
        if (!level.isClientSide() && player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
            configure(player.getItemInHand(hand), player.isShiftKeyDown());
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
            serverPlayer.sendOverlayMessage(Component.literal("Magnet: ").withStyle(ChatFormatting.AQUA)
                    .append(feedback(player.getItemInHand(hand))));
        }
        return net.minecraft.world.InteractionResult.SUCCESS;
    }
    @Override public void appendHoverText(ItemStack stack, TooltipContext context,
            net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<net.minecraft.network.chat.Component> lines,
            net.minecraft.world.item.TooltipFlag flag) {
        var filter = MagnetFilter.read(stack);
        lines.accept(Component.literal("Automatic pickup").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD));
        lines.accept(Component.literal("  Range: ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(String.format(java.util.Locale.ROOT, "%.1f blocks", attractionRange(stack))).withStyle(ChatFormatting.WHITE)));
        lines.accept(Component.literal("  Pull strength: ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(String.format(java.util.Locale.ROOT, "%.3f", attractionForce(stack))).withStyle(ChatFormatting.WHITE)));
        lines.accept(Component.empty());
        lines.accept(Component.literal("Pickup filter").withStyle(ChatFormatting.GOLD));
        String rarity = filter.minimum().name().toLowerCase(java.util.Locale.ROOT);
        rarity = Character.toUpperCase(rarity.charAt(0)) + rarity.substring(1);
        lines.accept(Component.literal("  Rarity: ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(rarity + "+").withStyle(rarityColor(filter))));
        lines.accept(Component.literal("  Junk: ").withStyle(ChatFormatting.GRAY)
                .append(Component.literal(filter.ignoreJunk() ? "Ignore" : "Collect").withStyle(ChatFormatting.RED)));
        if (filter.minimum() != com.revilodev.avarice.loot.LootRarity.COMMON)
            lines.accept(Component.literal("  Lower rarities stay on the ground").withStyle(ChatFormatting.DARK_GRAY));
        lines.accept(Component.empty());
        lines.accept(Component.literal("Right-click").withStyle(ChatFormatting.YELLOW)
                .append(Component.literal("  Cycle rarity filter").withStyle(ChatFormatting.GRAY)));
        lines.accept(Component.literal("Shift + right-click").withStyle(ChatFormatting.YELLOW)
                .append(Component.literal("  Toggle junk pickup").withStyle(ChatFormatting.GRAY)));
    }

    private static ChatFormatting rarityColor(MagnetFilter filter) {
        return switch (filter.minimum()) {
            case COMMON -> ChatFormatting.WHITE;
            case UNCOMMON -> ChatFormatting.GREEN;
            case RARE -> ChatFormatting.BLUE;
            case EPIC -> ChatFormatting.LIGHT_PURPLE;
            case LEGENDARY -> ChatFormatting.GOLD;
        };
    }
}
