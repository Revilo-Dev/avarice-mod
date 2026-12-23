package com.revilodev.avarice.dungeon;

import java.util.*;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;

public final class PartyChecks {
    private PartyChecks() { }
    private static void require(boolean value, String message) { if (!value) throw new IllegalStateException(message); }

    public static void check(GameTestHelper helper) {
        var leader = (ServerPlayer)helper.makeMockServerPlayer(GameType.SURVIVAL);
        var member = (ServerPlayer)helper.makeMockServerPlayer(GameType.SURVIVAL);
        var channels = new ArrayList<io.netty.channel.embedded.EmbeddedChannel>();
        var server = helper.getLevel().getServer();
        for (var player : List.of(leader, member)) {
            var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
            channels.add(new io.netty.channel.embedded.EmbeddedChannel(connection));
            new net.minecraft.server.network.ServerGamePacketListenerImpl(server, connection, player,
                    net.minecraft.server.network.CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
                @Override public void send(net.minecraft.network.protocol.Packet<?> packet) { }
            };
        }
        var data = DungeonRunSavedData.get(server);
        var manager = DungeonRunManager.get(server);
        var location = DungeonLocation.fromPlayer(leader);
        var run = DungeonRun.create(leader.getUUID(), 101, location, location, 0).changeStatus(DungeonRunStatus.PREPARING, 0);
        data.put(run);
        try {
            com.revilodev.avarice.currency.Coins.set(leader, 8000);
            com.revilodev.avarice.currency.Coins.set(member, 6000);
            var state = manager.createDeckState(leader).orElseThrow();
            require(com.revilodev.avarice.currency.Coins.balance(leader) == 0, "base coins entered a run");
            com.revilodev.avarice.currency.Coins.add(leader, 2000);
            state.equipParticipant(leader.getUUID(), "knight");
            DungeonDeck.rollBoosterOptions(state, leader.getRandom());
            var join = DungeonRunManager.class.getDeclaredMethod("joinRun", ServerPlayer.class, DungeonRun.class);
            join.setAccessible(true);
            var result = (DungeonOperationResult)join.invoke(manager, member, run);
            require(result.success(), "late party join was rejected during booster selection");
            run = data.get(run.runId()).orElseThrow();
            require(run.participants().contains(member.getUUID()), "joining member was not registered in the run");
            require(state.participants().contains(member.getUUID()), "joining member was not registered in the shared deck");
            require(state.phase() == DungeonDeck.Phase.SELECTING_BOOSTER, "late join reset the shared selection phase");
            require(member.getPersistentData().getBooleanOr("avarice_choose_loadout", false), "late join did not request a personal loadout");
            state.equipParticipant(member.getUUID(), "ranger");
            require(state.phase() == DungeonDeck.Phase.SELECTING_BOOSTER, "personal loadout changed the shared deck phase");
            run = run.beginFloorTransition(1, 0).completeFloorTransition(0).beginFloorTransition(2, 0).completeFloorTransition(0);
            data.put(run);
            DungeonDeck.resumeActiveRun(state);
            PlayerFloors.set(leader, run, 2);
            PlayerFloors.set(member, run, 1);
            require(PlayerFloors.floor(leader, run) == 2 && PlayerFloors.floor(member, run) == 1, "players could not occupy separate floors");
            leader.getInventory().setItem(0, new ItemStack(Items.DIAMOND_SWORD));
            member.getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
            manager.failAfterDeath(member);
            require(!com.revilodev.avarice.currency.Coins.transfer(member, leader, 500), "outside coins could be transferred into the tower");
            require(com.revilodev.avarice.currency.Coins.balance(leader) == 2000, "one death changed the survivor's run wallet");
            require(com.revilodev.avarice.currency.Coins.balance(member) == 6000, "death lost protected base savings");
            require(!Summons.get(server).summon(leader, member.getUUID(), helper.absolutePos(net.minecraft.core.BlockPos.ZERO)), "summoning worked outside a cleared boss altar");
            require(com.revilodev.avarice.currency.Coins.balance(leader) == 2000, "rejected summon consumed coins");
            require(data.get(run.runId()).orElseThrow().status() == DungeonRunStatus.ACTIVE, "one death ended the party run");
            require(leader.getInventory().getItem(0).is(Items.DIAMOND_SWORD), "one death deleted another player's equipment");
            require(member.getInventory().getItem(0).isEmpty(), "dead player retained run equipment");
            require(PlayerFloors.returning(member, run) && PlayerFloors.floor(leader, run) == 2, "death moved the surviving player");
            var attack = new net.neoforged.neoforge.event.entity.player.AttackEntityEvent(leader, member);
            com.revilodev.avarice.combat.FriendlyFire.attack(attack);
            require(attack.isCanceled(), "friendly melee attack was allowed");
            float health = member.getHealth();
            member.hurtServer(helper.getLevel(), leader.damageSources().playerAttack(leader), 4);
            require(member.getHealth() == health, "player damage bypassed friendly fire protection");
            net.revilodev.aura.abilities.logic.AbilityLogic.applyElementHit(leader,
                    net.revilodev.aura.abilities.AbilityElement.FIRE, member, 10, 100, true);
            require(member.getHealth() == health && !member.isOnFire(), "friendly ability damage or ignition was allowed");
            var abilityDamage = net.revilodev.aura.abilities.logic.AbilityLogic.class.getDeclaredMethod("hurtWithAbility",
                    ServerPlayer.class, net.minecraft.world.entity.LivingEntity.class,
                    net.revilodev.aura.abilities.AbilityElement.class, net.minecraft.world.damagesource.DamageSource.class, float.class);
            abilityDamage.setAccessible(true);
            abilityDamage.invoke(null, leader, member, net.revilodev.aura.abilities.AbilityElement.FORCE, leader.damageSources().magic(), 10F);
            require(member.getHealth() == health, "unattributed friendly magic damage was allowed");
            var nearby = net.revilodev.aura.abilities.logic.AbilityLogic.class.getDeclaredMethod("nearby", net.minecraft.world.entity.LivingEntity.class, double.class);
            nearby.setAccessible(true);
            var targets = (List<?>)nearby.invoke(null, leader, 12D);
            require(!targets.contains(member), "friendly player remained an ability target");
        } catch (ReflectiveOperationException error) { throw new IllegalStateException(error); }
        finally {
            var current = data.get(run.runId()).orElseThrow();
            data.put(current.terminate(DungeonRunStatus.FAILED, 0));
            for (var channel : channels) channel.finishAndReleaseAll();
        }
    }
}
