package com.revilodev.avarice.dungeon;

import com.revilodev.avarice.dungeon.LoadoutModels.LoadoutOption;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;

public final class DungeonLoadoutMenu {
    private final DungeonDeck.RunState run;
    private final List<LoadoutOption> options;
    private final RandomSource random;

    private DungeonLoadoutMenu(DungeonDeck.RunState run, List<LoadoutOption> options, RandomSource random) {
        this.run = run;
        this.options = List.copyOf(options);
        this.random = random;
    }

    public static DungeonLoadoutMenu open(DungeonDeck.RunState run, RandomSource random) {
        if (run.phase() == DungeonDeck.Phase.SELECTING_LOADOUT && run.loadoutOptions().isEmpty()) DungeonDeck.rollLoadoutOptions(run, random);
        return new DungeonLoadoutMenu(run, run.loadoutOptions(), random);
    }

    public List<LoadoutOption> options() { return options; }

    public int randomButtonId() { return options.size(); }

    public boolean select(ServerPlayer player, int buttonId) {
        if (buttonId == randomButtonId()) {
            if (options.isEmpty()) return false;
            buttonId = random.nextInt(options.size());
        }
        return DungeonDeck.selectLoadout(run, player, buttonId, options, random);
    }

    public boolean selectRandom(ServerPlayer player, RandomSource random) {
        if (options.isEmpty()) return false;
        return select(player, options.size());
    }
}
