package io.github.ew2266.battlemap.server.data.creature;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;

/**
 * Loads {@code data/<namespace>/ewbattlemap/stat_block/*.json} from every namespace. SimpleJsonResourceReloadListener
 * (server/packs/resources/SimpleJsonResourceReloadListener.java:23-58) lists the directory with
 * {@code FileToIdConverter.json(directory)} (resources/FileToIdConverter.java:17), so a higher datapack replaces a file
 * at the same path (normal override); files with malformed JSON are logged there and dropped (:50-51).
 * {@code apply} runs on the game thread (SimplePreparableReloadListener.java:19).
 */
public final class StatBlockReloadListener extends SimpleJsonResourceReloadListener {
    public static final String DIRECTORY = "ewbattlemap/stat_block";
    private static final Logger LOGGER = LogUtils.getLogger();

    public StatBlockReloadListener() {
        super(new Gson(), DIRECTORY);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager resourceManager, ProfilerFiller profiler) {
        // prepare() returns a HashMap: sort so "first file wins" on duplicates is deterministic.
        Map<String, JsonElement> sorted = new LinkedHashMap<>();
        files.entrySet().stream()
            .sorted(Map.Entry.comparingByKey(Comparator.comparing(ResourceLocation::toString)))
            .forEach(e -> sorted.put(getPreparedPath(e.getKey()).toString(), e.getValue()));
        CreatureDefinitions loaded = CreatureDefinitions.load(sorted, StatBlockReloadListener::entityExists);
        for (String error : loaded.errors()) LOGGER.error("Stat block skipped: {}", error);
        for (String warning : loaded.warnings()) LOGGER.warn("Stat block: {}", warning);
        CreatureRegistry.INSTANCE.replace(loaded);
        LOGGER.info("Loaded {} stat blocks ({} errors, {} warnings)", loaded.size(), loaded.errors().size(),
            loaded.warnings().size());
    }

    /**
     * ENTITY_TYPE is a DefaultedRegistry (core/registries/BuiltInRegistries.java:141-143) whose {@code get} returns pig
     * for unknown keys (core/DefaultedMappedRegistry.java:57-60); {@code containsKey} does not (core/MappedRegistry.java:339-341).
     */
    static boolean entityExists(String id) {
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl != null && BuiltInRegistries.ENTITY_TYPE.containsKey(rl);
    }
}
