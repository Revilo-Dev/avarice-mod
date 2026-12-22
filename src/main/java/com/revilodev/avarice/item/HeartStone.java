package com.revilodev.avarice.item;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

public final class HeartStone extends Item {
    public static final float HEALING = 8;
    public HeartStone(Properties properties) { super(properties); }
    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!player.isAlive() || player.getHealth() >= player.getMaxHealth()) return InteractionResult.FAIL;
        if (!level.isClientSide()) {
            player.heal(HEALING);
            if (!player.getAbilities().instabuild) player.getItemInHand(hand).shrink(1);
            level.playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.PLAYERS, 1, 1.2F);
        }
        return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
    }
}
