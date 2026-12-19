package com.revilodev.avarice.knowledge;

import com.revilodev.avarice.registry.AvariceItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;

public final class KnowledgeChecks {
    private KnowledgeChecks() { }
    private static void require(boolean value, String message) { if (!value) throw new IllegalStateException(message); }
    public static void check(ServerPlayer player) {
        var definitions = Knowledge.get(player.level().getServer());
        require(definitions.entries().stream().filter(Knowledge.Entry::researchable).count() == 10, "knowledge tree lost nodes");
        require(!Research.allows(player, new ItemStack(AvariceItems.HUNTERS_COMPASS.get())), "unresearched compass was usable");
        var crafting = new CraftingMenu(71, player.getInventory());
        crafting.getSlot(0).set(new ItemStack(AvariceItems.HUNTERS_COMPASS.get()));
        require(!crafting.getSlot(0).mayPickup(player), "crafting gate allowed a locked compass");
        var inventory = new com.revilodev.avarice.inventory.AvariceInventoryMenu(72, player.getInventory());
        require(!inventory.getSlot(inventory.trashIndex()).mayPlace(new ItemStack(net.minecraft.world.item.Items.IRON_INGOT)), "trash slot was available before research");
        player.getInventory().setItem(9, KnowledgeBook.create(definitions.find("avarice:margin_note")));
        require(!KnowledgeData.get(player).redeem(player, "avarice:margin_note", definitions.find("avarice:margin_note")), "knowledge was redeemed away from base");
        require(player.getInventory().getItem(9).getCount() == 1, "books were claimed away from the archive base");
        player.getInventory().clearContent();
        com.revilodev.avarice.Avarice.LOGGER.info("knowledge checks passed definitions crafting gates trash lock and archive location");
    }
}
