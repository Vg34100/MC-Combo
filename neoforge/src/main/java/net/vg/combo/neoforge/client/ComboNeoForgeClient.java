package net.vg.combo.neoforge.client;

import net.vg.combo.Combo;
import net.vg.combo.client.ComboConfigScreen;
import net.vg.combo.client.ComboDodgeClient;
import net.vg.combo.client.ComboHud;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.minecraft.resources.Identifier;

@Mod(value = Combo.MOD_ID, dist = net.neoforged.api.distmarker.Dist.CLIENT)
public final class ComboNeoForgeClient {
    public ComboNeoForgeClient(IEventBus modEventBus, ModContainer modContainer) {
        ModLoadingContext.get().registerExtensionPoint(IConfigScreenFactory.class,
                () -> (container, parent) -> new ComboConfigScreen(parent));

        modEventBus.addListener(this::clientSetup);
        modEventBus.addListener(this::registerGuiLayers);
        modEventBus.addListener(this::registerKeyMappings);
    }

    private void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(Combo::initClientTicks);
    }

    // Architectury's KeyMappingRegistry runs too late from client setup on NeoForge, the key never reaches Controls
    private void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(ComboDodgeClient.KEY_BINDING);
    }

    private void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(net.vg.combo.util.ComboIds.id("combo_hud"), ComboHud::render);
    }
}
