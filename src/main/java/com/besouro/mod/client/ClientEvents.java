package com.besouro.mod.client;

import com.besouro.mod.BesouroMod;
import com.besouro.mod.entity.BesouroEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

@Mod.EventBusSubscriber(modid = BesouroMod.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientEvents {
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(BesouroMod.BESOURO.get(), Renderer::new);
    }

    private static class Renderer extends GeoEntityRenderer<BesouroEntity> {
        Renderer(EntityRendererProvider.Context context) {
            super(context, new BesouroModel());
            this.shadowRadius = 0.5F;
        }
    }
}
