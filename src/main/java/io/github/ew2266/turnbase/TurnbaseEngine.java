package io.github.ew2266.turnbase;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import io.github.ew2266.turnbase.server.config.TurnbaseServerConfig;
import io.github.ew2266.turnbase.client.config.TurnbaseClientConfig;
import org.slf4j.Logger;

@Mod(TurnbaseEngine.MODID)
public final class TurnbaseEngine {
    public static final String MODID = "ewturnbase";
    public static final Logger LOGGER = LogUtils.getLogger();

    public TurnbaseEngine(IEventBus modBus, ModContainer container) {
        LOGGER.info("EW's Turnbase Engine loading");
        container.registerConfig(ModConfig.Type.SERVER, TurnbaseServerConfig.SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, TurnbaseClientConfig.SPEC);
    }
}
