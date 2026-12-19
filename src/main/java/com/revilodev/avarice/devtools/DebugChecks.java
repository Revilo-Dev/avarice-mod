package com.revilodev.avarice.devtools;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.*;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import com.revilodev.avarice.knowledge.*;

public final class DebugChecks {
    private DebugChecks() { }
    public static void check(GameTestHelper helper) {
        var level = helper.getLevel();
        var dispatcher = new CommandDispatcher<CommandSourceStack>();
        Debug.commands(new net.neoforged.neoforge.event.RegisterCommandsEvent(dispatcher, Commands.CommandSelection.ALL,
                CommandBuildContext.simple(level.registryAccess(), net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS)));
        var player = (ServerPlayer)helper.makeMockServerPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var source = level.getServer().createCommandSourceStack().withEntity(player);
        try {
            if (dispatcher.execute("avarice debug enable false", source) != 1) throw new IllegalStateException("debug disable failed");
            boolean rejected = false;
            try { dispatcher.execute("avarice debug knowledge points 10", source); } catch (Exception expected) { rejected = true; }
            if (!rejected) throw new IllegalStateException("debug commands worked while disabled");
            dispatcher.execute("avarice debug enable", source);
            dispatcher.execute("avarice debug knowledge reset", source);
            dispatcher.execute("avarice debug knowledge points 7", source);
            if (KnowledgeData.get(player).progress(player).points() != 7) throw new IllegalStateException("points command failed");
            dispatcher.execute("avarice debug knowledge learn avarice:full_map", source);
            if (!KnowledgeData.knows(player, Knowledge.FULL_MAP) || !KnowledgeData.knows(player, Knowledge.MAP)) throw new IllegalStateException("learn did not include prerequisites");
            dispatcher.execute("avarice debug knowledge learn all", source);
            if (KnowledgeData.get(player).progress(player).unlocked().size() != Knowledge.get(level.getServer()).entries().size()) throw new IllegalStateException("learn all missed definitions");
            dispatcher.execute("avarice debug knowledge reset", source);
            if (!KnowledgeData.get(player).progress(player).unlocked().isEmpty()) throw new IllegalStateException("reset retained knowledge");
            dispatcher.execute("avarice debug disable", source);
            var aura = org.apache.logging.log4j.LogManager.getLogger("net.revilodev.aura.check");
            if (aura.isInfoEnabled() || !aura.isErrorEnabled()) throw new IllegalStateException("aura logging gate failed");
        } catch (Exception error) { com.revilodev.avarice.Avarice.LOGGER.error("debug command checks failed", error); throw new IllegalStateException("debug command checks failed " + error.getMessage(), error); }
    }
}
