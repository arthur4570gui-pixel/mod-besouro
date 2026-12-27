package com.besouro.mod.client;

import com.besouro.mod.BesouroMod;
import com.besouro.mod.entity.BesouroEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.core.animatable.model.CoreGeoBone;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.model.data.EntityModelData;

public class BesouroModel extends GeoModel<BesouroEntity> {
    @Override
    public ResourceLocation getModelResource(BesouroEntity entity) {
        return new ResourceLocation(BesouroMod.MODID, "geo/besouro.geo.json");
    }

    @Override
    public ResourceLocation getTextureResource(BesouroEntity entity) {
        return new ResourceLocation(BesouroMod.MODID, "textures/entity/besouro.png");
    }

    @Override
    public ResourceLocation getAnimationResource(BesouroEntity entity) {
        return new ResourceLocation(BesouroMod.MODID, "animations/besouro.animation.json");
    }

    // a cabeça acompanha o olhar (osso "olhar", sem animação própria)
    @Override
    public void setCustomAnimations(BesouroEntity entity, long instanceId, AnimationState<BesouroEntity> state) {
        CoreGeoBone head = getAnimationProcessor().getBone("olhar");
        if (head == null) return;
        EntityModelData data = state.getData(DataTickets.ENTITY_MODEL_DATA);
        head.setRotX(data.headPitch() * Mth.DEG_TO_RAD);
        head.setRotY(data.netHeadYaw() * Mth.DEG_TO_RAD);
    }
}
