package com.revilodev.avarice.workshop;

import com.revilodev.avarice.registry.*;
import com.revilodev.avarice.stash.Stash;
import java.util.*;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.*;
import net.revilodev.runic.stat.*;

public final class StationChecks {
    private StationChecks() { }
    private static void require(boolean value, String message) { if (!value) throw new IllegalStateException(message); }
    private static boolean click(StationMenu menu, net.minecraft.server.level.ServerPlayer player, int button) { return menu.clickMenuButton(player, menu.command(button)); }
    private static StationMenu select(net.minecraft.server.level.ServerPlayer player, net.minecraft.core.BlockPos pos, int kind, Item item) {
        StationMenu.open(player, pos, kind, -1, -1);
        var menu = (StationMenu)player.containerMenu;
        int target = -1;
        for (int i = 0; i < menu.targets.size(); i++) if (menu.targets.get(i).item().is(item)) target = i;
        require(target >= 0, "equipped item not offered by station");
        require(click(menu, player, 100 + target), "equipment selection failed");
        menu = (StationMenu)player.containerMenu;
        require(!menu.choices.isEmpty(), "station has no upgrade choices");
        require(click(menu, player, 2000), "upgrade selection failed");
        return (StationMenu)player.containerMenu;
    }
    public static void check(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = (net.minecraft.server.level.ServerPlayer)helper.makeMockServerPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        var channel = new io.netty.channel.embedded.EmbeddedChannel(connection);
        new net.minecraft.server.network.ServerGamePacketListenerImpl(level.getServer(), connection, player,
                net.minecraft.server.network.CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
            @Override public void send(net.minecraft.network.protocol.Packet<?> packet) { }
        };
        com.revilodev.avarice.currency.Coins.set(player, 100000000);
        var pos = helper.absolutePos(net.minecraft.core.BlockPos.ZERO).offset(1, 1, 1);
        player.setPos(pos.getX() + 1, pos.getY(), pos.getZ() + 1);
        try {
            var sword = new ItemStack(AvariceItems.MANA_STEEL_SWORD.get());
            RuneStats.set(sword, RuneStats.single(RuneStatType.ATTACK_DAMAGE, 3));
            sword.set(net.revilodev.runic.registry.ModDataComponents.RUNE_SLOTS_CAPACITY.get(), 20);
            player.getInventory().setItem(3, sword);
            level.setBlock(pos, AvariceBlocks.STATIONS.get("upgrade_station").get().defaultBlockState(), 3);
            var menu = select(player, pos, 2, sword.getItem());
            var originalMenu = player.containerMenu;
            int originalId = menu.containerId;
            require(menu == originalMenu, "selection replaced the station menu");
            require(!menu.after.isEmpty() && menu.after.is(AvariceItems.ELIXRITE_SWORD.get()), "wrong next tier preview");
            var wire = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), level.registryAccess());
            try {
                var snapshot = menu.snapshot();
                com.revilodev.avarice.network.StationUpdate.CODEC.encode(wire, snapshot);
                var restored = com.revilodev.avarice.network.StationUpdate.CODEC.decode(wire);
                require(restored.revision() == snapshot.revision() && restored.menuId() == menu.containerId, "station snapshot lost its revision");
                require(ItemStack.matches(restored.before(), menu.before) && ItemStack.matches(restored.after(), menu.after), "station snapshot lost equipment components");
            } finally { wire.release(); }
            var stash = Stash.get(player);
            stash.deposit(player, new ItemStack(AvariceItems.ELIXRITE_INGOT.get(), 300));
            player.getInventory().setItem(9, new ItemStack(AvariceItems.ELIXRITE_INGOT.get(), 99));
            stash.deposit(player, Crafting.item("avarice:spectral_dust").copyWithCount(64));
            stash.deposit(player, Crafting.item("avarice:dark_essence").copyWithCount(32));
            require(!click(menu, player, 1), "upgrade accepted incomplete payment");
            require(Supplies.count(player, new ItemStack(AvariceItems.ELIXRITE_INGOT.get())) == 399, "rejected upgrade consumed materials");
            var namedMaterial = new ItemStack(AvariceItems.ELIXRITE_INGOT.get());
            namedMaterial.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Found Elixrite"));
            stash.deposit(player, namedMaterial);
            com.revilodev.avarice.currency.Coins.set(player, 9999);
            require(!click(menu, player, 1), "upgrade accepted insufficient coins");
            require(Supplies.materials(player, new ItemStack(AvariceItems.ELIXRITE_INGOT.get())) == 400, "coin rejection consumed materials");
            com.revilodev.avarice.currency.Coins.set(player, 100000000);
            require(click(menu, player, 1), "mixed inventory stash payment failed");
            require(com.revilodev.avarice.currency.Coins.balance(player) == 99990000, "first tier upgrade did not cost ten thousand coins");
            require(player.containerMenu == originalMenu && player.containerMenu.containerId == originalId, "upgrade reopened the screen");
            require(player.getInventory().getItem(3).is(AvariceItems.ELIXRITE_SWORD.get()), "upgrade did not replace equipment");
            require(RuneStats.get(player.getInventory().getItem(3)).get(RuneStatType.ATTACK_DAMAGE) == 3, "upgrade lost runic stats");
            require(Supplies.count(player, new ItemStack(AvariceItems.ELIXRITE_INGOT.get())) == 0, "upgrade charged wrong material count");
            require(Supplies.materials(player, new ItemStack(AvariceItems.ELIXRITE_INGOT.get())) == 0, "modified material stacks were not consumed");
            require(!click(menu, player, 1), "stale upgrade replay succeeded");
            require(Crafting.next(new ItemStack(Items.BOW)).isEmpty(), "untiered bow has a tier upgrade");

            level.setBlock(pos, AvariceBlocks.STATIONS.get("enchanter").get().defaultBlockState(), 3);
            var rune = net.revilodev.runic.item.custom.RuneItem.createStatRune(player.getRandom(), RuneStatType.ATTACK_DAMAGE);
            stash.deposit(player, rune.copyWithCount(2));
            menu = select(player, pos, 0, AvariceItems.ELIXRITE_SWORD.get());
            require(!menu.after.isEmpty(), "rune preview was rejected " + menu.message);
            require(!click(menu, player, 1), "enchanter accepted missing lapis");
            require(Supplies.count(player, rune) == 2, "rejected enchant consumed a rune");
            stash.deposit(player, new ItemStack(Items.LAPIS_LAZULI, 150));
            stash.deposit(player, Crafting.item("avarice:dark_essence").copyWithCount(200));
            long lapisBefore = Supplies.materials(player, new ItemStack(Items.LAPIS_LAZULI));
            long essenceBefore = Supplies.materials(player, Crafting.item("avarice:dark_essence"));
            require(click(menu, player, 1), "single click rune application failed");
            require(Supplies.materials(player, new ItemStack(Items.LAPIS_LAZULI)) == lapisBefore - 50
                    && Supplies.materials(player, Crafting.item("avarice:dark_essence")) == essenceBefore - 25, "enchanter charged wrong stat ingredients");
            require(Supplies.count(player, rune) == 1, "rune application did not consume exactly one stash rune");
            require(RuneStats.get(player.getInventory().getItem(3)).get(RuneStatType.ATTACK_DAMAGE) > 3, "rune did not improve stats");

            var enchantments = level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
            var looting = enchantments.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.LOOTING);
            var infinity = enchantments.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.INFINITY);
            var effectRune = net.revilodev.runic.item.custom.RuneItem.createEffectRune(looting);
            var wrongEffect = net.revilodev.runic.item.custom.RuneItem.createEffectRune(infinity);
            var wrongStat = net.revilodev.runic.item.custom.RuneItem.createStatRune(player.getRandom(), RuneStatType.MOVEMENT_SPEED);
            stash.deposit(player, effectRune.copy()); stash.deposit(player, wrongEffect.copy()); stash.deposit(player, wrongStat.copy());
            var savedSecondary = player.getInventory().getItem(4).copy();
            var testSword = new ItemStack(Items.DIAMOND_SWORD);
            testSword.set(net.revilodev.runic.registry.ModDataComponents.RUNE_SLOTS_CAPACITY.get(), 20);
            player.getInventory().setItem(4, testSword);
            menu = select(player, pos, 0, Items.DIAMOND_SWORD);
            require(menu.choices.stream().noneMatch(choice -> ItemStack.isSameItemSameComponents(choice.item(), wrongEffect)
                    || ItemStack.isSameItemSameComponents(choice.item(), wrongStat)), "incompatible enchantments appeared for sword");
            int effectIndex = -1;
            for (int i = 0; i < menu.choices.size(); i++) if (ItemStack.isSameItemSameComponents(menu.choices.get(i).item(), effectRune)) effectIndex = i;
            require(effectIndex >= 0 && click(menu, player, 2000 + effectIndex), "compatible effect was not offered");
            require(!click(menu, player, 1) && Supplies.count(player, effectRune) == 1, "effect applied without echo shard or consumed rune on failure");
            stash.deposit(player, new ItemStack(Items.ECHO_SHARD, 2));
            long effectLapis = Supplies.materials(player, new ItemStack(Items.LAPIS_LAZULI));
            require(click(menu, player, 1), "effect enchant failed with echo shard");
            require(Supplies.materials(player, new ItemStack(Items.ECHO_SHARD)) == 1 && Supplies.count(player, effectRune) == 0,
                    "effect enchant charged wrong echo or rune count");
            require(Supplies.materials(player, new ItemStack(Items.LAPIS_LAZULI)) == effectLapis, "effect charged stat-rune lapis cost");
            player.getInventory().setItem(4, savedSecondary);

            level.setBlock(pos, AvariceBlocks.STATIONS.get("inscription_table").get().defaultBlockState(), 3);
            var inscription = new ItemStack(net.revilodev.runic.item.ModItems.TEMPERING_INSCRIPTION.get());
            stash.deposit(player, inscription.copy());
            menu = select(player, pos, 1, AvariceItems.ELIXRITE_SWORD.get());
            require(!menu.after.isEmpty(), "inscription preview was rejected " + menu.message);
            require(click(menu, player, 1), "single click inscription failed");
            require(Supplies.count(player, inscription) == 0, "inscription was not consumed");
            require(net.revilodev.runic.gear.GearAttributes.getLevel(player.getInventory().getItem(3), net.revilodev.runic.gear.GearAttribute.REINFORCED) > 0, "tempering was not applied");
            require(Crafting.inscription(new ItemStack(net.revilodev.runic.item.ModItems.EXPANSION_INSCRIPTION.get())), "legacy inscription id is missing");
            Supplies.take(player, rune, 1);
            var magnet = new ItemStack(AvariceItems.MANA_STEEL_MAGNET.get());
            var magnets = com.revilodev.avarice.persistence.PlayerDataStore.get(level.getServer());
            magnets.setMagnetSlot(player.getUUID(), magnet);
            level.setBlock(pos, AvariceBlocks.STATIONS.get("enchanter").get().defaultBlockState(), 3);
            var magnetItem = (com.revilodev.avarice.item.MagnetItem)magnet.getItem();
            double range = magnetItem.attractionRange(magnet), force = magnetItem.attractionForce(magnet);
            for (var type : new RuneStatType[]{RuneStatType.MAGNET_RANGE, RuneStatType.MAGNET_PULL_SPEED}) {
                var upgrade = net.revilodev.runic.item.custom.RuneItem.createStatRune(player.getRandom(), type);
                require(!upgrade.isEmpty(), "avarice magnet rune is unavailable");
                stash.deposit(player, upgrade);
                menu = select(player, pos, 0, magnet.getItem());
                require(!menu.after.isEmpty(), "magnet rune preview rejected " + menu.message);
                require(click(menu, player, 4000), "magnet single click rune application failed");
            }
            var improved = magnets.magnetSlot(player.getUUID());
            require(magnetItem.attractionRange(improved) > range && magnetItem.attractionForce(improved) > force, "magnet bonuses do not affect pickup");
            require(Crafting.next(new ItemStack(AvariceItems.MANA_STEEL_PAXEL.get())).is(AvariceItems.ELIXRITE_PAXEL.get()), "paxel tier upgrade is unavailable");
            require(Crafting.next(improved).is(AvariceItems.ELIXRITE_MAGNET.get()), "magnet tier upgrade is unavailable");

            level.setBlock(pos, AvariceBlocks.STATIONS.get("forge").get().defaultBlockState(), 3);
            menu = select(player, pos, 3, AvariceItems.ELIXRITE_SWORD.get());
            require(menu.after.isEmpty(), "locked blueprint allowed forging");
            var unlocked = new HashSet<String>();
            for (var type : Crafting.WEAPONS) unlocked.add("avarice:blueprint_" + type);
            com.revilodev.avarice.knowledge.KnowledgeData.get(player).debug(player, new com.revilodev.avarice.knowledge.KnowledgeData.Progress(0, unlocked));
            menu = select(player, pos, 3, AvariceItems.ELIXRITE_SWORD.get());
            require(!menu.after.isEmpty(), "researched blueprint did not unlock forging");
            var result = menu.after.getItem();
            stash.deposit(player, new ItemStack(AvariceItems.ELIXRITE_INGOT.get(), 200));
            stash.deposit(player, Crafting.item("avarice:spectral_dust").copyWithCount(96));
            stash.deposit(player, Crafting.item("avarice:dark_essence").copyWithCount(64));
            require(click(menu, player, 1) && player.getInventory().getItem(3).is(result), "paid blueprint forge failed");
            player.getInventory().setItem(4, new ItemStack(Items.BOW));
            StationMenu.open(player, pos, 3, -1, -1);
            menu = (StationMenu)player.containerMenu;
            require(menu.targets.size() == 2, "forge shows armor tools or magnets");
            int bow = -1;
            for (int i = 0; i < menu.targets.size(); i++) if (menu.targets.get(i).item().is(Items.BOW)) bow = i;
            require(bow >= 0, "forge omitted equipped ranged weapon");
            int stale = menu.command(100 + bow);
            require(menu.clickMenuButton(player, stale), "ranged weapon selection failed");
            require(player.containerMenu == menu && !menu.clickMenuButton(player, stale), "selection reset screen or accepted stale input");
            int melee = -1, ranged = -1;
            for (int i = 0; i < menu.choices.size(); i++) {
                if (com.revilodev.avarice.combat.Ranged.weapon(menu.choices.get(i).item())) ranged = i;
                else melee = i;
            }
            require(melee >= 0 && ranged >= 0, "ranged source cannot forge into both weapon families");
            require(click(menu, player, 2000 + melee) && !menu.after.isEmpty(), "ranged to melee preview failed");
            require(click(menu, player, 2000 + ranged) && !menu.after.isEmpty(), "ranged to ranged preview failed");

            level.setBlock(pos, AvariceBlocks.STATIONS.get("upgrade_station").get().defaultBlockState(), 3);
            var quiver = com.revilodev.avarice.combat.Quiver.get(player);
            quiver.setArrows(player.getUUID(), List.of(new com.revilodev.avarice.combat.Quiver.Arrow(new ItemStack(Items.ARROW), 64)));
            stash.deposit(player, new ItemStack(AvariceItems.MANA_STEEL_INGOT.get(), 2000));
            stash.deposit(player, Crafting.item("avarice:spectral_dust").copyWithCount(512));
            stash.deposit(player, Crafting.item("avarice:dark_essence").copyWithCount(256));
            menu = select(player, pos, 2, Items.ARROW);
            require(menu.after.is(Crafting.item("arsenal:copper_arrow").getItem()), "arrow upgrade preview is wrong");
            require(click(menu, player, 1), "arrow upgrade failed");
            require(quiver.arrows(player.getUUID()).getFirst().count() == 64 && quiver.arrows(player.getUUID()).getFirst().item().is(Crafting.item("arsenal:copper_arrow").getItem()), "arrow upgrade changed ammunition count or type");
            var branches = Crafting.upgrades(Crafting.item("arsenal:golden_arrow"));
            require(branches.size() == 2 && branches.stream().anyMatch(item -> item.is(Crafting.item("arsenal:amethyst_arrow").getItem())) && branches.stream().anyMatch(item -> item.is(Crafting.item("arsenal:diamond_arrow").getItem())), "gold arrows lost their branches");
            require(Crafting.upgrades(Crafting.item("arsenal:diamond_arrow")).getFirst().is(Crafting.item("arsenal:netherite_arrow").getItem()), "diamond arrow upgrade is wrong");
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, Crafting.item("arsenal:bomb").copyWithCount(8));
            menu = select(player, pos, 2, Crafting.item("arsenal:bomb").getItem());
            require(menu.choices.size() == 3, "bomb type choices are missing");
            require(click(menu, player, 2001), "bomb branch selection failed");
            var bombResult = menu.after.getItem();
            require(click(menu, player, 1), "bomb upgrade failed");
            require(player.getOffhandItem().is(bombResult) && player.getOffhandItem().getCount() == 8, "bomb upgrade changed its count or slot");
            require(player.getInventory().getItem(3).getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag().contains("avarice_bomb"), "bomb upgrade was not retained for replenishment");
            var progress = com.revilodev.avarice.knowledge.KnowledgeData.get(player).progress(player);
            var research = new HashSet<>(progress.unlocked());
            for (int rank = 0; rank <= 4; rank++) {
                if (rank > 0) research.add("avarice:inventory_space_" + rank);
                com.revilodev.avarice.knowledge.KnowledgeData.get(player).debug(player, new com.revilodev.avarice.knowledge.KnowledgeData.Progress(progress.points(), research));
                var stack = new ItemStack(Items.COBBLESTONE);
                com.revilodev.avarice.inventory.Stacks.apply(player, stack);
                int limit = 64 * (rank + 1);
                require(stack.getMaxStackSize() == limit, "knowledge stack capacity is wrong at rank " + rank);
                stack.setCount(limit);
                var ops = level.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
                var encoded = ItemStack.CODEC.encodeStart(ops, stack).getOrThrow();
                var decoded = ItemStack.CODEC.parse(ops, encoded).getOrThrow();
                require(ItemStack.matches(stack, decoded), "large stack did not survive saving");
            }
            var existingStack = new ItemStack(Items.COBBLESTONE, 256);
            com.revilodev.avarice.inventory.Stacks.apply(player, existingStack);
            player.getInventory().setItem(9, existingStack);
            var incoming = new ItemStack(Items.COBBLESTONE, 64);
            require(player.getInventory().add(9, incoming) && incoming.isEmpty() && player.getInventory().getItem(9).getCount() == 320, "inventory did not merge up to 320 items");
            for (var direction : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                var spot = pos.relative(direction, 2);
                level.setBlock(spot.below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
                level.setBlock(spot, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(spot.above(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            }
            Attendants.ensure(level, pos, 2);
            Attendants.ensure(level, pos, 2);
            var attendants = level.getEntitiesOfClass(net.minecraft.world.entity.npc.villager.Villager.class, new net.minecraft.world.phys.AABB(pos).inflate(12), entity -> entity.getPersistentData().contains("avarice_station") && entity.getPersistentData().getLongOr("avarice_station", 0) == pos.asLong());
            require(attendants.size() == 1, "station attendant was missing or duplicated");
            var attendant = attendants.getFirst();
            require(!com.revilodev.avarice.world.AvariceServerEvents.blockMob(attendant, com.revilodev.avarice.world.AvariceDimensions.ABYSS), "abyss rejected its workstation attendant");
            var ordinary = net.minecraft.world.entity.EntityTypes.VILLAGER.create(level, net.minecraft.world.entity.EntitySpawnReason.STRUCTURE);
            require(com.revilodev.avarice.world.AvariceServerEvents.blockMob(ordinary, com.revilodev.avarice.world.AvariceDimensions.ABYSS), "abyss allowed an ordinary villager");
            require(!com.revilodev.avarice.world.AvariceServerEvents.blockMob(ordinary, net.minecraft.world.level.Level.OVERWORLD), "ordinary villager was blocked outside the abyss");
            require(!attendant.isNoAi() && attendant.isPermanentlyInvulnerable() && attendant.getHomeRadius() == Attendants.RADIUS, "wandering station attendant was not protected or tethered");
            StationMenu.open(player, pos, 2, -1, -1);
            menu = (StationMenu)player.containerMenu;
            require(menu.npcStatus() == StationBlock.Mode.WANDER, "new station did not default to wandering");
            require(click(menu, player, 6000) && menu.npcStatus() == StationBlock.Mode.STATIONARY && attendant.isNoAi(), "stationary mode did not stop the villager");
            double anchorX = attendant.getX(), anchorZ = attendant.getZ();
            attendant.setPos(anchorX + .5, attendant.getY(), anchorZ);
            Attendants.manage(attendant);
            require(Math.abs(attendant.getX() - anchorX) < .001 && Math.abs(attendant.getZ() - anchorZ) < .001, "stationary villager could be pushed away");
            require(click(menu, player, 6000) && menu.npcStatus() == StationBlock.Mode.OFF && attendant.isRemoved(), "off mode did not remove the villager");
            Attendants.ensure(level, pos, 2);
            require(level.getEntitiesOfClass(net.minecraft.world.entity.npc.villager.Villager.class, new net.minecraft.world.phys.AABB(pos).inflate(12), entity -> !entity.isRemoved() && entity.getPersistentData().getLongOr("avarice_station", Long.MIN_VALUE) == pos.asLong()).isEmpty(), "off mode respawned its villager");
            require(click(menu, player, 6000) && menu.npcStatus() == StationBlock.Mode.WANDER, "wander mode did not reenable the villager");
            var respawned = level.getEntitiesOfClass(net.minecraft.world.entity.npc.villager.Villager.class, new net.minecraft.world.phys.AABB(pos).inflate(12), entity -> !entity.isRemoved() && entity.getPersistentData().getLongOr("avarice_station", Long.MIN_VALUE) == pos.asLong());
            require(respawned.size() == 1 && !respawned.getFirst().isNoAi(), "reenabling created a missing or duplicated villager");
            attendant = respawned.getFirst();
            attendant.setPos(pos.getX() + 20, pos.getY(), pos.getZ());
            Attendants.manage(attendant);
            require(Attendants.inside(pos, attendant.getX(), attendant.getY(), attendant.getZ()), "escaped villager did not return to its workstation");
            for (var mode : StationBlock.Mode.values()) {
                var state = level.getBlockState(pos).setValue(StationBlock.NPC_STATUS, mode);
                var encoded = net.minecraft.world.level.block.state.BlockState.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, state).getOrThrow();
                var decoded = net.minecraft.world.level.block.state.BlockState.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, encoded).getOrThrow();
                require(decoded.getValue(StationBlock.NPC_STATUS) == mode, "npc mode was lost while saving block state");
            }
            level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            Attendants.manage(attendant);
            require(attendant.isRemoved(), "villager survived removal of its workstation");
            var lootRandom = net.minecraft.util.RandomSource.create(8842);
            for (int i = 0; i < 100; i++) {
                var found = com.revilodev.avarice.runic.Gear.loot(level, "common", lootRandom, 1, false, true);
                require(net.revilodev.runic.runes.RuneSlots.used(found) >= 1, "dungeon weapon has no preapplied rune");
                require(net.revilodev.runic.runes.RuneSlots.used(found) == net.revilodev.runic.runes.RuneSlots.countAppliedEnhancements(found)
                        && net.revilodev.runic.runes.RuneSlots.used(found) <= net.revilodev.runic.runes.RuneSlots.capacity(found), "dungeon rune slot usage is wrong");
            }
            var basic = com.revilodev.avarice.dungeon.LoadoutPresetRegistry.buildOption(com.revilodev.avarice.dungeon.LoadoutPresetRegistry.byId("knight").orElseThrow(), player.getRandom());
            require(basic.supplies().stream().noneMatch(item -> item.is(Items.GOLDEN_APPLE)), "starting supplies still contain golden apples");
        } finally { player.closeContainer(); level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3); channel.finishAndReleaseAll(); }
        wandering(helper);
    }
    private static void wandering(GameTestHelper helper) {
        var level = helper.getLevel();
        var home = helper.absolutePos(net.minecraft.core.BlockPos.ZERO).offset(2, 1, 2);
        for (var floor : java.util.List.of(net.minecraft.world.level.block.Blocks.STONE_SLAB, net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.parse("minecraft:white_carpet")))) {
            for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
                level.setBlock(home.offset(x, -1, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
                level.setBlock(home.offset(x, 0, z), floor.defaultBlockState(), 3);
                level.setBlock(home.offset(x, 1, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(home.offset(x, 2, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            }
            level.setBlock(home, AvariceBlocks.STATIONS.get("upgrade_station").get().defaultBlockState().setValue(StationBlock.NPC_STATUS, StationBlock.Mode.STATIONARY), 3);
            Attendants.ensure(level, home, 2);
            var spawned = level.getEntitiesOfClass(net.minecraft.world.entity.npc.villager.Villager.class, new net.minecraft.world.phys.AABB(home).inflate(8),
                    entity -> !entity.isRemoved() && entity.getPersistentData().getLongOr("avarice_station", Long.MIN_VALUE) == home.asLong());
            require(spawned.size() == 1, "attendant could not spawn on " + floor);
            var standing = spawned.getFirst();
            double height = standing.getY();
            require(height > home.getY() && height < home.getY() + 1, "attendant ignored partial floor height " + floor);
            Attendants.manage(standing);
            require(Math.abs(standing.getY() - height) < .001, "stationary attendant moved vertically on " + floor);
            standing.discard();
            level.setBlock(home, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        }
        for (int x = -4; x <= 4; x++) for (int z = -4; z <= 4; z++) {
            level.setBlock(home.offset(x, -1, z), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(home.offset(x, 0, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(home.offset(x, 1, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
        }
        level.setBlock(home, AvariceBlocks.STATIONS.get("upgrade_station").get().defaultBlockState(), 3);
        Attendants.ensure(level, home, 2);
        var npc = level.getEntitiesOfClass(net.minecraft.world.entity.npc.villager.Villager.class, new net.minecraft.world.phys.AABB(home).inflate(8),
                entity -> !entity.isRemoved() && entity.getPersistentData().getLongOr("avarice_station", Long.MIN_VALUE) == home.asLong()).getFirst();
        double startX = npc.getX(), startZ = npc.getZ();
        npc.setOnGround(true);
        require(npc.getNavigation().moveTo(home.getX() + 3.5, home.getY(), home.getZ() + .5, .6), "villager could not navigate near its workstation");
        helper.runAfterDelay(10, () -> {
            try {
                require(Math.abs(npc.getX() - startX) + Math.abs(npc.getZ() - startZ) > .1, "wandering villager did not move ticks=" + npc.tickCount + " noai=" + npc.isNoAi() + " pathDone=" + npc.getNavigation().isDone());
                require(Attendants.inside(home, npc.getX(), npc.getY(), npc.getZ()), "wandering villager left its workstation radius");
                helper.succeed();
            } finally { level.setBlock(home, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3); npc.discard(); }
        });
    }
}
