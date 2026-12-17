package io.github.ew2266.battlemap.gametest.data.creature;

import io.github.ew2266.battlemap.BattleMapMod;
import io.github.ew2266.battlemap.rules.sheet.StatBlock;
import io.github.ew2266.battlemap.server.data.creature.CreatureRegistry;
import io.github.ew2266.battlemap.server.data.creature.StatBlockDef;
import io.github.ew2266.battlemap.server.service.CreatureData;
import io.github.ew2266.battlemap.server.service.BattleMapServices;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Panda;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Stat block data GameTests: the real reload listener filled the registry, and live entities resolve to the right
 * file. Every check runs in the spawn tick (no AI, sunlight or despawn in between); mobs are discarded afterwards.
 */
@GameTestHolder(BattleMapMod.MODID)
@PrefixGameTestTemplate(false)
public final class CreatureDataGameTests {
    private static final String ARENA = "arena_9x5x9";
    private static final BlockPos POS = new BlockPos(4, 2, 4);

    private static CreatureData creatures() {
        return BattleMapServices.creatures();
    }

    private static <E extends Mob> void withMob(GameTestHelper helper, EntityType<E> type, Consumer<E> body) {
        E mob = helper.spawnWithNoFreeWill(type, POS);
        try {
            body.accept(mob);
            helper.succeed();
        } finally {
            mob.discard();
        }
    }

    private static StatBlock statBlock(GameTestHelper helper, Mob mob) {
        StatBlock sb = creatures().createStatBlock(mob).orElse(null);
        helper.assertTrue(sb != null, "no stat block for " + mob.getType());
        return sb;
    }

    @GameTest(template = ARENA)
    public static void registryFilledByReloadListener(GameTestHelper helper) {
        helper.assertTrue(creatures() == CreatureRegistry.INSTANCE, "BattleMapServices.creatures() is not CreatureRegistry");
        helper.assertValueEqual(creatures().loadedCount(), 97, "loaded stat blocks");
        helper.assertTrue(CreatureRegistry.INSTANCE.definitions().errors().isEmpty(),
            "load errors: " + CreatureRegistry.INSTANCE.definitions().errors());
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void everyEntityIdExists(GameTestHelper helper) {
        for (StatBlockDef def : CreatureRegistry.INSTANCE.definitions().byKey().values()) {
            ResourceLocation id = ResourceLocation.tryParse(def.entityId());
            helper.assertTrue(id != null && BuiltInRegistries.ENTITY_TYPE.containsKey(id),
                "unknown entity id in " + def.key() + ": " + def.entityId());
        }
        helper.assertTrue(CreatureRegistry.INSTANCE.definitions().warnings().isEmpty(),
            "load warnings: " + CreatureRegistry.INSTANCE.definitions().warnings());
        helper.succeed();
    }

    @GameTest(template = ARENA)
    public static void zombieStatBlock(GameTestHelper helper) {
        withMob(helper, EntityType.ZOMBIE, (Zombie zombie) -> {
            StatBlock sb = statBlock(helper, zombie);
            helper.assertValueEqual(sb.maxHitPoints(), 20, "zombie max HP (vanilla max_health)");
            helper.assertValueEqual(sb.currentHitPoints(), 20, "zombie current HP");
            helper.assertValueEqual(sb.armorClass(), 8, "zombie AC (zombie.json)");
            helper.assertValueEqual(sb.speedFeet(), 15, "zombie speed (zombie.json)");
            StatBlock other = statBlock(helper, zombie);
            helper.assertTrue(sb != other, "createStatBlock must return a new instance each call");
            sb.applyDamage(5, "slashing");
            helper.assertValueEqual(other.currentHitPoints(), 20, "stat blocks share no HP");
        });
    }

    @GameTest(template = ARENA)
    public static void slimeSizeOneUsesVariantFile(GameTestHelper helper) {
        withMob(helper, EntityType.SLIME, (Slime slime) -> {
            slime.setSize(1, true);
            StatBlockDef def = CreatureRegistry.INSTANCE.definitionFor(slime);
            helper.assertValueEqual(def.variant(), "size_1", "slime size 1 variant");
            StatBlock sb = statBlock(helper, slime);
            helper.assertValueEqual(sb.maxHitPoints(), 1, "size 1 slime HP (size^2)");
            helper.assertValueEqual(sb.speedFeet(), 25, "slime__size_1.json speed");
            helper.assertValueEqual(sb.proficiencyBonus(), 2, "slime__size_1.json PB");
            slime.setSize(3, true);
            helper.assertTrue(CreatureRegistry.INSTANCE.definitionFor(slime).variant() == null, "size 3 → base file");
        });
    }

    @GameTest(template = ARENA)
    public static void killerRabbitUsesVariantFile(GameTestHelper helper) {
        withMob(helper, EntityType.RABBIT, (Rabbit rabbit) -> {
            rabbit.setVariant(Rabbit.Variant.BROWN);
            helper.assertTrue(CreatureRegistry.INSTANCE.definitionFor(rabbit).variant() == null, "brown rabbit → base");
            helper.assertValueEqual(creatures().speedFeet(rabbit).orElse(-1), 10, "rabbit.json speed");
            rabbit.setVariant(Rabbit.Variant.EVIL);
            helper.assertValueEqual(CreatureRegistry.INSTANCE.definitionFor(rabbit).variant(), "killer", "killer variant");
            helper.assertValueEqual(statBlock(helper, rabbit).speedFeet(), 55, "rabbit__killer.json speed");
        });
    }

    @GameTest(template = ARENA)
    public static void pandaVariantFromVisibleGene(GameTestHelper helper) {
        withMob(helper, EntityType.PANDA, (Panda panda) -> {
            panda.setMainGene(Panda.Gene.AGGRESSIVE);
            panda.setHiddenGene(Panda.Gene.NORMAL);
            helper.assertValueEqual(CreatureRegistry.INSTANCE.definitionFor(panda).variant(), "aggressive", "dominant gene");
            panda.setMainGene(Panda.Gene.BROWN); // recessive, hidden differs → behaves as normal (Panda.java:763-769)
            helper.assertValueEqual(CreatureRegistry.INSTANCE.definitionFor(panda).variant(), "normal", "recessive gene");
        });
    }

    @GameTest(template = ARENA)
    public static void screamingGoatUsesVariantFile(GameTestHelper helper) {
        withMob(helper, EntityType.GOAT, (Goat goat) -> {
            goat.setScreamingGoat(true);
            helper.assertValueEqual(CreatureRegistry.INSTANCE.definitionFor(goat).variant(), "screaming", "screaming goat");
            goat.setScreamingGoat(false);
            helper.assertTrue(CreatureRegistry.INSTANCE.definitionFor(goat).variant() == null, "plain goat → base");
        });
    }

    @GameTest(template = ARENA)
    public static void skeletonSpeedByHeldItem(GameTestHelper helper) {
        withMob(helper, EntityType.SKELETON, (Skeleton skeleton) -> {
            skeleton.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            helper.assertValueEqual(creatures().speedFeet(skeleton).orElse(-1), 25, "skeleton with iron sword");
            skeleton.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
            helper.assertValueEqual(creatures().speedFeet(skeleton).orElse(-1), 20, "skeleton with bow");
            helper.assertValueEqual(statBlock(helper, skeleton).armorClass(), 14, "skeleton.json AC");
        });
    }
}
