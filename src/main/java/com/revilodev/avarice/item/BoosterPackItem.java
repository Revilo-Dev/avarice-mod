package com.revilodev.avarice.item;

import com.revilodev.avarice.card.BoosterRarity;
import com.revilodev.avarice.card.GatewayCardData;
import com.revilodev.avarice.registry.AvariceItems;
import java.util.function.Consumer;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

public final class BoosterPackItem extends Item {
    private static final DustParticleOptions GOLD_DUST = new DustParticleOptions(0xF6C64A, 1.0F);
    private final BoosterRarity rarity;

    public BoosterPackItem(BoosterRarity rarity, Properties properties) {
        super(properties);
        this.rarity = rarity;
    }

    public BoosterRarity rarity() { return rarity; }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
        lines.accept(Component.literal(rarity.name().toLowerCase(java.util.Locale.ROOT) + " gateway card"));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack pack = player.getItemInHand(hand);
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            if (level.dimension().equals(com.revilodev.avarice.world.AvariceDimensions.DUNGEON)) {
                if (!com.revilodev.avarice.dungeon.DungeonRunManager.get(serverPlayer.level().getServer()).consumeCards(serverPlayer, rarity, 3)) return InteractionResult.FAIL;
                if (!serverPlayer.getAbilities().instabuild) pack.shrink(1);
                return InteractionResult.SUCCESS_SERVER;
            }
            RandomSource random = serverPlayer.getRandom();
            ItemStack card = GatewayCardData.createFromBooster(AvariceItems.GATEWAY_CARD.get(), rarity, Math.max(1, serverPlayer.experienceLevel), random);
            serverPlayer.drop(card, false, net.minecraft.util.Prediction.SERVER_ONLY);
            level.playSound(null, serverPlayer.getX(), serverPlayer.getY(), serverPlayer.getZ(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.45F, 1.2F + random.nextFloat() * 0.25F);
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(GOLD_DUST, serverPlayer.getX(), serverPlayer.getY() + 1.0D, serverPlayer.getZ(), 18, 0.35D, 0.45D, 0.35D, 0.03D);
            }
            if (!serverPlayer.getAbilities().instabuild) pack.shrink(1);
            serverPlayer.awardStat(Stats.ITEM_USED.get(this));
        }
        return level.isClientSide() ? InteractionResult.SUCCESS : InteractionResult.SUCCESS_SERVER;
    }
}
