package com.revilodev.avarice.combat;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ChargedProjectiles;

public final class DualChecks {
    private DualChecks() { }
    private static void require(boolean value, String message) { if (!value) throw new IllegalStateException(message); }
    public static void check(GameTestHelper helper) {
        var player = (ServerPlayer)helper.makeMockServerPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var level = helper.getLevel();
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        var channel = new io.netty.channel.embedded.EmbeddedChannel(connection);
        new net.minecraft.server.network.ServerGamePacketListenerImpl(level.getServer(), connection, player,
                net.minecraft.server.network.CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet) { }
        };
        var position = helper.absolutePos(net.minecraft.core.BlockPos.ZERO).offset(1, 1, 1);
        player.setPos(position.getX() + .5, position.getY(), position.getZ() + .5);
        try {
            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(net.minecraft.resources.Identifier.parse("arsenal:dual_crossbow")).orElseThrow();
            var weapon = new ItemStack(item);
            var crossbow = (CrossbowItem)item;
            var shield = new ItemStack(Items.SHIELD);
            shield.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Saved shield"));
            player.getInventory().setSelectedSlot(3);
            player.getInventory().setItem(3, weapon);
            player.setItemSlot(EquipmentSlot.OFFHAND, shield);
            weapon.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.ofNonEmpty(List.of(new ItemStack(Items.ARROW))));
            DualWield.update(player);
            require(DualWield.copy(player.getOffhandItem()) && player.getOffhandItem().is(item), "dual crossbow did not appear in both hands");
            require(!CrossbowItem.isCharged(player.getOffhandItem()), "main hand ammunition was duplicated into the offhand");
            weapon.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.EMPTY);
            Quiver.get(player).setArrows(player.getUUID(), List.of(new Quiver.Arrow(new ItemStack(Items.ARROW), 20)));
            require(crossbow.releaseUsing(weapon, level, player, 0), "paired crossbow failed to load");
            require(CrossbowItem.isCharged(weapon) && CrossbowItem.isCharged(player.getOffhandItem()), "both crossbows did not load");
            require(Quiver.get(player).arrows(player.getUUID()).getFirst().count() == 18, "paired loading did not consume two quiver arrows");
            DualWield.update(player);
            require(CrossbowItem.isCharged(player.getOffhandItem()), "tick synchronization lost the offhand charge");
            player.getInventory().setItem(3, new ItemStack(Items.IRON_SWORD));
            DualWield.update(player);
            require(ItemStack.matches(shield, player.getOffhandItem()), "crossbow did not restore the original offhand");
            player.getInventory().setItem(3, weapon);
            DualWield.update(player);
            require(CrossbowItem.isCharged(player.getOffhandItem()), "weapon swap lost paid offhand ammunition");
            crossbow.use(level, player, InteractionHand.MAIN_HAND);
            require(!CrossbowItem.isCharged(weapon) && !CrossbowItem.isCharged(player.getOffhandItem()), "paired firing left a crossbow loaded");
            require(Quiver.get(player).arrows(player.getUUID()).getFirst().count() == 18, "firing charged crossbows charged ammo twice");
            long shots = level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(net.minecraft.world.entity.projectile.arrow.AbstractArrow.class), arrow -> arrow.getOwner() == player).size();
            require(shots == 2, "paired firing launched " + shots + " arrows instead of two");
            Quiver.get(player).setArrows(player.getUUID(), List.of(new Quiver.Arrow(new ItemStack(Items.ARROW), 1)));
            require(crossbow.releaseUsing(weapon, level, player, 0), "one remaining arrow could not load");
            DualWield.update(player);
            require(CrossbowItem.isCharged(weapon) && !CrossbowItem.isCharged(player.getOffhandItem()), "one arrow loaded two crossbows");
            player.getInventory().setItem(9, player.getOffhandItem().copy());
            DualWield.update(player);
            require(player.getInventory().getItem(9).isEmpty(), "crossbow copy became loot");
        } finally {
            DualWield.restore(player);
            channel.finishAndReleaseAll();
        }
        helper.succeed();
    }
}
