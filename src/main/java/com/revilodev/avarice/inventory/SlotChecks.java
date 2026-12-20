package com.revilodev.avarice.inventory;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.*;

public final class SlotChecks {
    private SlotChecks() {}

    private static void require(boolean value, String message) {
        if (!value) throw new IllegalStateException(message);
    }

    public static void creative(ServerPlayer player) {
        require(player.isCreative(), "creative slot check needs creative mode");
        var menu = new AvariceInventoryMenu(96, player.getInventory());
        for (int index = 0; index < 9; index++) {
            menu.setCarried(new ItemStack(Items.COBBLESTONE, index + 1));
            menu.clicked(31 + index, 0, ContainerInput.PICKUP, player);
            require(player.getInventory().getItem(index).is(Items.COBBLESTONE), "creative hotbar rejected item at " + index);
            require(menu.getSlot(31 + index).mayPickup(player), "creative hotbar locked item at " + index);
        }
        player.getInventory().setItem(3, new ItemStack(Items.IRON_SWORD));
        menu.setCarried(new ItemStack(Items.POTION));
        menu.clicked(34, 0, ContainerInput.PICKUP, player);
        require(player.getInventory().getItem(3).is(Items.POTION), "creative weapon slot prevented replacement");
        player.getInventory().setItem(5, ItemStack.EMPTY);
        var arrows = new ItemStack(Items.ARROW, 16);
        require(player.getInventory().add(5, arrows) && player.getInventory().getItem(5).is(Items.ARROW), "creative arrows were banked instead of placed");
        com.revilodev.avarice.combat.Ranged.migrate(new net.neoforged.neoforge.event.tick.PlayerTickEvent.Pre(player));
        require(player.getInventory().getItem(3).is(Items.POTION) && player.getInventory().getItem(5).is(Items.ARROW), "creative tick ejected hotbar items");
        player.getInventory().clearContent();
        menu.setCarried(ItemStack.EMPTY);
        menu.setCarried(new ItemStack(Items.DIRT, 3));
        menu.clicked(menu.trashIndex(), 0, ContainerInput.PICKUP, player);
        require(menu.getCarried().isEmpty() && !menu.getSlot(menu.trashIndex()).hasItem(), "zero value trash was returned instead of discarded");
        var protectedPouch = new ItemStack(com.revilodev.avarice.registry.AvariceItems.POUCH.get());
        com.revilodev.avarice.item.Pouch.setContents(protectedPouch, java.util.List.of(new ItemStack(Items.IRON_SWORD)));
        require(AvariceInventoryMenu.canTrash(protectedPouch), "weapon pouch could not be trashed");
        var duplicate = new ItemStack(Items.IRON_SWORD);
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                duplicate, tag -> tag.putBoolean("avarice_dual_copy", true));
        require(!AvariceInventoryMenu.canTrash(duplicate), "temporary offhand copy could be sold");
        com.revilodev.avarice.item.Pouch.setContents(protectedPouch, java.util.List.of(duplicate));
        require(!AvariceInventoryMenu.canTrash(protectedPouch), "container bypassed temporary copy protection");
    }

    public static void check(ServerPlayer player) {
        var arsenal =
                net.minecraft.tags.TagKey.create(
                        net.minecraft.core.registries.Registries.ITEM,
                        net.minecraft.resources.Identifier.parse("arsenal:weapons"));
        int arsenalCount = 0;
        for (var holder :
                net.minecraft.core.registries.BuiltInRegistries.ITEM.getTagOrEmpty(arsenal)) {
            arsenalCount++;
            require(
                    SlotRules.accepts(3, new ItemStack(holder))
                            && SlotRules.accepts(4, new ItemStack(holder)),
                    "arsenal weapon rejected " + holder);
        }
        if (net.neoforged.fml.ModList.get().isLoaded("arsenal"))
            require(arsenalCount > 0, "arsenal weapons tag was empty");
        player.getInventory().clearContent();
        var menu = new AvariceInventoryMenu(98, player.getInventory());
        require(AvariceInventoryMenu.canTrash(new ItemStack(Items.DIRT)), "valueless item was protected from trash");
        require(AvariceInventoryMenu.canTrash(new ItemStack(Items.BOOK)), "book was protected from trash");
        require(AvariceInventoryMenu.canTrash(new ItemStack(Items.IRON_SWORD)), "weapon could not be trashed");
        player.getInventory().setItem(39, new ItemStack(Items.IRON_HELMET));
        menu.setCarried(ItemStack.EMPTY);
        require(SlotRules.click(menu, 0, 0, ContainerInput.PICKUP, player, true)
                && player.getInventory().getItem(39).is(Items.IRON_HELMET), "armor could be unequipped");
        menu.setCarried(new ItemStack(Items.DIAMOND_HELMET));
        require(SlotRules.click(menu, 0, 0, ContainerInput.PICKUP, player, true)
                && player.getInventory().getItem(39).is(Items.DIAMOND_HELMET) && menu.getCarried().is(Items.IRON_HELMET), "armor swap failed");
        menu.setCarried(ItemStack.EMPTY);
        int primary = 31 + AvariceInventoryMenu.PRIMARY_SLOT;
        player.getInventory().setItem(3, new ItemStack(Items.IRON_SWORD));
        for (var input :
                new ContainerInput[] {
                    ContainerInput.PICKUP,
                    ContainerInput.THROW,
                    ContainerInput.QUICK_MOVE,
                    ContainerInput.PICKUP_ALL
                }) {
            require(
                    SlotRules.click(menu, primary, 0, input, player, true),
                    "locked weapon input was not intercepted " + input);
            require(
                    player.getInventory().getItem(3).is(Items.IRON_SWORD),
                    "locked weapon was removed " + input);
        }
        menu.setCarried(new ItemStack(Items.COBBLESTONE));
        require(
                SlotRules.click(menu, primary, 0, ContainerInput.PICKUP, player, true)
                        && player.getInventory().getItem(3).is(Items.IRON_SWORD),
                "junk swapped into locked weapon slot");
        menu.setCarried(new ItemStack(Items.IRON_AXE));
        require(
                SlotRules.click(menu, primary, 0, ContainerInput.PICKUP, player, true)
                        && player.getInventory().getItem(3).is(Items.IRON_AXE)
                        && menu.getCarried().is(Items.IRON_SWORD),
                "valid weapon replacement failed");
        menu.setCarried(ItemStack.EMPTY);
        require(
                SlotRules.click(menu, 4, 3, ContainerInput.SWAP, player, true)
                        && player.getInventory().getItem(3).is(Items.IRON_AXE),
                "empty hotkey swap removed weapon");
        player.getInventory().setItem(9, new ItemStack(Items.IRON_SWORD));
        require(
                SlotRules.click(menu, 4, 3, ContainerInput.SWAP, player, true)
                        && player.getInventory().getItem(3).is(Items.IRON_SWORD)
                        && player.getInventory().getItem(9).is(Items.IRON_AXE),
                "valid hotkey weapon swap failed");
        for (Item item : new Item[] {Items.GOLDEN_APPLE, Items.POTION, Items.SPLASH_POTION}) {
            menu.setCarried(new ItemStack(item));
            menu.clicked(31 + AvariceInventoryMenu.UTILITY_SLOT, 0, ContainerInput.PICKUP, player);
            require(
                    player.getInventory().getItem(5).is(item),
                    "utility item placement failed " + item);
        }
        var previousMenu = player.containerMenu;
        var stashMenu = new com.revilodev.avarice.stash.StashMenu(97, player.getInventory());
        player.containerMenu = stashMenu;
        player.getInventory().setItem(0, new ItemStack(Items.IRON_INGOT, 3));
        player.getInventory().setItem(9, new ItemStack(Items.GOLD_INGOT, 7));
        player.getInventory().setItem(5, new ItemStack(Items.GOLDEN_APPLE, 2));
        require(stashMenu.clickMenuButton(player, com.revilodev.avarice.stash.StashMenu.DEPOSIT), "stash all action was rejected");
        require(player.getInventory().getItem(0).isEmpty() && player.getInventory().getItem(9).isEmpty(), "stash all left loose inventory contents behind");
        require(player.getInventory().getItem(3).is(Items.IRON_SWORD) && player.getInventory().getItem(5).is(Items.GOLDEN_APPLE), "stash all removed equipped gear");
        require(stashMenu.deposited() >= 10 && stashMenu.depositAttempt() == 1, "stash all feedback did not sync");
        player.containerMenu = previousMenu;
        player.getInventory().clearContent();
        menu.setCarried(ItemStack.EMPTY);
    }
}
