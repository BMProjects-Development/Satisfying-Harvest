package org.bmp.satisfying_harvest;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import org.bmp.satisfying_harvest.client.HarvestConfigScreen;

public final class HarvestModMenu implements ModMenuApi {
    @Override public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return HarvestConfigScreen::new;
    }
}
