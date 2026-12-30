package com.itsbenadooo.perfplus.gui;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

/**
 * Registers the PerfPlus settings screen with Mod Menu (v17+ for Minecraft 1.21.11).
 */
public final class ModMenuIntegration implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return PerfPlusConfigScreen::new;
    }
}
