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

    public static ItemStack roll(ServerPlayer player) {
        int floor = com.revilodev.avarice.dungeon.DungeonRunManager.get(player.level().getServer())
                .findActiveRun(player.getUUID()).map(com.revilodev.avarice.dungeon.DungeonRun::currentFloor).orElse(1);
        var progress = KnowledgeData.get(player).progress(player);
        var available = Knowledge.get(player.level().getServer()).entries().stream()
                .filter(entry -> entry.dungeonFloor() > 0 && entry.dungeonFloor() <= floor && !entry.researchable())
                .filter(entry -> entry.category() != Knowledge.Category.PROGRESSION
                        || KnowledgeData.canUnlock(progress, entry)
                        && KnowledgeData.canUnlock(progress, Knowledge.get(player.level().getServer()).find(entry.teaches())))
                .toList();
        if (available.isEmpty()) return new ItemStack(AvariceItems.KNOWLEDGE_BOOK.get());
        var entry = available.get(player.getRandom().nextInt(available.size()));
        if (progress.unlocked().contains(entry.id())) {
            var book = new ItemStack(AvariceItems.KNOWLEDGE_BOOK.get());
            book.set(AvariceDataComponents.KNOWLEDGE_ID.get(), Knowledge.POINT);
            book.set(DataComponents.CUSTOM_NAME, Component.literal("Knowledge Point: " + entry.title()));
            return book;
        }
        return create(entry);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.SUCCESS;
        if (!level.dimension().equals(AvariceDimensions.ABYSS)) {
            serverPlayer.sendSystemMessage(Component.literal("Return to The Abyss to redeem knowledge."));
            return InteractionResult.FAIL;
        }
        serverPlayer.sendSystemMessage(Component.literal("Bring this book to the Archive Keeper to claim its knowledge"));
        return InteractionResult.SUCCESS;
    }
}
