package com.revilodev.avarice.client;

import com.revilodev.avarice.network.DungeonModifiersPayload;
import java.util.List;

@net.neoforged.fml.common.EventBusSubscriber(modid = "avarice", value = net.neoforged.api.distmarker.Dist.CLIENT)
public final class DungeonModifiersClient {
    private static boolean active;
    private static int capacity;
    private static int deckSize;
    private static List<Integer> cardCounts = List.of();
    private static List<com.revilodev.avarice.dungeon.DungeonDeck.Card> cards = List.of();
    public static List<com.revilodev.avarice.dungeon.DungeonDeck.Card> cards() { return cards; }
    public static List<com.revilodev.avarice.dungeon.DungeonDeck.Effect> effects() { return com.revilodev.avarice.dungeon.DungeonDeck.effects(cards); }

    private DungeonModifiersClient() { }

    public static void apply(DungeonModifiersPayload payload) {
        active = payload.active();
        capacity = payload.capacity();
        deckSize = payload.deckSize();
        cardCounts = List.copyOf(payload.cardCounts());
        cards = payload.cards();
        bind();
    }

    @net.neoforged.bus.api.SubscribeEvent
    public static void tick(net.neoforged.neoforge.client.event.ClientTickEvent.Post event) { bind(); }

    private static void bind() {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        if (player != null) {
            var applied = player.level().dimension().equals(com.revilodev.avarice.world.AvariceDimensions.DUNGEON) ? cards : List.<com.revilodev.avarice.dungeon.DungeonDeck.Card>of();
            com.revilodev.avarice.dungeon.DeckEffects.bind(player.getData(net.revilodev.aura.abilities.AbilitiesAttachments.PLAYER_ABILITIES), applied, com.revilodev.avarice.dungeon.DungeonDeck.CardType.MASTERY);
            com.revilodev.avarice.dungeon.DeckEffects.bind(player.getData(net.revilodev.aura.skills.SkillsAttachments.PLAYER_SKILLS), applied, com.revilodev.avarice.dungeon.DungeonDeck.CardType.SKILLS);
        }
    }

    private static int count(com.revilodev.avarice.dungeon.DungeonDeck.CardType type) { return type.ordinal() < cardCounts.size() ? cardCounts.get(type.ordinal()) : 0; }

    public static boolean active() { return active; }
    public static int deckSize() { return deckSize; }
    public static int capacity() { return capacity; }
    public static List<Integer> cardCounts() { return cardCounts; }
}
