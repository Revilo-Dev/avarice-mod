package com.revilodev.avarice.item;

import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.component.BlockTransformer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockTransformers;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.component.Tool;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

public final class PaxelItem extends TierItem {
    private static final List<ResourceKey<BlockTransformer>> TRANSFORMERS = List.of(
            BlockTransformers.AXE,
            BlockTransformers.SHOVEL,
            BlockTransformers.HOE
    );

    private final PaxelTier tier;

    public PaxelItem(
            Properties properties,
            PaxelTier tier,
            float attackDamage,
            float attackSpeed,
            List<String> stats
    ) {
        super(createProperties(properties, tier, attackDamage, attackSpeed), stats);
        this.tier = tier;
    }

    public PaxelTier tier() {
        return tier;
    }

    @Override public boolean mineBlock(ItemStack stack, net.minecraft.world.level.Level level,
            net.minecraft.world.level.block.state.BlockState state, net.minecraft.core.BlockPos pos, LivingEntity owner) {
        if (!(owner instanceof net.minecraft.server.level.ServerPlayer player)
                || stack != player.getInventory().getItem(com.revilodev.avarice.inventory.AvariceInventoryMenu.PAXEL_SLOT)
                || stack == player.getMainHandItem()) return super.mineBlock(stack, level, state, pos, owner);
        var tool = stack.get(DataComponents.TOOL);
        if (tool == null) return false;
        if (state.getDestroySpeed(level, pos) != 0 && tool.damagePerBlock() > 0) {
            stack.hurtAndBreak(tool.damagePerBlock(), player.level(), player,
                    broken -> player.getInventory().setItem(com.revilodev.avarice.inventory.AvariceInventoryMenu.PAXEL_SLOT, ItemStack.EMPTY));
            player.getInventory().setChanged();
        }
        return true;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (playerHasBlockingItemUseIntent(context)) {
            return InteractionResult.PASS;
        }

        for (ResourceKey<BlockTransformer> key : TRANSFORMERS) {
            Holder<BlockTransformer> transformer = context.getLevel().registryAccess().lookupOrThrow(Registries.BLOCK_TRANSFORMER).get(key).orElse(null);
            if (transformer == null) {
                continue;
            }

            InteractionResult result = transformer.value().transformBlock(context, transformer);
            if (result != InteractionResult.PASS) {
                return result;
            }
        }

        return InteractionResult.PASS;
    }

    @Override
    public void postHurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        stack.hurtAndBreak(2, attacker, EquipmentSlot.MAINHAND);
    }

    private static Item.Properties createProperties(
            Properties properties,
            PaxelTier tier,
            float attackDamage,
            float attackSpeed
    ) {
        var blockLookup = BuiltInRegistries.acquireBootstrapRegistrationLookup(BuiltInRegistries.BLOCK);
        ItemAttributeModifiers attributes = ItemAttributeModifiers.builder()
                .add(
                        Attributes.ATTACK_DAMAGE,
                        new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, attackDamage + tier.attackDamageBonus(), AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND
                )
                .add(
                        Attributes.ATTACK_SPEED,
                        new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, attackSpeed, AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND
                )
                .build();

        return properties
                .stacksTo(1)
                .durability(tier.durability())
                .enchantable(tier.enchantmentValue())
                .repairable(tier.repairItems())
                .attributes(attributes)
                .component(
                        DataComponents.TOOL,
                        new Tool(
                                List.of(
                                        Tool.Rule.deniesDrops(blockLookup.getOrThrow(tier.incorrectBlocksForDrops())),
                                        Tool.Rule.minesAndDrops(blockLookup.getOrThrow(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE), tier.speed()),
                                        Tool.Rule.minesAndDrops(blockLookup.getOrThrow(net.minecraft.tags.BlockTags.MINEABLE_WITH_AXE), tier.speed()),
                                        Tool.Rule.minesAndDrops(blockLookup.getOrThrow(net.minecraft.tags.BlockTags.MINEABLE_WITH_SHOVEL), tier.speed()),
                                        Tool.Rule.minesAndDrops(blockLookup.getOrThrow(net.minecraft.tags.BlockTags.MINEABLE_WITH_HOE), tier.speed())
                                ),
                                1.0F,
                                1,
                                true
                        )
                );
    }

    private static boolean playerHasBlockingItemUseIntent(UseOnContext context) {
        Player player = context.getPlayer();
        return player != null
                && context.getHand() == InteractionHand.MAIN_HAND
                && player.getOffhandItem().has(DataComponents.BLOCKS_ATTACKS)
                && !player.isSecondaryUseActive();
    }
}
