package io.github.ew2266.turnbase.gametest;

import io.github.ew2266.turnbase.TurnbaseEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Proves the GameTest machine check runs: the mod loads and an entity can be spawned in a test. */
@GameTestHolder(TurnbaseEngine.MODID)
@PrefixGameTestTemplate(false)
public final class SmokeGameTests {
    @GameTest(template = "empty")
    public static void modLoadsAndSpawns(GameTestHelper helper) {
        helper.spawn(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
        helper.succeedWhenEntityPresent(EntityType.ZOMBIE, new BlockPos(1, 1, 1));
    }
}
