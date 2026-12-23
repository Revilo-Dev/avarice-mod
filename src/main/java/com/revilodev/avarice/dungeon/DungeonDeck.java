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


    private DungeonDeck() { }

    public enum Phase { SELECTING_BOOSTER, SELECTING_LOADOUT, EDITING_DECK, ACTIVE }

    public enum Rarity { COMMON, UNCOMMON, RARE, EPIC, LEGENDARY }

    public record Card(Rarity rarity, CardType positive, CardType negative, String target) {
        public Card(Rarity rarity, CardType positive, CardType negative) { this(rarity, positive, negative, ""); }
        public static final com.mojang.serialization.Codec<Card> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.create(i -> i.group(
                com.mojang.serialization.Codec.STRING.xmap(Rarity::valueOf, Rarity::name).fieldOf("rarity").forGetter(Card::rarity),
                com.mojang.serialization.Codec.STRING.xmap(CardType::valueOf, CardType::name).fieldOf("positive").forGetter(Card::positive),
                com.mojang.serialization.Codec.STRING.xmap(CardType::valueOf, CardType::name).optionalFieldOf("negative").forGetter(card -> java.util.Optional.ofNullable(card.negative())),
                com.mojang.serialization.Codec.STRING.optionalFieldOf("target", "").forGetter(Card::target)
        ).apply(i, (rarity, positive, negative, target) -> new Card(rarity, positive, negative.orElse(null), target)));
        public Card {
            if (rarity == null || positive == null || positive.negative()
                    || (rarity == Rarity.LEGENDARY ? negative != null : negative == null || !negative.negative()))
                throw new IllegalArgumentException("invalid card effects");
            if (negative == CardType.LOOT_QUANTITY_LOSS && positive != CardType.LOOT_QUALITY
                    || (negative == CardType.LOOT_QUALITY_LOSS || negative == CardType.TREASURE_ROOM_LOSS) && positive != CardType.LOOT_QUANTITY)
                throw new IllegalArgumentException("loot drawbacks require an alternative loot benefit");
            if (positive.legendaryOnly() && rarity != Rarity.LEGENDARY) throw new IllegalArgumentException("legendary effects require legendary rarity");
            if (positive == CardType.SKILLS) target = net.revilodev.aura.skills.SkillId.valueOf(target == null || target.isBlank() ? "STRENGTH" : target).name();
            else if (positive == CardType.MASTERY) target = net.revilodev.aura.abilities.AbilityId.valueOf(target == null || target.isBlank() ? "FIRE" : target).name();
            else target = "";
        }
        public int strength() { return rarity.ordinal() + 1; }
        public String effectText(CardType type) {
            return DungeonDeck.effectText(type, type == positive ? target : "", amount(type));
        }
        public int amount(CardType type) { return (type.legendaryOnly() || type.flat() ? 1 : strength()) * (type == positive && negative != null && negative.economyLoss() ? 2 : 1); }
    }

    public static String effectText(CardType type, String target, int copies) {
        String title = type == CardType.SKILLS ? net.revilodev.aura.skills.SkillId.valueOf(target).title()
                : type == CardType.MASTERY ? net.revilodev.aura.abilities.AbilityId.valueOf(target).title() : type.title();
        return (type.economyLoss() || type.percentPerCopy() < 0 ? "-" : "+") + copies * Math.abs(type.percentPerCopy()) + (type.flat() ? " " : "% ") + title;
    }
    public record Effect(CardType type, String target, int copies) { public String text() { return effectText(type, target, copies); } }
    public static List<Effect> effects(List<Card> cards) {
        var totals = new LinkedHashMap<String, Effect>();
        for (var card : cards) for (var type : new CardType[]{card.positive(), card.negative()}) {
            if (type == null) continue;
            String target = type == card.positive() ? card.target() : "";
            String key = type.name() + ":" + target;
            var previous = totals.get(key);
            totals.put(key, new Effect(type, target, card.amount(type) + (previous == null ? 0 : previous.copies())));
        }
        return List.copyOf(totals.values());
    }
    public static String target(RandomSource random, CardType positive) {
        if (positive == CardType.SKILLS) { var values = net.revilodev.aura.skills.SkillId.values(); return values[random.nextInt(values.length)].name(); }
        if (positive == CardType.MASTERY) {
            var values = Arrays.stream(net.revilodev.aura.abilities.AbilityId.values()).filter(id -> id.type() == net.revilodev.aura.abilities.AbilityNodeType.CORE).toList();
            return values.get(random.nextInt(values.size())).name();
        }
        return "";
    }

    public record Snapshot(UUID runId, List<Card> hand, List<Card> cards, Map<String, String> loadouts, Phase phase, boolean preparingFloor, int pendingFloor) {
        public static final com.mojang.serialization.Codec<Snapshot> CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.create(i -> i.group(
                com.mojang.serialization.Codec.STRING.xmap(UUID::fromString, UUID::toString).fieldOf("run").forGetter(Snapshot::runId),
                Card.CODEC.listOf().fieldOf("hand").forGetter(Snapshot::hand),
                Card.CODEC.listOf().fieldOf("cards").forGetter(Snapshot::cards),
                com.mojang.serialization.Codec.unboundedMap(com.mojang.serialization.Codec.STRING, com.mojang.serialization.Codec.STRING).fieldOf("loadouts").forGetter(Snapshot::loadouts),
                com.mojang.serialization.Codec.STRING.xmap(Phase::valueOf, Phase::name).fieldOf("phase").forGetter(Snapshot::phase),
                com.mojang.serialization.Codec.BOOL.fieldOf("preparing_floor").forGetter(Snapshot::preparingFloor),
                com.mojang.serialization.Codec.intRange(0, 100).optionalFieldOf("pending_floor", 0).forGetter(Snapshot::pendingFloor)
        ).apply(i, Snapshot::new));
        public Snapshot {
            hand = List.copyOf(hand);
            cards = List.copyOf(cards);
            loadouts = Map.copyOf(loadouts);
            if (hand.size() + cards.size() > 512) throw new IllegalArgumentException("too many saved cards");
        }
    }

    public static Snapshot snapshot(UUID runId, RunState run) {
        var loadouts = new LinkedHashMap<String, String>();
        run.activeLoadouts.forEach((id, loadout) -> loadouts.put(id.toString(), loadout));
        return new Snapshot(runId, run.hand(), run.cards(), loadouts, run.phase(), run.preparingFloor, run.pendingFloor);
    }

    public static void restore(RunState run, Snapshot snapshot, RandomSource random) {
        run.hand.clear(); run.hand.addAll(snapshot.hand()); sortHand(run);
        run.cards.clear(); run.cards.addAll(snapshot.cards());
        snapshot.loadouts().forEach((id, loadout) -> {
            UUID player = UUID.fromString(id);
            if (run.participants.contains(player)) { run.activeLoadouts.put(player, loadout); run.loadoutSelections.add(player); }
        });
        run.phase = snapshot.phase();
        run.preparingFloor = snapshot.preparingFloor();
        run.pendingFloor = snapshot.pendingFloor();
        refreshCards(run);
        if (run.phase == Phase.SELECTING_BOOSTER) rollBoosterOptions(run, random);
        if (run.phase == Phase.SELECTING_LOADOUT) rollLoadoutOptions(run, random);
    }

    public static Card pullCard(RandomSource random, Rarity rarity) {
        var positives = Arrays.stream(CardType.values()).filter(type -> !type.negative() && type != CardType.COINS && type != CardType.LOOT_CHANCE && type.legendaryOnly() == (rarity == Rarity.LEGENDARY)).toList();
        var negatives = Arrays.stream(CardType.values()).filter(CardType::negative).toList();
        var negative = rarity == Rarity.LEGENDARY ? null : negatives.get(random.nextInt(negatives.size()));
        var positive = positives.get(random.nextInt(positives.size()));
        if (negative == CardType.LOOT_QUANTITY_LOSS) positive = CardType.LOOT_QUALITY;
        if (negative == CardType.LOOT_QUALITY_LOSS || negative == CardType.TREASURE_ROOM_LOSS) positive = CardType.LOOT_QUANTITY;
        return new Card(rarity, positive, negative, target(random, positive));
    }

    public enum CardType {
        ENEMY_HEALTH(true, 5, "Enemy Health", "Increases enemy maximum health"),
        ENEMY_DAMAGE(true, 5, "Enemy Damage", "Increases damage dealt by enemies"),
        ENEMY_QUANTITY(true, 10, "Enemy Quantity", "Adds more enemies to each wave"),
        ENEMY_SPEED(true, 3, "Enemy Speed", "Increases enemy movement speed"),
        ENEMY_LEECH(true, 1, "Enemy Leech", "Enemies heal from damage dealt"),
        COINS(false, 5, "Coins", "Increases Coins earned"),
        LOOT_QUANTITY(false, 5, "Loot Quantity", "Increases tower loot quantity"),
        LOOT_QUALITY(false, 5, "Loot Rarity", "Improves tower loot rarity"),
        XP(false, 3, "XP", "Increases tower XP earned"),
        ELITES(true, 5, "Elite Encounters", "Adds percentage points to elite spawn chance"),
        LOOT_CHANCE(false, 5, "Loot Chance", "Adds percentage points to loot marker spawn chance"),
        FIRE_RESISTANCE(false, 5, "Fire resistance", "Reduces fire damage"),
        RESISTANCE(false, 3, "Resistance", "Reduces incoming damage"),
        PROJECTILE_RESISTANCE(false, 5, "Projectile resistance", "Reduces projectile damage"),
        BLAST_RESISTANCE(false, 5, "Blast resistance", "Reduces explosion damage"),
        PLAYER_HEALTH(false, 5, "Health", "Increases maximum health"),
        PLAYER_DAMAGE(false, 5, "Damage", "Increases outgoing damage"),
        SOUL_AFFINITY(false, 5, "Soul affinity", "Increases souls gained"),
        REGENERATION(false, 1, "Regeneration", "Heals a percentage of maximum health every five seconds"),
        MASTERY(false, 1, "Ability mastery", "Adds one to a specific existing ability mastery"),
        SKILLS(false, 1, "Skill", "Adds one to a specific skill"),
        WEAPON_CHANCE(false, 5, "Weapon chance", "Improves weapon loot chance"),
        RUNE_CHANCE(false, 5, "Rune chance", "Improves rune loot chance"),
        MOB_WEAPONRY(true, 5, "Mob weaponry", "Improves enemy weapon chance"),
        TREASURE_ROOMS(false, 1, "Treasure rooms", "Adds one treasure room to the next generated floor"),
        LOOT_QUANTITY_LOSS(true, 5, "Loot Quantity", "Reduces tower loot quantity"),
        LOOT_QUALITY_LOSS(true, 5, "Loot Rarity", "Reduces tower loot rarity"),
        TREASURE_ROOM_LOSS(true, 1, "Treasure room", "Removes one treasure room from the next floor"),
        METALS_CHANCE(false, 5, "Metals chance", "Improves metal resource drop chance without unlocking later tiers"),
        EXTRA_CRATES(false, 5, "Lootboxes per POI", "Adds five loot crates to each loot POI"),
        LESS_MOB_HEALTH(false, -10, "Enemy Health", "Reduces enemy health"),
        EXTRA_DROPS(false, 2, "Loot drops", "Adds two item drops to each crate"),
        LESS_MOB_WEAPONS(false, -50, "Mob weaponry", "Halves mob weapon chance"),
        LEGENDARY_HEALTH(false, 20, "Health", "Increases maximum health by twenty percent"),
        LESS_MOB_SPEED(false, -10, "Enemy Speed", "Reduces enemy speed"),
        LESS_MOB_DAMAGE(false, -5, "Enemy Damage", "Reduces enemy damage");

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
        public boolean economyLoss() { return this == LOOT_QUANTITY_LOSS || this == LOOT_QUALITY_LOSS || this == TREASURE_ROOM_LOSS; }
        public boolean legendaryOnly() { return ordinal() >= EXTRA_CRATES.ordinal(); }
        public boolean flat() { return this == EXTRA_CRATES || this == EXTRA_DROPS || this == MASTERY || this == SKILLS || this == TREASURE_ROOMS || this == TREASURE_ROOM_LOSS; }
        public String icon() {
            return switch (this) {
                case ENEMY_HEALTH -> "stone_skin";
                case ENEMY_DAMAGE -> "nether_damage";
                case ENEMY_QUANTITY -> "multishot";
                case ENEMY_SPEED -> "soul_speed";
                case ENEMY_LEECH -> "leeching_chance";
                case COINS -> "fortune";
                case LOOT_QUANTITY, LOOT_QUANTITY_LOSS -> "looting";
                case LOOT_QUALITY, LOOT_QUALITY_LOSS -> "luck_of_the_sea";
                case XP -> "mystical_enlightenment";
                case ELITES -> "aegis";
                case LOOT_CHANCE -> "bonus_chance";
                case FIRE_RESISTANCE -> "fire_resistance";
                case RESISTANCE -> "resistance";
                case PROJECTILE_RESISTANCE -> "projectile_resistance";
                case BLAST_RESISTANCE -> "blast_resistance";
                case PLAYER_HEALTH -> "health";
                case PLAYER_DAMAGE -> "attack_damage";
                case SOUL_AFFINITY -> "soul_siphoner";
                case REGENERATION -> "renewal";
                case MASTERY -> "power";
                case SKILLS -> "capacity";
                case WEAPON_CHANCE -> "sweeping_range";
                case RUNE_CHANCE -> "catalysis";
                case METALS_CHANCE -> "metals_chance";
                case EXTRA_CRATES, EXTRA_DROPS -> "looting";
                case LESS_MOB_HEALTH -> "stone_skin";
                case LESS_MOB_WEAPONS -> "breach";
                case LEGENDARY_HEALTH -> "health";
                case LESS_MOB_SPEED -> "soul_speed";
                case LESS_MOB_DAMAGE -> "nether_damage";
                case MOB_WEAPONRY -> "breach";
                case TREASURE_ROOMS, TREASURE_ROOM_LOSS -> "fortune";
            };
        }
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

    public record BoosterOption(Component title, Component description, int difficulty, int[] pulledCardCounts, int cost, List<Card> cards) {
        public BoosterOption {
            pulledCardCounts = Arrays.copyOf(pulledCardCounts, pulledCardCounts.length);
            cards = List.copyOf(cards);
        }

        @Override
        public int[] pulledCardCounts() { return Arrays.copyOf(pulledCardCounts, pulledCardCounts.length); }

        public int cardCount() { return cards.size(); }

        public static BoosterOption random(RandomSource random, BoosterTier tier, int bonusRewardCards) {
            return random(random, tier, bonusRewardCards, 1);
        }
        public static BoosterOption random(RandomSource random, BoosterTier tier, int bonusRewardCards, int floor) {
            int[] pulledCards = new int[CardType.values().length];
            int positiveCards = tier.positiveCards() + Math.max(0, bonusRewardCards);
            var cards = new java.util.ArrayList<Card>();
            for (int index = 0; index < tier.negativeCards() + positiveCards; index++) {
                var rarity = DeckRules.rollRarity(random, floor);
                var card = pullCard(random, rarity);
                cards.add(card);
                pulledCards[card.positive().ordinal()]++;
            }
            return new BoosterOption(Component.literal(tier.displayName()), Component.literal(cards.size() + " Cards"), tier.difficulty(), pulledCards, tier.cost(), cards);
        }
    }

    public record Modifiers(double enemyCountMultiplier, double healthMultiplier, double damageMultiplier, double speedMultiplier, double mobLeechPercent, double coinBonusModifier, double quantityBonusModifier, double rarityBonusModifier, double levelMultiplier) {
        public static Modifiers empty() { return new Modifiers(1.0D, 1.0D, 1.0D, 1.0D, 0.0D, 0.0D, 0.0D, 0.0D, 1.0D); }
    }

    public static final class RunState {
        private UUID ownerId;
        private final Set<UUID> participants;
        private final Map<UUID, Integer> participantLevels = new HashMap<>();
        private final Set<UUID> loadoutSelections = new HashSet<>();
        private final Map<UUID, String> activeLoadouts = new LinkedHashMap<>();
        private int[] deckCardCounts = new int[CardType.values().length];
        private final java.util.ArrayList<Card> hand = new java.util.ArrayList<>();
        private final java.util.ArrayList<Card> cards = new java.util.ArrayList<>();
        private List<BoosterOption> boosterOptions = List.of();
        private List<LoadoutOption> loadoutOptions = List.of();
        private Phase phase = Phase.SELECTING_LOADOUT;
        private int bonusBoosterCards;
        private boolean preparingFloor;
        private int pendingFloor;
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
        public boolean preparingFloor() { return preparingFloor; }
        public int pendingFloor() { return pendingFloor; }
        public List<Card> hand() { return List.copyOf(hand); }
        public List<Card> cards() { return List.copyOf(cards); }
        public int[] deckCardCounts() { return Arrays.copyOf(deckCardCounts, deckCardCounts.length); }
        public Modifiers modifiers() { return modifiers; }
        public int bonusBoosterCards() { return bonusBoosterCards; }
        public void setBonusBoosterCards(int amount) { bonusBoosterCards = Math.max(0, amount); }
        public void setParticipantLevel(UUID playerId, int level) { if (participants.contains(playerId)) participantLevels.put(playerId, Math.max(1, level)); }
        public void addParticipant(UUID playerId) { participants.add(playerId); }
        public void setOwner(UUID playerId) { if (participants.contains(playerId)) ownerId = playerId; }
        public void equipParticipant(UUID playerId, String loadoutId) {
            if (!participants.contains(playerId)) return;
            activeLoadouts.put(playerId, loadoutId);
            loadoutSelections.add(playerId);
        }
        public void removeParticipant(UUID playerId) {
            if (participants.size() <= 1) return;
            participants.remove(playerId); participantLevels.remove(playerId); loadoutSelections.remove(playerId); activeLoadouts.remove(playerId);
            if (playerId.equals(ownerId)) ownerId = participants.stream().min(java.util.Comparator.naturalOrder()).orElseThrow();
        }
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
        run.preparingFloor = true;
        List<BoosterOption> rolled = Arrays.stream(BoosterTier.values()).map(tier -> BoosterOption.random(random, tier, run.bonusBoosterCards(), Math.max(1, run.pendingFloor))).toList();
        run.setBonusBoosterCards(0);
        run.setBoosterOptions(rolled);
    }

    public static void prepareFloor(RunState run, int floor, RandomSource random) {
        if (floor < 1 || floor > 100) throw new IllegalArgumentException("invalid pending floor");
        if (run.phase() == Phase.ACTIVE) {
            run.pendingFloor = floor;
            rollBoosterOptions(run, random);
        }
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
        run.hand.addAll(option.cards());
        sortHand(run);
        run.setPhase(Phase.EDITING_DECK);
        return true;
    }

    public static boolean canApplyBooster(RunState run, BoosterOption option) {
        return run.phase() == Phase.SELECTING_BOOSTER && run.hand.size() + run.cards.size() + Math.max(3, option.cardCount()) <= 512;
    }

    public static boolean moveCard(RunState run, boolean fromHand, int index) {
        var source = fromHand ? run.hand : run.cards;
        if (index < 0 || index >= source.size() || (fromHand && run.cards.size() >= deckCapacity(run))) return false;
        (fromHand ? run.cards : run.hand).add(source.remove(index));
        sortHand(run);
        refreshCards(run);
        return true;
    }

    public static boolean discardCard(RunState run, int index) {
        if (index < 0 || index >= run.hand.size()) return false;
        run.hand.remove(index);
        return true;
    }

    public static void addCard(RunState run, Card card) {
        if (run.hand.size() + run.cards.size() >= 512) throw new IllegalStateException("hand is full");
        run.hand.add(card);
        sortHand(run);
    }

    private static void sortHand(RunState run) { run.hand.sort(java.util.Comparator.comparing(Card::rarity).reversed()); }

    public static boolean placeCard(RunState run, boolean fromHand, int source, int target) {
        var cards = fromHand ? run.hand : run.cards;
        if (source < 0 || source >= cards.size() || target < 0 || target > run.cards.size()
                || fromHand && run.cards.size() >= deckCapacity(run)) return false;
        var card = cards.remove(source);
        if (!fromHand && source < target) target--;
        run.cards.add(target, card);
        refreshCards(run);
        return true;
    }

    public static void retryFloor(RunState run, int floor) { run.preparingFloor = true; run.pendingFloor = floor; run.phase = Phase.EDITING_DECK; }

    public static void editDeck(RunState run) { run.setPhase(Phase.EDITING_DECK); }

    private static void refreshCards(RunState run) {
        Arrays.fill(run.deckCardCounts, 0);
        for (Card card : run.cards) {
            run.deckCardCounts[card.positive().ordinal()] += card.amount(card.positive());
            if (card.negative() != null) run.deckCardCounts[card.negative().ordinal()] += card.amount(card.negative());
        }
        rebuildDeckModifiers(run);
    }

    public static int deckCapacity(RunState run) { return capacityForLevel(run.averageParticipantLevel()); }

    public static int capacityForLevel(int level) { return DeckRules.capacity(level); }

    public static int deckCardCount(RunState run) { return run.cards.size(); }

    public static void beginLoadoutSelection(RunState run) { run.setPhase(Phase.SELECTING_LOADOUT); }

    public static void resumeActiveRun(RunState run) { run.preparingFloor = false; run.pendingFloor = 0; run.setPhase(Phase.ACTIVE); }

    public static boolean selectLoadout(RunState run, ServerPlayer player, int optionId, List<LoadoutOption> options) {
        return selectLoadout(run, player, optionId, options, RandomSource.create());
    }

    public static boolean selectLoadout(RunState run, ServerPlayer player, int optionId, List<LoadoutOption> options, RandomSource random) {
        UUID playerId = player.getUUID();
        if (run.phase() != Phase.SELECTING_LOADOUT || !run.participants.contains(playerId) || run.loadoutSelections.contains(playerId) || run.loadoutOptions.isEmpty() || optionId < 0 || optionId > run.loadoutOptions.size()) return false;
        LoadoutOption option = optionId == run.loadoutOptions.size()
                ? LoadoutPresetRegistry.buildOption(LoadoutPresetRegistry.random(random), random)
                : run.loadoutOptions.get(optionId);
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
                case ENEMY_HEALTH, LESS_MOB_HEALTH -> health += amount;
                case ENEMY_DAMAGE, LESS_MOB_DAMAGE -> damage += amount;
                case ENEMY_QUANTITY -> enemyCount += amount;
                case ENEMY_SPEED, LESS_MOB_SPEED -> speed += amount;
                case ENEMY_LEECH -> leech += amount;
                case COINS -> coins += amount;
                case LOOT_QUANTITY -> quantity += amount;
                case LOOT_QUALITY -> rarity += amount;
                case LOOT_QUANTITY_LOSS -> quantity -= amount;
                case LOOT_QUALITY_LOSS -> rarity -= amount;
                case XP -> xp += amount;
                default -> { }
            }
        }
        run.setModifiers(new Modifiers(enemyCount, Math.max(.1, health), Math.max(.1, damage), Math.max(.1, speed), leech, coins, quantity, rarity, xp));
    }

    private static void addRandomCards(int[] pulledCards, RandomSource random, int startInclusive, int endExclusive, int amount) {
        int poolSize = Math.max(1, endExclusive - startInclusive);
        for (int index = 0; index < amount; index++) pulledCards[startInclusive + random.nextInt(poolSize)]++;
    }
}
