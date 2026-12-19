package com.revilodev.avarice.dungeon;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.server.level.ServerPlayer;
import com.revilodev.avarice.dungeon.LoadoutModels.LoadoutOption;

public final class DungeonDeck {
    public static final int NEGATIVE_CARD_COUNT = 5;
    private static final int BASE_CAPACITY = 12;

    private DungeonDeck() { }

    public enum Phase { SELECTING_BOOSTER, SELECTING_LOADOUT, ACTIVE }

    public enum CardType {
        ENEMY_HEALTH(true, 5, "Enemy Health", "Increases enemy maximum health"),
        ENEMY_DAMAGE(true, 5, "Enemy Damage", "Increases damage dealt by enemies"),
        ENEMY_QUANTITY(true, 10, "Enemy Quantity", "Adds more enemies to each wave"),
        ENEMY_SPEED(true, 3, "Enemy Speed", "Increases enemy movement speed"),
        ENEMY_LEECH(true, 1, "Enemy Leech", "Enemies heal from damage dealt"),
        COINS(false, 5, "Coins", "Increases Mythic Coins earned"),
        LOOT_QUANTITY(false, 5, "Loot Quantity", "Increases dungeon loot quantity"),
        LOOT_QUALITY(false, 5, "Loot Quality", "Improves dungeon loot quality"),
        XP(false, 3, "XP", "Increases dungeon XP earned"),
        ELITES(false, 5, "Elite Encounters", "Adds 5 percentage points to the elite spawn chance"),
        LOOT_CHANCE(false, 5, "Loot Chance", "Adds 5 percentage points to loot marker spawn chance");

        private final boolean negative;
        private final int percentPerCopy;
        private final String title;
        private final String description;

        CardType(boolean negative, int percentPerCopy, String title, String description) {
            this.negative = negative;
            this.percentPerCopy = percentPerCopy;
            this.title = title;
            this.description = description;
        }

        public boolean negative() { return negative; }
        public int percentPerCopy() { return percentPerCopy; }
        public String title() { return title; }
        public String description() { return description; }
    }

    public enum BoosterTier {
        BASIC("Basic", 1, 2, 1, 0),
        NORMAL("Normal", 2, 3, 2, 200),
        HARD("Hard", 3, 4, 2, 400),
        CHALLENGING("Challenging", 4, 5, 3, 650);

        private final String displayName;
        private final int difficulty;
        private final int negativeCards;
        private final int positiveCards;
        private final int cost;

        BoosterTier(String displayName, int difficulty, int negativeCards, int positiveCards, int cost) {
            this.displayName = displayName;
            this.difficulty = difficulty;
            this.negativeCards = negativeCards;
            this.positiveCards = positiveCards;
            this.cost = cost;
        }

        public String displayName() { return displayName; }
        public int difficulty() { return difficulty; }
        public int negativeCards() { return negativeCards; }
        public int positiveCards() { return positiveCards; }
        public int cost() { return cost; }
    }

    public record BoosterOption(Component title, Component description, int difficulty, int[] pulledCardCounts, int cost) {
        public BoosterOption {
            pulledCardCounts = Arrays.copyOf(pulledCardCounts, pulledCardCounts.length);
        }

        @Override
        public int[] pulledCardCounts() { return Arrays.copyOf(pulledCardCounts, pulledCardCounts.length); }

        public int cardCount() { return Arrays.stream(pulledCardCounts).map(count -> Math.max(0, count)).sum(); }

        public static BoosterOption random(RandomSource random, BoosterTier tier, int bonusRewardCards) {
            int[] pulledCards = new int[CardType.values().length];
            addRandomCards(pulledCards, random, 0, NEGATIVE_CARD_COUNT, tier.negativeCards());
            int positiveCards = tier.positiveCards() + Math.max(0, bonusRewardCards);
            addRandomCards(pulledCards, random, NEGATIVE_CARD_COUNT, pulledCards.length, positiveCards);
            return new BoosterOption(Component.literal(tier.displayName()), Component.literal((tier.negativeCards() + positiveCards) + " cards\n" + tier.negativeCards() + " enemy buffs\n" + positiveCards + " reward buffs"), tier.difficulty(), pulledCards, tier.cost());
        }
    }

    public record Modifiers(double enemyCountMultiplier, double healthMultiplier, double damageMultiplier, double speedMultiplier, double mobLeechPercent, double coinBonusModifier, double quantityBonusModifier, double rarityBonusModifier, double levelMultiplier) {
        public static Modifiers empty() { return new Modifiers(1.0D, 1.0D, 1.0D, 1.0D, 0.0D, 0.0D, 0.0D, 0.0D, 1.0D); }
    }

    public static final class RunState {
        private final UUID ownerId;
        private final Set<UUID> participants;
        private final Map<UUID, Integer> participantLevels = new HashMap<>();
        private final Set<UUID> loadoutSelections = new HashSet<>();
        private final Map<UUID, String> activeLoadouts = new LinkedHashMap<>();
        private int[] deckCardCounts = new int[CardType.values().length];
        private List<BoosterOption> boosterOptions = List.of();
        private List<LoadoutOption> loadoutOptions = List.of();
        private Phase phase = Phase.SELECTING_LOADOUT;
        private int bonusBoosterCards;
        private Modifiers modifiers = Modifiers.empty();

        public RunState(UUID ownerId, Set<UUID> participants) {
            if (!participants.contains(ownerId)) throw new IllegalArgumentException("owner must participate in the run");
            this.ownerId = ownerId;
            this.participants = new HashSet<>(participants);
        }

        public UUID ownerId() { return ownerId; }
        public Set<UUID> participants() { return Set.copyOf(participants); }
        public Set<UUID> loadoutSelections() { return Set.copyOf(loadoutSelections); }
        public Map<UUID, String> activeLoadouts() { return Map.copyOf(activeLoadouts); }
        public List<LoadoutOption> loadoutOptions() { return loadoutOptions; }
        public List<BoosterOption> boosterOptions() { return boosterOptions; }
        public Phase phase() { return phase; }
        public int[] deckCardCounts() { return Arrays.copyOf(deckCardCounts, deckCardCounts.length); }
        public Modifiers modifiers() { return modifiers; }
        public int bonusBoosterCards() { return bonusBoosterCards; }
        public void setBonusBoosterCards(int amount) { bonusBoosterCards = Math.max(0, amount); }
        public void setParticipantLevel(UUID playerId, int level) { if (participants.contains(playerId)) participantLevels.put(playerId, Math.max(1, level)); }
        public void addParticipant(UUID playerId) { participants.add(playerId); }
        public void removeParticipant(UUID playerId) { if (!playerId.equals(ownerId)) { participants.remove(playerId); participantLevels.remove(playerId); loadoutSelections.remove(playerId); activeLoadouts.remove(playerId); } }
        public int averageParticipantLevel() { return (int) Math.round(participants.stream().mapToInt(id -> participantLevels.getOrDefault(id, 1)).average().orElse(1.0D)); }
        private void setBoosterOptions(List<BoosterOption> options) { boosterOptions = List.copyOf(options); phase = Phase.SELECTING_BOOSTER; }
        private void setLoadoutOptions(List<LoadoutOption> options) { loadoutOptions = List.copyOf(options); phase = Phase.SELECTING_LOADOUT; }
        private void setPhase(Phase phase) { this.phase = phase; }
        private void addSelection(UUID playerId) { loadoutSelections.add(playerId); }
        private void addLoadout(UUID playerId, String loadoutId) { activeLoadouts.put(playerId, loadoutId); }
        private void addCards(int[] cards) { for (int index = 0; index < deckCardCounts.length; index++) deckCardCounts[index] += index < cards.length ? Math.max(0, cards[index]) : 0; }
        private void setModifiers(Modifiers modifiers) { this.modifiers = modifiers; }
    }

    public static void rollBoosterOptions(RunState run, RandomSource random) {
        List<BoosterOption> rolled = Arrays.stream(BoosterTier.values()).map(tier -> BoosterOption.random(random, tier, run.bonusBoosterCards())).toList();
        run.setBonusBoosterCards(0);
        run.setBoosterOptions(rolled);
    }

    public static void enterFloor(RunState run, int floor, RandomSource random) {
        if (floor > 1 && run.phase() == Phase.ACTIVE) rollBoosterOptions(run, random);
    }

    public static void startRun(RunState run, RandomSource random) {
        run.loadoutSelections.clear();
        run.activeLoadouts.clear();
        run.setLoadoutOptions(LoadoutPresetRegistry.rollOptions(random));
    }

    public static void rollLoadoutOptions(RunState run, RandomSource random) {
        run.setLoadoutOptions(LoadoutPresetRegistry.rollOptions(random));
    }

    public static boolean applyBooster(RunState run, BoosterOption option) {
        if (!canApplyBooster(run, option)) return false;
        run.addCards(option.pulledCardCounts());
        rebuildDeckModifiers(run);
        run.setPhase(Phase.ACTIVE);
        return true;
    }

    public static boolean canApplyBooster(RunState run, BoosterOption option) {
        return run.phase() == Phase.SELECTING_BOOSTER && deckCardCount(run) + option.cardCount() <= deckCapacity(run);
    }

    public static int deckCapacity(RunState run) { return BASE_CAPACITY + Math.max(0, run.averageParticipantLevel() / 2); }

    public static int deckCardCount(RunState run) { return Arrays.stream(run.deckCardCounts).map(count -> Math.max(0, count)).sum(); }

    public static void beginLoadoutSelection(RunState run) { run.setPhase(Phase.SELECTING_LOADOUT); }

    public static void resumeActiveRun(RunState run) { run.setPhase(Phase.ACTIVE); }

    public static boolean selectLoadout(RunState run, ServerPlayer player, int optionId, List<LoadoutOption> options) {
        return selectLoadout(run, player, optionId, options, RandomSource.create());
    }

    public static boolean selectLoadout(RunState run, ServerPlayer player, int optionId, List<LoadoutOption> options, RandomSource random) {
        UUID playerId = player.getUUID();
        if (run.phase() != Phase.SELECTING_LOADOUT || !run.participants.contains(playerId) || run.loadoutSelections.contains(playerId) || optionId < 0 || optionId >= run.loadoutOptions.size()) return false;
        LoadoutOption option = run.loadoutOptions.get(optionId);
        LoadoutPresetRegistry.grant(player, option);
        run.addSelection(playerId);
        run.addLoadout(playerId, option.loadoutId());
        if (run.loadoutSelections.containsAll(run.participants)) rollBoosterOptions(run, random);
        return true;
    }

    public static boolean selectRetainedLoadout(RunState run, UUID playerId, String loadoutId, RandomSource random) {
        if (run.phase() != Phase.SELECTING_LOADOUT || !run.participants.contains(playerId)
                || run.loadoutSelections.contains(playerId) || LoadoutPresetRegistry.byId(loadoutId).isEmpty()) return false;
        run.addSelection(playerId);
        run.addLoadout(playerId, loadoutId);
        if (run.loadoutSelections.containsAll(run.participants)) rollBoosterOptions(run, random);
        return true;
    }

    public static void rebuildDeckModifiers(RunState run) {
        double enemyCount = 1.0D, health = 1.0D, damage = 1.0D, speed = 1.0D, leech = 0.0D, coins = 0.0D, quantity = 0.0D, rarity = 0.0D, xp = 1.0D;
        for (CardType type : CardType.values()) {
            double amount = type.percentPerCopy() * run.deckCardCounts[type.ordinal()] / 100.0D;
            switch (type) {
                case ENEMY_HEALTH -> health += amount;
                case ENEMY_DAMAGE -> damage += amount;
                case ENEMY_QUANTITY -> enemyCount += amount;
                case ENEMY_SPEED -> speed += amount;
                case ENEMY_LEECH -> leech += amount;
                case COINS -> coins += amount;
                case LOOT_QUANTITY -> quantity += amount;
                case LOOT_QUALITY -> rarity += amount;
                case XP -> xp += amount;
                case ELITES, LOOT_CHANCE -> { }
            }
        }
        run.setModifiers(new Modifiers(enemyCount, health, damage, speed, leech, coins, quantity, rarity, xp));
    }

    private static void addRandomCards(int[] pulledCards, RandomSource random, int startInclusive, int endExclusive, int amount) {
        int poolSize = Math.max(1, endExclusive - startInclusive);
        for (int index = 0; index < amount; index++) pulledCards[startInclusive + random.nextInt(poolSize)]++;
    }
}
