package com.revilodev.avarice.combat;

import com.mojang.serialization.JsonOps;
import com.revilodev.avarice.inventory.*;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;

import java.util.*;

public final class CombatChecks {
    private CombatChecks() {}

    private static void require(boolean value, String message) {
        if (!value) throw new IllegalStateException(message);
    }

    public static void check(GameTestHelper helper, ServerPlayer player) {
        var elite = (net.minecraft.world.entity.Mob) net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse("minecraft:zombie")).create(helper.getLevel(), net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
        Elites.apply(elite);
        Elites.apply(elite);
        require(Math.abs(elite.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE).getValue() - 1.15) < .001, "elite scale did not apply exactly once");
        require(elite.getCustomName().getString().startsWith("Elite ") && elite.isCustomNameVisible(), "elite name was missing");
        require(Elites.chance(2) == 1 && Elites.chance(-2) == 0, "elite chance was not bounded");
        UUID id = UUID.randomUUID();
        Quiver bank = new Quiver();
        bank.deposit(id, new ItemStack(Items.ARROW, 40));
        ItemStack poison = new ItemStack(Items.TIPPED_ARROW, 12);
        poison.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.POISON));
        ItemStack healing = new ItemStack(Items.TIPPED_ARROW, 7);
        healing.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.HEALING));
        bank.deposit(id, poison);
        bank.deposit(id, healing);
        require(bank.arrows(id).size() == 3, "special arrow variants merged");
        var selected = Quiver.select(bank.arrows(id), new ItemStack(Items.BOW));
        require(selected.is(Items.TIPPED_ARROW), "normal arrows selected before special");
        require(bank.spend(id, selected, 12), "failed to spend matching arrow variant");
        require(!bank.spend(id, selected, 1), "overspent exhausted arrow variant");
        require(
                Quiver.select(bank.arrows(id), new ItemStack(Items.CROSSBOW))
                        .is(Items.TIPPED_ARROW),
                "crossbow lost special arrows");
        var ops = helper.getLevel().registryAccess().createSerializationContext(JsonOps.INSTANCE);
        var saved = Quiver.CODEC.encodeStart(ops, bank).getOrThrow();
        Quiver restored = Quiver.CODEC.parse(ops, saved).getOrThrow();
        require(
                restored.arrows(id).size() == 2 && restored.arrows(id).get(0).count() == 40,
                "quiver failed persistence round trip");
        require(
                ItemStack.isSameItemSameComponents(
                        restored.arrows(id).get(1).item(), healing.copyWithCount(1)),
                "special arrow components lost");
        player.getInventory().clearContent();
        ItemStack physical = new ItemStack(Items.ARROW, 8);
        require(
                player.getInventory().add(physical) && physical.isEmpty(),
                "arrow pickup was not intercepted");
        require(
                player.getInventory().getNonEquipmentItems().stream().noneMatch(Quiver::isArrow),
                "physical arrows remained in inventory");
        var actual = Quiver.get(player);
        long before = actual.arrows(player.getUUID()).stream().mapToLong(Quiver.Arrow::count).sum();
        ItemStack ammo = player.getProjectile(new ItemStack(Items.BOW));
        require(Quiver.virtual(ammo), "bow could not see imaginary ammo");
        var shot = Probe.shot(new ItemStack(Items.BOW), ammo, player);
        require(
                shot.size() == 1 && !Quiver.virtual(shot.getFirst()),
                "shot retained synthetic data or failed");
        require(
                actual.arrows(player.getUUID()).stream().mapToLong(Quiver.Arrow::count).sum()
                        == before - 1,
                "shot did not consume exactly one arrow");
        ItemStack crossbow = new ItemStack(Items.CROSSBOW);
        Probe.shot(crossbow, player.getProjectile(crossbow), player);
        require(
                actual.arrows(player.getUUID()).stream().mapToLong(Quiver.Arrow::count).sum()
                        == before - 2,
                "crossbow charge did not consume exactly one arrow");
        require(
                AvariceInventorySlots.isUtility(new ItemStack(Items.GOLDEN_APPLE)),
                "golden apple rejected");
        for (String weaponId :
                List.of(
                        "arsenal:short_bow",
                        "arsenal:long_bow",
                        "arsenal:heavy_crossbow",
                        "arsenal:dual_crossbow",
                        "arsenal:scatter_crossbow")) {
            var entry =
                    net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(
                            Identifier.parse(weaponId));
            if (entry.isEmpty()) continue;
            var ranged = new ItemStack(entry.get());
            require(Ranged.weapon(ranged), "arsenal ranged weapon not detected " + weaponId);
            require(
                    !player.getProjectile(ranged).isEmpty(),
                    "arsenal ranged weapon cannot use quiver " + weaponId);
        }
        require(AvariceInventorySlots.isUtility(new ItemStack(Items.POTION)), "potion rejected");
        require(
                !SlotRules.accepts(5, new ItemStack(Items.COBBLESTONE)),
                "junk accepted by utility slot");
        require(
                !SlotRules.accepts(3, new ItemStack(Items.GOLDEN_APPLE)),
                "food accepted by weapon slot");
        var menu = new AvariceInventoryMenu(99, player.getInventory());
        menu.setCarried(new ItemStack(Items.IRON_SWORD));
        menu.clicked(31 + AvariceInventoryMenu.PRIMARY_SLOT, 0, ContainerInput.PICKUP, player);
        require(player.getInventory().getItem(3).is(Items.IRON_SWORD), "weapon placement failed");
        player.getInventory().clearContent();
        require(
                player.getInventory().add(new ItemStack(Items.COBBLESTONE)),
                "normal pickup failed");
        for (int slot = 3; slot <= 5; slot++)
            require(
                    player.getInventory().getItem(slot).isEmpty(),
                    "automatic pickup filled equipment slot");
        com.revilodev.avarice.inventory.SlotChecks.check(player);
        var stats = BuildStats.read(player, RangedBalance.current());
        require(
                stats.summary().size() == 4
                        && stats.rows().stream().anyMatch(row -> row.label().equals("Health")),
                "build stat panel missing required rows");
        var tick =
                new net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Tick(
                        player, new ItemStack(Items.BOW), 100);
        Ranged.draw(tick);
        require(tick.getDuration() == 98, "draw speed was not tripled");
        com.revilodev.avarice.Avarice.LOGGER.info(
                "combat checks passed quiver variants persistence real bow and crossbow consumption"
                        + " slot filters and stat aggregation");
    }

    private static final class Probe extends BowItem {
        private Probe() {
            super(
                    new Item.Properties()
                            .setId(
                                    ResourceKey.create(
                                            Registries.ITEM,
                                            Identifier.parse("avarice:shot_probe"))));
        }

        static List<ItemStack> shot(ItemStack weapon, ItemStack ammo, ServerPlayer player) {
            return draw(weapon, ammo, player);
        }
    }
}
