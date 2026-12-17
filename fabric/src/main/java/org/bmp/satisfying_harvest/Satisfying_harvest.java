package org.bmp.satisfying_harvest;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
//#if 26.1
//| import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
//#else
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
//#endif
import org.bmp.satisfying_harvest.client.HarvestClient;

public class Satisfying_harvest implements ClientModInitializer {

    @Override
    public void onInitializeClient() {

        HarvestClient.init(FabricLoader.getInstance().getConfigDir());
        //#if 26.1
        //| KeyMappingHelper.registerKeyMapping(HarvestClient.OPEN_CONFIG);
        //#else
        KeyBindingHelper.registerKeyBinding(HarvestClient.OPEN_CONFIG);
        //#endif
    }
}
