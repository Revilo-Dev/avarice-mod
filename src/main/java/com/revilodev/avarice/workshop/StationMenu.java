package com.revilodev.avarice.workshop;

import com.revilodev.avarice.registry.*;
import com.revilodev.avarice.persistence.PlayerDataStore;
import com.revilodev.avarice.stash.Stash;
import com.revilodev.avarice.knowledge.Research;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import java.util.*;

public final class StationMenu extends AbstractContainerMenu {
    public record Choice(ItemStack item, String text) { }
    public final int kind;
    public int target, selected, revision;
    public final List<Choice> targets = new ArrayList<>(), choices = new ArrayList<>();
    public ItemStack before = ItemStack.EMPTY, after = ItemStack.EMPTY;
    public String message = "Select equipment then an upgrade";
    private final BlockPos pos;
    private final ServerPlayer owner;
    private final List<Integer> indices = new ArrayList<>();
    private net.revilodev.runic.screen.custom.ArtisansWorkbenchMenu bench;
    private final Map<String, Integer> costs = new LinkedHashMap<>();
    private final List<ItemStack> inputs = new ArrayList<>();
    private long coins;
    private final net.minecraft.world.inventory.DataSlot npcStatus = net.minecraft.world.inventory.DataSlot.standalone();

    public StationMenu(int id, Inventory inventory, RegistryFriendlyByteBuf data) {
        super(AvariceMenus.STATION.get(), id);
        owner = null; pos = data.readBlockPos(); kind = data.readVarInt(); target = data.readVarInt(); selected = data.readVarInt();
        addDataSlot(npcStatus);
        read(data, targets); read(data, choices);
        before = ItemStack.OPTIONAL_STREAM_CODEC.decode(data); after = ItemStack.OPTIONAL_STREAM_CODEC.decode(data); message = data.readUtf(8192);
    }
    private StationMenu(int id, ServerPlayer player, BlockPos pos, int kind, int target, int selected) {
        super(AvariceMenus.STATION.get(), id);
        this.owner = player; this.pos = pos; this.kind = kind; this.target = target; this.selected = selected;
        addDataSlot(npcStatus);
        npcStatus.set(player.level().getBlockState(pos).getValue(StationBlock.NPC_STATUS).ordinal());
        for (int i = 0; i < 42 + (kind == 2 ? com.revilodev.avarice.combat.Quiver.get(player).arrows(player.getUUID()).size() : 0); i++) {
            var item = equipped(i);
            if (kind == 3 && (i != 3 && i != 4 || !weapon(item))) continue;
            if (kind == 2 && i != 3 && i != 4 && i != 8 && i != 41 && i != 40 && i < 42) continue;
            if (!(Crafting.gear(item) || kind == 2 && (Crafting.bomb(item) || i >= 42)) || com.revilodev.avarice.combat.DualWield.copy(item)) continue;
            String role = i >= 42 ? "Arrows" : i == 40 ? "Offhand" : i == 3 ? "Primary" : i == 4 ? "Secondary" : i == 8 ? "Paxel" : i == 41 ? "Magnet" : "";
            indices.add(i); targets.add(new Choice(item.copy(), (kind >= 2 && !role.isEmpty() ? role + ": " : "") + item.getHoverName().getString()));
        }
        if (target < 0 || target >= targets.size()) return;
        before = targets.get(target).item().copy();
        long basePrice;
        try { basePrice = Prices.base(player, kind); }
        catch (RuntimeException error) { message = "Invalid workstation coin prices: " + error.getMessage(); return; }
        if (kind < 2) {
            var all = new ArrayList<ItemStack>();
            for (int i = 0; i < 41; i++) all.add(player.getInventory().getItem(i));
            for (var entry : Stash.get(player).entries(player)) all.add(entry.item());
            for (var item : all) {
                var key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item.getItem());
                boolean inscription = Crafting.inscription(item);
                if (item.isEmpty() || (kind == 1 ? !inscription : inscription || !(item.getItem() instanceof net.revilodev.runic.item.custom.RuneItem))) continue;
                if (kind == 0 && !canEnchant(player, pos, before, item)) continue;
                if (inputs.stream().anyMatch(old -> ItemStack.isSameItemSameComponents(old, item))) continue;
                inputs.add(item.copyWithCount(1)); choices.add(new Choice(item.copyWithCount(1), (kind == 0 ? runeName(item) : item.getHoverName().getString()) + " x" + Supplies.count(player, item)
                        + " | " + Prices.coins(basePrice, kind, before, item) + " Coins"));
                if (inputs.size() == 512) break;
            }
        } else if (kind == 2) {
            for (var next : Crafting.upgrades(before)) { choices.add(new Choice(next, next.getHoverName().getString())); inputs.add(next); }
        } else if (com.revilodev.avarice.inventory.AvariceInventorySlots.isWeapon(before) || com.revilodev.avarice.combat.Ranged.weapon(before)) {
            for (var type : Crafting.WEAPONS) {
                var result = Crafting.weapon(before, type);
                if (result.isEmpty() || result.is(before.getItem())) continue;
                inputs.add(result); choices.add(new Choice(result, (Research.knows(player, "avarice:blueprint_" + type) ? "" : "Missing blueprint: ") + result.getHoverName().getString()));
            }
        }
        if (kind == 2 && !inputs.isEmpty() && selected < 0) this.selected = selected = 0;
        if (selected < 0 || selected >= inputs.size()) { message = choices.isEmpty() ? "No applicable upgrades available" : "Select an upgrade to preview"; return; }
        if (kind < 2) {
            bench = net.revilodev.runic.screen.custom.ArtisansWorkbenchMenu.server(-1, player.getInventory(), player.level(), pos);
            bench.getSlot(16).set(before.copy()); bench.getSlot(kind == 0 ? 0 : 8).set(inputs.get(selected).copyWithCount(1)); bench.slotsChanged(null);
            after = bench.getPreviewStack().copy();
            var delta = after.get(net.revilodev.runic.registry.ModDataComponents.RUNIC_PREVIEW.get());
            message = after.isEmpty() ? "This upgrade has no effect" : delta != null && delta.contains("failure_key") ? Component.translatable(delta.getStringOr("failure_key", "")).getString() : "Consumes one selected rune or inscription";
            if (delta != null && delta.contains("failure_key")) after = ItemStack.EMPTY;
            if (kind == 0 && !after.isEmpty()) {
                if (net.revilodev.runic.item.custom.RuneItem.getRuneStats(inputs.get(selected)).isEmpty()) costs.put("minecraft:echo_shard", 1);
                else { costs.put("minecraft:lapis_lazuli", 50); costs.put("avarice:dark_essence", 25); }
                message += "\n" + costs.entrySet().stream().map(e -> e.getValue() + " " + Crafting.item(e.getKey()).getHoverName().getString() + " (have " + Supplies.materials(player, Crafting.item(e.getKey())) + ")").collect(java.util.stream.Collectors.joining("\n"));
            }
        } else {
            after = kind == 2 && (Crafting.bomb(before) || com.revilodev.avarice.combat.Quiver.isArrow(before)) ? inputs.get(selected).copyWithCount(before.getCount()) : Crafting.transfer(before, inputs.get(selected));
            if (Crafting.bomb(before) && before.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA))
                after.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, before.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA));
            try { costs.putAll(costs(player, kind, before, after)); }
            catch (RuntimeException exception) { after = ItemStack.EMPTY; message = "Invalid workstation costs: " + exception.getMessage(); return; }
            message = costs.entrySet().stream().map(e -> e.getValue() + " " + Crafting.item(e.getKey()).getHoverName().getString() + " (have " + Supplies.materials(player, Crafting.item(e.getKey())) + ")").collect(java.util.stream.Collectors.joining("\n"));
            if (kind == 3 && !Research.knows(player, "avarice:blueprint_" + blueprint(inputs.get(selected)))) { message = "Find this blueprint in the tower and claim it as knowledge"; after = ItemStack.EMPTY; }
        }
        coinPrice();
    }
    private void coinPrice() {
        if (after.isEmpty() || selected < 0 || selected >= inputs.size()) return;
        try { coins = Prices.coins(owner, kind, before, inputs.get(selected)); }
        catch (RuntimeException error) { after = ItemStack.EMPTY; message = "Invalid workstation coin prices: " + error.getMessage(); return; }
        message += "\n" + coins + " Coins (have " + com.revilodev.avarice.currency.Coins.balance(owner) + ")";
    }
    private static boolean canEnchant(ServerPlayer player, BlockPos pos, ItemStack gear, ItemStack rune) {
        var enchantment = net.revilodev.runic.item.custom.RuneItem.getPrimaryEffectEnchantment(rune);
        if (enchantment != null && !enchantment.value().isSupportedItem(gear)
                && !(enchantment.unwrapKey().orElseThrow().identifier().toString().equals("minecraft:power") && net.revilodev.runic.runes.RunicItemTargets.isRangedWeapon(gear))) return false;
        var preview = net.revilodev.runic.screen.custom.ArtisansWorkbenchMenu.server(-1, player.getInventory(), player.level(), pos);
        preview.getSlot(16).set(gear.copy());
        preview.getSlot(0).set(rune.copyWithCount(1));
        preview.slotsChanged(null);
        var result = preview.getPreviewStack();
        var state = result.get(net.revilodev.runic.registry.ModDataComponents.RUNIC_PREVIEW.get());
        return !result.isEmpty() && (state == null || !state.contains("failure_key"));
    }
    private static String blueprint(ItemStack item) {
        var path = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item.getItem()).getPath();
        String material = Crafting.material(item);
        return material.isEmpty() ? path : path.substring(material.length() + 1);
    }
    private static Map<String, Integer> costs(ServerPlayer player, int kind, ItemStack before, ItemStack after) {
        try (var reader = player.level().getServer().getResourceManager().getResourceOrThrow(net.minecraft.resources.Identifier.parse("avarice:workstations/costs.json")).openAsReader()) {
            var json = com.google.gson.JsonParser.parseReader(reader).getAsJsonObject();
            var entry = json.getAsJsonObject(kind == 2 ? "upgrade" : "forge");
            String material = kind == 2 ? Crafting.material(after) : Crafting.material(before);
            if (material.isBlank()) material = "mana_steel";
            var result = new LinkedHashMap<String, Integer>();
            for (var field : entry.entrySet()) {
                int amount = field.getValue().getAsInt();
                if (amount < 1 || amount > 1000000) throw new IllegalArgumentException("invalid station cost");
                String id = field.getKey().replace("{material}", material);
                if (Crafting.item(id).isEmpty()) throw new IllegalArgumentException("missing station ingredient " + id);
                result.put(id, amount);
            }
            if (result.isEmpty()) throw new IllegalArgumentException("station costs cannot be empty");
            return result;
        } catch (java.io.IOException exception) { throw new IllegalArgumentException("Cannot read workstation costs", exception); }
    }
    private ItemStack equipped(int index) {
        if (index >= 42) {
            var arrows = com.revilodev.avarice.combat.Quiver.get(owner).arrows(owner.getUUID());
            return index - 42 < arrows.size() ? arrows.get(index - 42).item() : ItemStack.EMPTY;
        }
        return index == 41 ? PlayerDataStore.get(owner.level().getServer()).magnetSlot(owner.getUUID()) : owner.getInventory().getItem(index);
    }
    @Override public boolean stillValid(Player player) {
        return owner == null || player == owner && player.level() == owner.level() && player.distanceToSqr(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5) <= 64
                && player.level().getBlockState(pos).getBlock() instanceof StationBlock block && block.kind == kind;
    }
    public int command(int button) { return revision * 8192 + button; }
    public StationBlock.Mode npcStatus() { return StationBlock.Mode.values()[Math.clamp(npcStatus.get(), 0, StationBlock.Mode.values().length - 1)]; }
    @Override public void broadcastChanges() {
        if (owner != null && owner.level().getBlockState(pos).getBlock() instanceof StationBlock)
            npcStatus.set(owner.level().getBlockState(pos).getValue(StationBlock.NPC_STATUS).ordinal());
        super.broadcastChanges();
    }
    @Override public boolean clickMenuButton(Player player, int command) {
        if (command < 0 || command / 8192 != revision) return false;
        return perform(player, command % 8192);
    }
    private boolean perform(Player player, int button) {
        if (owner == null || !stillValid(player)) return false;
        if (button == 6000) {
            var state = owner.level().getBlockState(pos);
            var mode = state.getValue(StationBlock.NPC_STATUS).next();
            owner.level().setBlock(pos, state.setValue(StationBlock.NPC_STATUS, mode), net.minecraft.world.level.block.Block.UPDATE_ALL);
            npcStatus.set(mode.ordinal());
            Attendants.ensure(owner.level(), pos, kind);
            broadcastChanges();
            return true;
        }
        if (kind < 2 && button >= 4000 && button < 4000 + choices.size() && target >= 0) {
            if (target >= indices.size() || !ItemStack.matches(before, equipped(indices.get(target)))) { refresh(target, -1); return false; }
            var requested = inputs.get(button - 4000);
            var available = new StationMenu(containerId, owner, pos, kind, target, -1);
            int choice = -1;
            for (int i = 0; i < available.inputs.size(); i++) if (ItemStack.isSameItemSameComponents(requested, available.inputs.get(i))) { choice = i; break; }
            if (choice < 0) { refresh(target, -1); return false; }
            var attempt = new StationMenu(containerId, owner, pos, kind, target, choice);
            boolean applied = attempt.commitInto(this, player);
            if (!applied) owner.sendOverlayMessage(Component.literal(attempt.message));
            return applied;
        }
        if (button >= 100 && button < 100 + targets.size()) { refresh(button - 100, -1); return true; }
        if (button >= 2000 && button < 2000 + choices.size()) { refresh(target, button - 2000); return true; }
        if (button != 1 || after.isEmpty() || target < 0 || !ItemStack.matches(before, equipped(indices.get(target)))) return false;
        try { coins = Prices.coins(owner, kind, before, inputs.get(selected)); }
        catch (RuntimeException error) { owner.sendOverlayMessage(Component.literal("Invalid workstation coin prices")); return false; }
        if (com.revilodev.avarice.currency.Coins.balance(owner) < coins) {
            owner.sendOverlayMessage(Component.literal("Not enough coins: need " + coins)); return false;
        }
        if (kind < 2) {
            if (kind == 0 && !canEnchant(owner, pos, before, inputs.get(selected))) return false;
            for (var entry : costs.entrySet()) if (Supplies.materials(owner, Crafting.item(entry.getKey())) < entry.getValue()) {
                owner.sendOverlayMessage(Component.literal("Not enough " + Crafting.item(entry.getKey()).getHoverName().getString())); return false;
            }
            if (Supplies.count(owner, inputs.get(selected)) < 1 || !bench.clickMenuButton(owner, 0)) return false;
            com.revilodev.avarice.currency.Coins.trySpend(owner, coins);
            for (var entry : costs.entrySet()) Supplies.takeMaterials(owner, Crafting.item(entry.getKey()), entry.getValue());
            Supplies.take(owner, inputs.get(selected), 1); after = bench.getGearStack().copy();
        } else {
            for (var entry : costs.entrySet()) if (Supplies.materials(owner, Crafting.item(entry.getKey())) < entry.getValue()) {
                owner.sendOverlayMessage(Component.literal("Not enough " + Crafting.item(entry.getKey()).getHoverName().getString())); return false;
            }
            if (kind == 3 && !Research.knows(owner, "avarice:blueprint_" + blueprint(inputs.get(selected)))) return false;
            com.revilodev.avarice.currency.Coins.trySpend(owner, coins);
            for (var entry : costs.entrySet()) Supplies.takeMaterials(owner, Crafting.item(entry.getKey()), entry.getValue());
        }
        int slot = indices.get(target);
        if (slot >= 42) {
            var quiver = com.revilodev.avarice.combat.Quiver.get(owner);
            var arrows = new ArrayList<>(quiver.arrows(owner.getUUID()));
            var old = arrows.get(slot - 42);
            arrows.set(slot - 42, new com.revilodev.avarice.combat.Quiver.Arrow(after, old.count()));
            quiver.setArrows(owner.getUUID(), arrows);
            com.revilodev.avarice.combat.Quiver.sync(owner);
        } else if (slot == 41) PlayerDataStore.get(owner.level().getServer()).setMagnetSlot(owner.getUUID(), after);
        else owner.getInventory().setItem(slot, after.copy());
        if (slot == 40 && Crafting.bomb(after)) net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                owner.getInventory().getItem(3), tag -> tag.putString("avarice_bomb", net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(after.getItem()).toString()));
        owner.getInventory().setChanged(); owner.inventoryMenu.broadcastChanges();
        owner.level().playSound(null, pos, net.minecraft.sounds.SoundEvents.ANVIL_USE, net.minecraft.sounds.SoundSource.BLOCKS, .6F, 1);
        if (owner.containerMenu == this) refresh(target, -1);
        return true;
    }
    private boolean commitInto(StationMenu live, Player player) {
        boolean applied = perform(player, 1);
        if (applied) live.refresh(target, -1);
        return applied;
    }
    private void refresh(int target, int selected) {
        var next = new StationMenu(containerId, owner, pos, kind, target, selected);
        this.target = next.target; this.selected = next.selected;
        targets.clear(); targets.addAll(next.targets); choices.clear(); choices.addAll(next.choices);
        indices.clear(); indices.addAll(next.indices); inputs.clear(); inputs.addAll(next.inputs);
        costs.clear(); costs.putAll(next.costs); coins = next.coins; bench = next.bench; before = next.before; after = next.after; message = next.message;
        revision = (revision + 1) % 65536;
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(owner, snapshot());
    }
    public com.revilodev.avarice.network.StationUpdate snapshot() {
        return new com.revilodev.avarice.network.StationUpdate(containerId, revision, target, selected, targets, choices, before, after, message);
    }
    public void apply(com.revilodev.avarice.network.StationUpdate update) {
        revision = update.revision(); target = update.target(); selected = update.selected();
        targets.clear(); targets.addAll(update.targets()); choices.clear(); choices.addAll(update.choices());
        before = update.before(); after = update.after(); message = update.message();
    }
    private static boolean weapon(ItemStack stack) { return com.revilodev.avarice.inventory.AvariceInventorySlots.isWeapon(stack) || com.revilodev.avarice.combat.Ranged.weapon(stack); }
    private static String runeName(ItemStack stack) {
        var synergy = net.revilodev.runic.item.custom.RuneItem.getItemSynergyId(stack);
        if (synergy != null) return "Synergy: " + synergy.getPath().replace('_', ' ');
        var mythic = net.revilodev.runic.mythic.MythicRuneRegistry.getItemRuneId(stack);
        if (mythic != null) return "Mythic: " + mythic.getPath().replace('_', ' ');
        var stats = net.revilodev.runic.stat.RuneStats.get(stack);
        if (!stats.isEmpty()) return stats.view().keySet().stream().map(type -> java.util.Arrays.stream(type.id().split("_")).map(word -> Character.toUpperCase(word.charAt(0)) + word.substring(1)).collect(java.util.stream.Collectors.joining(" "))).collect(java.util.stream.Collectors.joining(" + "));
        var effect = net.revilodev.runic.item.custom.RuneItem.getPrimaryEffectEnchantment(stack);
        return effect == null ? stack.getHoverName().getString() : net.minecraft.world.item.enchantment.Enchantment.getFullname(effect, net.revilodev.runic.item.custom.RuneItem.EFFECT_LEVEL_RUNE).getString();
    }
    public static void open(ServerPlayer player, BlockPos pos, int kind, int target, int selected) {
        player.openMenu(new Provider(pos, kind, target, selected));
    }
    private record Provider(BlockPos pos, int kind, int target, int selected) implements net.minecraft.world.MenuProvider, net.neoforged.neoforge.common.extensions.IMenuProviderExtension {
        public Component getDisplayName() { return Component.literal(List.of("Enchanter", "Inscription Table", "Upgrade Station", "Forge").get(kind)); }
        public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) { return new StationMenu(id, (ServerPlayer)player, pos, kind, target, selected); }
        public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf data) {
            var station = (StationMenu)menu;
            data.writeBlockPos(pos); data.writeVarInt(kind); data.writeVarInt(station.target); data.writeVarInt(station.selected);
            write(data, station.targets); write(data, station.choices);
            ItemStack.OPTIONAL_STREAM_CODEC.encode(data, station.before); ItemStack.OPTIONAL_STREAM_CODEC.encode(data, station.after); data.writeUtf(station.message, 8192);
        }
    }
    public static void write(RegistryFriendlyByteBuf data, List<Choice> choices) { data.writeVarInt(choices.size()); for (var choice : choices) { ItemStack.OPTIONAL_STREAM_CODEC.encode(data, choice.item()); data.writeUtf(choice.text(), 512); } }
    public static void read(RegistryFriendlyByteBuf data, List<Choice> choices) { int count = data.readVarInt(); if (count < 0 || count > 512) throw new IllegalArgumentException("invalid station choice count"); for (int i = 0; i < count; i++) choices.add(new Choice(ItemStack.OPTIONAL_STREAM_CODEC.decode(data), data.readUtf(512))); }
    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
}
