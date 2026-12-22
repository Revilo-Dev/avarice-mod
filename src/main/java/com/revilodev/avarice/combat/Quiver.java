package com.revilodev.avarice.combat;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.revilodev.avarice.network.QuiverPayload;

import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.saveddata.*;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.util.*;

public final class Quiver extends SavedData {
    public record Arrow(ItemStack item, long count) {
        public static final Codec<Arrow> CODEC =
                RecordCodecBuilder.create(
                        i ->
                                i.group(
                                                ItemStack.CODEC
                                                        .fieldOf("item")
                                                        .forGetter(Arrow::item),
                                                Codec.LONG.fieldOf("count").forGetter(Arrow::count))
                                        .apply(i, Arrow::new));

        public Arrow {
            if (item.isEmpty() || count < 1)
                throw new IllegalArgumentException("invalid quiver entry");
            item = clean(item);
        }

        @Override
        public ItemStack item() {
            return item.copy();
        }
    }

    public record Bank(UUID player, List<Arrow> arrows) {
        static final Codec<Bank> CODEC =
                RecordCodecBuilder.create(
                        i ->
                                i.group(
                                                Codec.STRING
                                                        .xmap(UUID::fromString, UUID::toString)
                                                        .fieldOf("player")
                                                        .forGetter(Bank::player),
                                                Arrow.CODEC
                                                        .listOf()
                                                        .fieldOf("arrows")
                                                        .forGetter(Bank::arrows))
                                        .apply(i, Bank::new));

        public Bank {
            arrows = List.copyOf(arrows);
        }
    }

    public static final Codec<Quiver> CODEC =
            RecordCodecBuilder.create(
                    i ->
                            i.group(
                                            Bank.CODEC
                                                    .listOf()
                                                    .fieldOf("banks")
                                                    .forGetter(
                                                            (Quiver q) ->
                                                                    q.banks.entrySet().stream()
                                                                            .map(
                                                                                    e ->
                                                                                            new Bank(
                                                                                                    e
                                                                                                            .getKey(),
                                                                                                    e
                                                                                                            .getValue()))
                                                                            .toList()))
                                    .apply(i, Quiver::new));
    public static final SavedDataType<Quiver> TYPE =
            new SavedDataType<>(Identifier.parse("avarice:quivers"), Quiver::new, CODEC);
    private final Map<UUID, List<Arrow>> banks = new HashMap<>();

    public Quiver() {}

    private Quiver(List<Bank> data) {
        for (Bank bank : data) {
            if (banks.put(bank.player(), bank.arrows()) != null)
                throw new IllegalArgumentException("duplicate quiver");
        }
    }

    public static Quiver get(ServerPlayer player) {
        return player.level().getServer().getDataStorage().computeIfAbsent(TYPE);
    }

    public List<Arrow> arrows(UUID player) {
        return banks.getOrDefault(player, List.of());
    }
    public void setArrows(UUID player, List<Arrow> arrows) {
        banks.put(player, List.copyOf(arrows));
        setDirty();
    }

    public static boolean isArrow(ItemStack stack) {
        return !stack.isEmpty()
                && (stack.getItem() instanceof ArrowItem || stack.is(ItemTags.ARROWS));
    }

    public static ItemStack clean(ItemStack stack) {
        ItemStack copy = stack.copyWithCount(1);
        CustomData.update(
                DataComponents.CUSTOM_DATA, copy, tag -> tag.remove("avarice_quiver_virtual"));
        if (copy.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).isEmpty())
            copy.remove(DataComponents.CUSTOM_DATA);
        return copy;
    }

    public static boolean virtual(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .copyTag()
                .getBooleanOr("avarice_quiver_virtual", false);
    }

    public int deposit(UUID player, ItemStack stack) {
        if (!isArrow(stack)) return 0;
        List<Arrow> arrows = new ArrayList<>(arrows(player));
        ItemStack item = clean(stack);
        for (int index = 0; index < arrows.size(); index++) {
            Arrow old = arrows.get(index);
            if (!ItemStack.isSameItemSameComponents(item, old.item())) continue;
            int accepted = (int) Math.min(stack.getCount(), Long.MAX_VALUE - old.count());
            if (accepted > 0) {
                arrows.set(index, new Arrow(item, old.count() + accepted));
                banks.put(player, List.copyOf(arrows));
                setDirty();
            }
            return accepted;
        }
        if (arrows.size() >= 256) return 0;
        arrows.add(new Arrow(item, stack.getCount()));
        banks.put(player, List.copyOf(arrows));
        setDirty();
        return stack.getCount();
    }

    public boolean spend(UUID player, ItemStack item, int amount) {
        if (amount < 0) return false;
        List<Arrow> arrows = new ArrayList<>(arrows(player));
        for (int i = 0; i < arrows.size(); i++) {
            Arrow old = arrows.get(i);
            if (!ItemStack.isSameItemSameComponents(old.item(), clean(item))) continue;
            if (old.count() < amount) return false;
            if (old.count() == amount) arrows.remove(i);
            else arrows.set(i, new Arrow(old.item(), old.count() - amount));
            banks.put(player, List.copyOf(arrows));
            setDirty();
            return true;
        }
        return amount == 0;
    }

    public static ItemStack select(List<Arrow> arrows, ItemStack weapon) {
        if (!(weapon.getItem() instanceof ProjectileWeaponItem ranged)) return ItemStack.EMPTY;
        return arrows.stream()
                .filter(a -> ranged.getAllSupportedProjectiles().test(a.item()))
                .sorted(Comparator.comparing(a -> a.item().is(Items.ARROW)))
                .findFirst()
                .map(
                        a -> {
                            ItemStack item = a.item().copyWithCount((int) Math.min(99, a.count()));
                            CustomData.update(
                                    DataComponents.CUSTOM_DATA,
                                    item,
                                    tag -> tag.putBoolean("avarice_quiver_virtual", true));
                            return item;
                        })
                .orElse(ItemStack.EMPTY);
    }

    public static int collect(ServerPlayer player, ItemStack stack) {
        int accepted = get(player).deposit(player.getUUID(), stack);
        if (accepted > 0) {
            stack.shrink(accepted);
            sync(player);
        }
        return accepted;
    }

    public static ItemStack use(
            ItemStack weapon, ItemStack ammo, LivingEntity entity, boolean extra) {
        if (!(entity instanceof ServerPlayer player) || !virtual(ammo)) return ItemStack.EMPTY;
        int amount =
                extra
                                || player.hasInfiniteMaterials()
                                || ammo.getItem() instanceof ArrowItem arrow
                                        && arrow.isInfinite(ammo, weapon, player)
                        ? 0
                        : net.minecraft.world.item.enchantment.EnchantmentHelper.processAmmoUse(
                                player.level(), weapon, ammo, 1);
        if (!get(player).spend(player.getUUID(), ammo, amount)) return ItemStack.EMPTY;
        ItemStack result = clean(ammo);
        if (amount == 0) result.set(DataComponents.INTANGIBLE_PROJECTILE, Unit.INSTANCE);
        else sync(player);
        return result;
    }

    public static void sync(ServerPlayer player) {
        if (player.connection != null
                && NetworkRegistry.hasChannel(player.connection, QuiverPayload.TYPE.id()))
            PacketDistributor.sendToPlayer(
                    player,
                    new QuiverPayload(
                            get(player).arrows(player.getUUID()), RangedBalance.current()));
    }
}
