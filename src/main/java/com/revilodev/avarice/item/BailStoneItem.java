package com.revilodev.avarice.item;

import com.revilodev.avarice.dungeon.DungeonRunManager;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

public final class BailStoneItem extends Item {
    public BailStoneItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide() && player.level().getServer() != null
                && player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
            DungeonRunManager.get(player.level().getServer()).exitDungeon(serverPlayer);
        }
        return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
    }
}
