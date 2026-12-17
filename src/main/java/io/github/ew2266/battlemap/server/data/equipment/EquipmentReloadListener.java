package io.github.ew2266.battlemap.server.data.equipment;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;

/**
 * Loads {@code data/<ns>/ewbattlemap/weapon/*.json} or {@code .../armor/*.json} (SimpleJsonResourceReloadListener
 * scans the directory in every namespace, SimpleJsonResourceReloadListener.java:37-42, FileToIdConverter.java:17-32)
 * and publishes the index to {@link EquipmentRegistry}. Bad files are logged with their id and skipped.
 */
public final class EquipmentReloadListener extends SimpleJsonResourceReloadListener {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final String WEAPON_DIR = "ewbattlemap/weapon";
    public static final String ARMOR_DIR = "ewbattlemap/armor";

    private final boolean weapons;

    private EquipmentReloadListener(String directory, boolean weapons) {
        super(new Gson(), directory);
        this.weapons = weapons;
    }

    public static EquipmentReloadListener weapons() { return new EquipmentReloadListener(WEAPON_DIR, true); }
    public static EquipmentReloadListener armor() { return new EquipmentReloadListener(ARMOR_DIR, false); }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<String, JsonElement> byId = new HashMap<>();
        files.forEach((k, v) -> byId.put(k.toString(), v));
        if (weapons) {
            WeaponIndex index = WeaponIndex.build(byId, EquipmentRegistry::itemExists);
            log("weapon", index.weapons().size(), index.errors(), index.warnings());
            EquipmentRegistry.setWeapons(index);
        } else {
            ArmorIndex index = ArmorIndex.build(byId, EquipmentRegistry::itemExists);
            log("armor", index.armors().size(), index.errors(), index.warnings());
            EquipmentRegistry.setArmor(index);
        }
    }

    private static void log(String kind, int loaded, List<String> errors, List<String> warnings) {
        errors.forEach(e -> LOGGER.error("ewbattlemap data: {}", e));
        warnings.forEach(w -> LOGGER.warn("ewbattlemap data: {}", w));
        LOGGER.info("ewbattlemap data: loaded {} {} files ({} errors, {} warnings)", loaded, kind, errors.size(),
                warnings.size());
    }
}
