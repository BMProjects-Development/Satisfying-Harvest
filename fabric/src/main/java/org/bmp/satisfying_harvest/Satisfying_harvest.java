package org.bmp.satisfying_harvest;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import org.bmp.satisfying_harvest.client.HarvestClient;

public class Satisfying_harvest implements ClientModInitializer {

    @Override
    public void onInitializeClient() {

        HarvestClient.init(FabricLoader.getInstance().getConfigDir());
        KeyBindingHelper.registerKeyBinding(HarvestClient.OPEN_CONFIG);
    }
}
