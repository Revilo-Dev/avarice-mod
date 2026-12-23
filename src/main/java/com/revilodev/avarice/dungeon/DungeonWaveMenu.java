package com.revilodev.avarice.dungeon;

import com.revilodev.avarice.dungeon.LoadoutModels.LoadoutOption;
import com.revilodev.avarice.registry.AvariceMenus;
import java.util.ArrayList;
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
import net.neoforged.neoforge.network.IContainerFactory;

public final class DungeonWaveMenu extends AbstractContainerMenu {
    public static final int STAGE_BOOSTER = 0;
    public static final int STAGE_LOADOUT = 2;

    private final int stage;
    private final int floor;
    private final boolean ownerCanSelect;
    private final long wallet;
    private final List<WaveOptionView> options;
    private final DungeonDeck.RunState serverState;
    private boolean reloading;
    private boolean purchased;

    public DungeonWaveMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf data) {
        super(AvariceMenus.DUNGEON_WAVE.get(), containerId);
        this.serverState = null;
        if (data == null) {
            stage = STAGE_LOADOUT;
            floor = 1;
            ownerCanSelect = false;
            wallet = 0;
            options = List.of();
            return;
        }
        stage = data.readVarInt();
        floor = data.readVarInt();
        ownerCanSelect = data.readBoolean();
        wallet = data.readVarLong();
        int count = data.readVarInt();
        ArrayList<WaveOptionView> views = new ArrayList<>(count);
        for (int index = 0; index < count; index++) views.add(readView(data, stage));
        options = List.copyOf(views);
    }

    private DungeonWaveMenu(int containerId, Inventory inventory, DungeonDeck.RunState state, int floor) {
        super(AvariceMenus.DUNGEON_WAVE.get(), containerId);
        this.serverState = state;
        this.stage = state.phase() == DungeonDeck.Phase.SELECTING_BOOSTER ? STAGE_BOOSTER : STAGE_LOADOUT;
        this.floor = floor;
        this.ownerCanSelect = stage == STAGE_BOOSTER
                ? inventory.player.getUUID().equals(state.ownerId())
                : state.participants().contains(inventory.player.getUUID())
                && !state.loadoutSelections().contains(inventory.player.getUUID());
        this.options = createViews(state, stage, (ServerPlayer) inventory.player, floor);
        wallet = com.revilodev.avarice.currency.Coins.balance((ServerPlayer) inventory.player);
        com.revilodev.avarice.network.Network.sendPlayerData((ServerPlayer) inventory.player,
                com.revilodev.avarice.persistence.PlayerDataStore.get(inventory.player.level().getServer()).getOrCreate(inventory.player.getUUID()));
    }

    public static MenuProvider provider(DungeonDeck.RunState state, int floor) {
        return new Provider(state, floor);
    }

    public static IContainerFactory<DungeonWaveMenu> clientFactory() {
        return DungeonWaveMenu::new;
    }

    public int stage() { return stage; }
    public int floor() { return floor; }
    public boolean ownerCanSelect() { return ownerCanSelect; }
    public long wallet() { return wallet; }
    public List<WaveOptionView> options() { return options; }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer serverPlayer) || serverState == null || !stillValid(player)) return false;
        DungeonRunManager manager = DungeonRunManager.get(serverPlayer.level().getServer());
        if (stage == STAGE_BOOSTER && purchased && id == -3 && serverPlayer.getUUID().equals(serverState.ownerId())) {
            manager.closeSelectionMenus(serverState);
            manager.openDeckMenus(serverState);
            return true;
        }
        if (stage == STAGE_BOOSTER && id == -2 && serverPlayer.getUUID().equals(serverState.ownerId())) {
            manager.openDeckMenus(serverState);
            return true;
        }
        if (stage == STAGE_LOADOUT) {
            if (id == -1 && com.revilodev.avarice.devtools.Debug.enabled(serverPlayer.createCommandSourceStack())
                    && serverState.loadoutSelections().isEmpty()) {
                if (reloading) return false;
                reloading = true;
                var server = serverPlayer.level().getServer();
                server.reloadResources(server.getPackRepository().getSelectedIds()).whenComplete((ignored, error) -> server.execute(() -> {
                    reloading = false;
                    if (error != null) { serverPlayer.sendSystemMessage(Component.literal("Loadout reload failed: " + error.getMessage())); return; }
                    if (!stillValid(serverPlayer) || !serverState.loadoutSelections().isEmpty()) return;
                    DungeonDeck.rollLoadoutOptions(serverState, serverPlayer.getRandom());
                    manager.closeSelectionMenus(serverState);
                    var active = manager.findActiveRun(serverPlayer.getUUID()).orElse(null);
                    if (active != null) manager.openSelectionMenus(active, serverState); else RespawnLoadouts.open(serverPlayer);
                }));
                return true;
            }
            if (!ownerCanSelect || serverState.loadoutOptions().isEmpty()) return false;
            int selected = id;
            if (selected < 0 || selected > serverState.loadoutOptions().size()) return false;
            if (!manager.selectLoadout(serverPlayer, selected)) return false;
            serverPlayer.closeContainer();
            DungeonRun run = manager.findActiveRun(serverPlayer.getUUID()).orElse(null);
            if (run != null && serverState.phase() == DungeonDeck.Phase.SELECTING_BOOSTER) {
                manager.openSelectionMenus(run, serverState);
            }
            return true;
        }
        if (stage == STAGE_BOOSTER && id >= 0 && id < serverState.boosterOptions().size()
                && !purchased && serverState.phase() == DungeonDeck.Phase.SELECTING_BOOSTER && serverPlayer.getUUID().equals(serverState.ownerId())) {
            var option = serverState.boosterOptions().get(id);
            if (!manager.selectBooster(serverPlayer, serverState, id)) {
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(serverPlayer,
                        new com.revilodev.avarice.network.BoosterDrawPayload(containerId, id, com.revilodev.avarice.currency.Coins.balance(serverPlayer), false, List.of(), List.of()));
                return false;
            }
            purchased = true;
            for (var participant : serverState.participants()) {
                var viewer = serverPlayer.level().getServer().getPlayerList().getPlayer(participant);
                if (viewer != null && viewer.containerMenu instanceof DungeonWaveMenu menu && menu.serverState == serverState) {
                    menu.purchased = true;
                    net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(viewer,
                            new com.revilodev.avarice.network.BoosterDrawPayload(menu.containerId, id, com.revilodev.avarice.currency.Coins.balance(viewer), true, serverState.hand(), option.cards()));
                }
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean stillValid(Player player) {
        if (serverState == null || !(player instanceof ServerPlayer serverPlayer)) return true;
        DungeonRun run = DungeonRunManager.get(serverPlayer.level().getServer()).findActiveRun(player.getUUID()).orElse(null);
        if (RespawnLoadouts.valid(serverPlayer, serverState)) return true;
        return run != null && serverState.participants().contains(player.getUUID())
                && ((stage == STAGE_LOADOUT && serverState.phase() == DungeonDeck.Phase.SELECTING_LOADOUT)
                || (stage == STAGE_BOOSTER && (serverState.phase() == DungeonDeck.Phase.SELECTING_BOOSTER || purchased && serverState.phase() == DungeonDeck.Phase.EDITING_DECK)));
    }

    public void writeClientData(RegistryFriendlyByteBuf data) {
        data.writeVarInt(stage);
        data.writeVarInt(floor);
        data.writeBoolean(ownerCanSelect);
        data.writeVarLong(wallet);
        data.writeVarInt(options.size());
        for (WaveOptionView view : options) writeView(data, view, stage);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }

    private static List<WaveOptionView> createViews(DungeonDeck.RunState state, int stage, ServerPlayer player, int floor) {
        if (stage == STAGE_BOOSTER) {
            return state.boosterOptions().stream().map(option -> new WaveOptionView(
                    option.title().getString(), option.description().getString(), option.difficulty(), option.cost(),
                    option.pulledCardCounts(), ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY,
                    ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, List.of(), List.of(), List.of(), List.of())).toList();
        }
        ArrayList<WaveOptionView> views = new ArrayList<>();
        for (LoadoutOption raw : state.loadoutOptions()) {
            LoadoutOption option = LoadoutPresetRegistry.preview(player, raw, floor);
            views.add(new WaveOptionView(
                option.title().getString(), option.description().getString(), 0, 0, new int[0],
                option.head(), option.chest(), option.legs(), option.feet(), option.primary(), option.secondary(), option.utility(), option.supplies(),
                option.armorDetails(), option.primaryDetails(), option.secondaryDetails()).withRatings(LoadoutRatings.of(LoadoutPresetRegistry.byId(option.loadoutId()).orElseThrow())));
        }
        views.add(new WaveOptionView("Random", "selects from all twelve loadouts", 0, 0, new int[0],
                ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, List.of(), List.of(), List.of(), List.of()));
        return List.copyOf(views);
    }

    private static void writeView(RegistryFriendlyByteBuf data, WaveOptionView view, int stage) {
        data.writeUtf(view.title(), 256);
        data.writeUtf(view.description(), 1024);
        data.writeVarInt(view.difficulty());
        data.writeVarInt(view.cost());
        if (stage == STAGE_BOOSTER) {
            data.writeVarInt(view.cardCounts().length);
            for (int count : view.cardCounts()) data.writeVarInt(count);
            return;
        }
        for (int rating : view.ratings()) data.writeVarInt(rating);
        writeStack(data, view.head());
        writeStack(data, view.chest());
        writeStack(data, view.legs());
        writeStack(data, view.feet());
        writeStack(data, view.primary());
        writeStack(data, view.secondary());
        writeStack(data, view.utility());
        data.writeVarInt(view.supplies().size());
        for (ItemStack supply : view.supplies()) writeStack(data, supply);
        writeDetails(data, view.armorDetails());
        writeDetails(data, view.primaryDetails());
        writeDetails(data, view.secondaryDetails());
    }

    private static WaveOptionView readView(RegistryFriendlyByteBuf data, int stage) {
        String title = data.readUtf(256);
        String description = data.readUtf(1024);
        int difficulty = data.readVarInt();
        int cost = data.readVarInt();
        if (stage == STAGE_BOOSTER) {
            int size = data.readVarInt();
            int[] counts = new int[size];
            for (int index = 0; index < size; index++) counts[index] = data.readVarInt();
            return new WaveOptionView(title, description, difficulty, cost, counts,
                    ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY,
                    ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, List.of(), List.of(), List.of(), List.of());
        }
        int[] ratings = new int[5];
        for (int index = 0; index < 5; index++) ratings[index] = data.readVarInt();
        ItemStack head = readStack(data);
        ItemStack chest = readStack(data);
        ItemStack legs = readStack(data);
        ItemStack feet = readStack(data);
        ItemStack primary = readStack(data);
        ItemStack secondary = readStack(data);
        ItemStack utility = readStack(data);
        int size = data.readVarInt();
        ArrayList<ItemStack> supplies = new ArrayList<>(size);
        for (int index = 0; index < size; index++) supplies.add(readStack(data));
        return new WaveOptionView(title, description, difficulty, cost, new int[0], head, chest, legs, feet, primary, secondary, utility, List.copyOf(supplies), readDetails(data), readDetails(data), readDetails(data)).withRatings(ratings);
    }

    private static void writeDetails(RegistryFriendlyByteBuf data, List<String> details) {
        data.writeVarInt(details.size());
        for (String detail : details) data.writeUtf(detail, 256);
    }

    private static List<String> readDetails(RegistryFriendlyByteBuf data) {
        int size = data.readVarInt();
        ArrayList<String> details = new ArrayList<>(size);
        for (int index = 0; index < size; index++) details.add(data.readUtf(256));
        return List.copyOf(details);
    }

    private static void writeStack(RegistryFriendlyByteBuf data, ItemStack stack) {
        boolean present = !stack.isEmpty();
        data.writeBoolean(present);
        if (present) ItemStack.STREAM_CODEC.encode(data, stack);
    }

    private static ItemStack readStack(RegistryFriendlyByteBuf data) {
        return data.readBoolean() ? ItemStack.STREAM_CODEC.decode(data) : ItemStack.EMPTY;
    }

    public record WaveOptionView(String title, String description, int difficulty, int cost, int[] cardCounts,
                                 ItemStack head, ItemStack chest, ItemStack legs, ItemStack feet,
                                 ItemStack primary, ItemStack secondary, ItemStack utility, List<ItemStack> supplies,
                                 List<String> armorDetails, List<String> primaryDetails, List<String> secondaryDetails, int[] ratings) {
        public WaveOptionView(String title, String description, int difficulty, int cost, int[] cardCounts,
                                 ItemStack head, ItemStack chest, ItemStack legs, ItemStack feet,
                                 ItemStack primary, ItemStack secondary, ItemStack utility, List<ItemStack> supplies,
                                 List<String> armorDetails, List<String> primaryDetails, List<String> secondaryDetails) {
            this(title, description, difficulty, cost, cardCounts, head, chest, legs, feet, primary, secondary, utility, supplies, armorDetails, primaryDetails, secondaryDetails, new int[5]);
        }
        public WaveOptionView withRatings(int[] values) {
            return new WaveOptionView(title, description, difficulty, cost, cardCounts, head, chest, legs, feet, primary, secondary, utility, supplies, armorDetails, primaryDetails, secondaryDetails, values);
        }
        @Override public int[] ratings() { return ratings.clone(); }
        public WaveOptionView {
            ratings = ratings.clone();
            cardCounts = cardCounts.clone();
            supplies = supplies.stream().map(ItemStack::copy).toList();
            armorDetails = List.copyOf(armorDetails);
            primaryDetails = List.copyOf(primaryDetails);
            secondaryDetails = List.copyOf(secondaryDetails);
        }
        @Override public int[] cardCounts() { return cardCounts.clone(); }
    }

    private static final class Provider implements MenuProvider, IMenuProviderExtension {
        private final DungeonDeck.RunState state;
        private final int floor;

        private Provider(DungeonDeck.RunState state, int floor) {
            this.state = state;
            this.floor = floor;
        }

        @Override public Component getDisplayName() { return Component.literal("Tower Selection"); }
        @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) { return new DungeonWaveMenu(id, inventory, state, floor); }
        @Override public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf data) { ((DungeonWaveMenu) menu).writeClientData(data); }
    }
}
