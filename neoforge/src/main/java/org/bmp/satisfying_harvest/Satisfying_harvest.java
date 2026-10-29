package org.bmp.satisfying_harvest;


import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.fml.ModContainer;
import org.bmp.satisfying_harvest.client.HarvestClient;
import org.bmp.satisfying_harvest.client.HarvestConfigScreen;

@Mod(value = Constants.MOD_ID, dist = Dist.CLIENT)
public class Satisfying_harvest {

    public Satisfying_harvest(IEventBus eventBus, ModContainer container) {
        HarvestClient.init(FMLPaths.CONFIGDIR.get());
        eventBus.addListener((RegisterKeyMappingsEvent event) -> event.register(HarvestClient.OPEN_CONFIG));
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> new HarvestConfigScreen(parent));
    }
}
