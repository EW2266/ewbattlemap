package io.github.ew2266.battlemap;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import io.github.ew2266.battlemap.server.config.BattleMapServerConfig;
import io.github.ew2266.battlemap.client.config.BattleMapClientConfig;
import org.slf4j.Logger;

@Mod(BattleMapMod.MODID)
public final class BattleMapMod {
    public static final String MODID = "ewbattlemap";
    public static final Logger LOGGER = LogUtils.getLogger();

    public BattleMapMod(IEventBus modBus, ModContainer container) {
        LOGGER.info("EW's Battle Map loading");
        container.registerConfig(ModConfig.Type.SERVER, BattleMapServerConfig.SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, BattleMapClientConfig.SPEC);
    }
}
