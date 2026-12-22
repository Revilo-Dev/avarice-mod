package com.revilodev.avarice.dungeon;

import com.revilodev.avarice.registry.AvariceMenus;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.extensions.IMenuProviderExtension;

public final class DeckMenu extends AbstractContainerMenu {
    private final DungeonDeck.RunState state;
    private final List<DungeonDeck.Card> hand;
    private final List<DungeonDeck.Card> deck;
    private final int capacity;
    private final boolean editable;

    public DeckMenu(int id, Inventory inventory, RegistryFriendlyByteBuf data) {
        super(AvariceMenus.DECK.get(), id);
        state = null;
        capacity = data.readVarInt();
        editable = data.readBoolean();
        hand = readCards(data);
        deck = readCards(data);
    }

    private DeckMenu(int id, Inventory inventory, DungeonDeck.RunState state) {
        super(AvariceMenus.DECK.get(), id);
        this.state = state;
        capacity = DungeonDeck.deckCapacity(state);
        editable = inventory.player.getUUID().equals(state.ownerId());
        hand = state.hand();
        deck = state.cards();
    }

    public List<DungeonDeck.Card> hand() { return hand; }
    public List<DungeonDeck.Card> deck() { return deck; }
    public int capacity() { return capacity; }
    public boolean editable() { return editable; }

    @Override public boolean stillValid(Player player) {
        return state == null || state.participants().contains(player.getUUID()) && (state.phase() == DungeonDeck.Phase.EDITING_DECK || state.phase() == DungeonDeck.Phase.SELECTING_BOOSTER);
    }

    @Override public boolean clickMenuButton(Player player, int button) {
        if (!(player instanceof ServerPlayer serverPlayer) || state == null || !editable || !stillValid(player)) return false;
        var manager = DungeonRunManager.get(serverPlayer.level().getServer());
        if (button == 2048) {
            if (state.phase() == DungeonDeck.Phase.SELECTING_BOOSTER) {
                manager.closeSelectionMenus(state);
                var run = manager.findActiveRun(player.getUUID()).orElse(null);
                if (run != null) manager.openSelectionMenus(run, state);
                return true;
            }
            if (state.cards().size() > DungeonDeck.deckCapacity(state)) { manager.refreshDeckLevel(serverPlayer); return false; }
            return manager.confirmDeck(serverPlayer, state);

        }
        // reject moves from a stale shared snapshot
        if (!hand.equals(state.hand()) || !deck.equals(state.cards())) return false;
        boolean changed;
        if (button >= 4096 && button < 4096 + 2 * 512 * 513) {
            int move = button - 4096;
            boolean fromHand = move >= 512 * 513;
            if (fromHand) move -= 512 * 513;
            changed = DungeonDeck.placeCard(state, fromHand, move / 513, move % 513);
        } else if (button >= 0 && button < 1024) changed = DungeonDeck.moveCard(state, button < 512, button % 512);
        else return false;
        if (!changed) return false;
        manager.saveDeck(state);
        manager.closeSelectionMenus(state);
        manager.openDeckMenus(state);
        return true;
    }

    @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    public static MenuProvider provider(DungeonDeck.RunState state) { return new Provider(state); }

    private record Provider(DungeonDeck.RunState state) implements MenuProvider, IMenuProviderExtension {
        @Override public Component getDisplayName() { return Component.literal("Party deck"); }
        @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) { return new DeckMenu(id, inventory, state); }
        @Override public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf data) {
            var deck = (DeckMenu) menu;
            data.writeVarInt(deck.capacity);
            data.writeBoolean(deck.editable);
            writeCards(data, deck.hand);
            writeCards(data, deck.deck);
        }
    }

    public static void writeCards(RegistryFriendlyByteBuf data, List<DungeonDeck.Card> cards) {
        data.writeVarInt(cards.size());
        for (var card : cards) {
            data.writeEnum(card.rarity());
            data.writeEnum(card.positive());
            data.writeVarInt(card.negative() == null ? -1 : card.negative().ordinal());
            data.writeUtf(card.target(), 64);
        }
    }

    public static List<DungeonDeck.Card> readCards(RegistryFriendlyByteBuf data) {
        int count = data.readVarInt();
        if (count < 0 || count > 512) throw new IllegalArgumentException("invalid card count");
        var cards = new java.util.ArrayList<DungeonDeck.Card>();
        for (int index = 0; index < count; index++) {
            var rarity = data.readEnum(DungeonDeck.Rarity.class);
            var positive = data.readEnum(DungeonDeck.CardType.class);
            int negative = data.readVarInt();
            if (negative < -1 || negative >= DungeonDeck.CardType.values().length) throw new IllegalArgumentException("invalid card drawback");
            cards.add(new DungeonDeck.Card(rarity, positive, negative == -1 ? null : DungeonDeck.CardType.values()[negative], data.readUtf(64)));
        }
        return List.copyOf(cards);
    }
}
