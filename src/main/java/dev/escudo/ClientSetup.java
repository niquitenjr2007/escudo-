package dev.escudo;

import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** Cambia el modelo del objeto (cerrado / abierto) según esté encendido. */
@Mod.EventBusSubscriber(modid = EscudoMod.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ClientSetup {
    private ClientSetup() {}

    @SubscribeEvent
    public static void onSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ItemProperties.register(EscudoMod.ESCUDO.get(),
                new ResourceLocation(EscudoMod.ID, "active"),
                (stack, level, entity, seed) -> EscudoItem.isActive(stack) ? 1 : 0));
    }
}
