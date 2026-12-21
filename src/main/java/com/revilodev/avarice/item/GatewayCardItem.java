package com.revilodev.avarice.item;

import com.revilodev.avarice.card.GatewayCardData;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

public final class GatewayCardItem extends Item {
    public GatewayCardItem(Properties properties) { super(properties); }

    @Override public net.minecraft.world.InteractionResult use(net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player player, net.minecraft.world.InteractionHand hand) {
        if (!level.dimension().equals(com.revilodev.avarice.world.AvariceDimensions.DUNGEON)) return net.minecraft.world.InteractionResult.PASS;
        if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
            if (!com.revilodev.avarice.dungeon.DungeonRunManager.get(serverPlayer.level().getServer()).consumeCard(serverPlayer, GatewayCardData.dungeonCard(player.getItemInHand(hand)))) return net.minecraft.world.InteractionResult.FAIL;
            if (!player.getAbilities().instabuild) player.getItemInHand(hand).shrink(1);
        }
        return net.minecraft.world.InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        var card = GatewayCardData.dungeonCard(stack);
        lines.accept(Component.literal(card.rarity() + " " + card.effectText(card.positive())));
        lines.accept(Component.literal(card.negative() == null ? "No drawback" : card.effectText(card.negative())));
        lines.accept(Component.literal("Use in the dungeon to add to the shared hand"));
    }
}
