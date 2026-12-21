package com.revilodev.avarice.client;

import com.revilodev.avarice.network.DungeonModifiersPayload;
import java.util.List;

public final class DungeonModifiersClient {
    private static boolean active;
    private static int capacity;
    private static int deckSize;
    private static List<Integer> cardCounts = List.of();

    private DungeonModifiersClient() { }

    public static void apply(DungeonModifiersPayload payload) {
        active = payload.active();
        capacity = payload.capacity();
        deckSize = payload.deckSize();
        cardCounts = List.copyOf(payload.cardCounts());
        var player = net.minecraft.client.Minecraft.getInstance().player;
        if (player != null) {
            int mastery = count(com.revilodev.avarice.dungeon.DungeonDeck.CardType.MASTERY);
            int skills = count(com.revilodev.avarice.dungeon.DungeonDeck.CardType.SKILLS);
            com.revilodev.avarice.dungeon.DeckEffects.bind(player.getData(net.revilodev.aura.abilities.AbilitiesAttachments.PLAYER_ABILITIES), mastery);
            com.revilodev.avarice.dungeon.DeckEffects.bind(player.getData(net.revilodev.aura.skills.SkillsAttachments.PLAYER_SKILLS), skills);
        }
    }

    private static int count(com.revilodev.avarice.dungeon.DungeonDeck.CardType type) { return type.ordinal() < cardCounts.size() ? cardCounts.get(type.ordinal()) : 0; }

    public static boolean active() { return active; }
    public static int deckSize() { return deckSize; }
    public static int capacity() { return capacity; }
    public static List<Integer> cardCounts() { return cardCounts; }
}
