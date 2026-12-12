package dev.ikfe.handmetallurgy;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

@Mod(HandMetallurgy.MOD_ID)
public class HandMetallurgy {
    public static final String MOD_ID = "hand_metallurgy";
    private static final Logger LOGGER = LogUtils.getLogger();

    public HandMetallurgy() {
        LOGGER.info("Hand Metallurgy loaded");
    }
}
