package de.teamlapen.vampirism;

import de.teamlapen.vampirism.network.Network;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

@Mod(VampirismMod.MODID)
public class VampirismMod {
    public static final String MODID = "vampirism";

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }

    public VampirismMod(IEventBus modBus) {
        ModRegistry.register(modBus);
        modBus.addListener(Network::register);
        modBus.addListener(VampirismMod::registerDataMaps);
        modBus.addListener(VampirismMod::buildCreativeTabs);
        NeoForge.EVENT_BUS.register(VampireEvents.class);
    }

    private static void registerDataMaps(RegisterDataMapTypesEvent event) {
        event.register(ModRegistry.ENTITY_BLOOD);
    }

    private static void buildCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
            event.accept(BloodBottleItem.filled(BloodBottleItem.CAPACITY));
        }
    }
}
