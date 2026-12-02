package com.revilodev.avarice.knowledge;

import com.revilodev.avarice.registry.AvariceDataComponents;
import com.revilodev.avarice.registry.AvariceItems;
import com.revilodev.avarice.world.AvariceDimensions;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class KnowledgeBook extends Item {
    public KnowledgeBook(Properties properties) { super(properties); }

    public static ItemStack create(Knowledge.Entry entry) {
        var book = new ItemStack(AvariceItems.KNOWLEDGE_BOOK.get());
        book.set(AvariceDataComponents.KNOWLEDGE_ID.get(), entry.id());
        book.set(DataComponents.CUSTOM_NAME, Component.literal(entry.title()));
        return book;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;
        if (!level.dimension().equals(AvariceDimensions.ABYSS)) {
            serverPlayer.sendSystemMessage(Component.literal("Return to The Abyss to redeem knowledge."));
            return InteractionResult.FAIL;
        }
        ItemStack book = player.getItemInHand(hand);
        String id = book.getOrDefault(AvariceDataComponents.KNOWLEDGE_ID.get(), Knowledge.POINT);
        var entry = Knowledge.get(serverPlayer.level().getServer()).find(id);
        var data = KnowledgeData.get(serverPlayer);
        int points = data.progress(serverPlayer).points();
        if (!data.redeem(serverPlayer, id, entry)) {
            serverPlayer.sendSystemMessage(Component.literal("This knowledge cannot be redeemed yet."));
            return InteractionResult.FAIL;
        }
        book.shrink(1);
        serverPlayer.sendSystemMessage(Component.literal(data.progress(serverPlayer).points() > points
                ? "+1 knowledge point" : "Knowledge unlocked: " + entry.title()));
        return InteractionResult.SUCCESS;
    }
}
