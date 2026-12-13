package com.latexoutbreak.client.facility;

import com.latexoutbreak.facility.FacilityRegistry;
import com.latexoutbreak.research.ResearchRegistry;
import com.latexoutbreak.research.StrainCureItem;
import com.latexoutbreak.client.model.HazmatSuitModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/** Client wiring for lab building blocks and research items. */
public final class FacilityClient {
    public static void init(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> {
            e.registerBlockEntityRenderer(FacilityRegistry.SLIDING_DOOR_BE.get(), ctx -> new SlidingDoorRenderer());
            e.registerBlockEntityRenderer(FacilityRegistry.BIG_DOOR_BE.get(), ctx -> new BigDoorRenderer());
            e.registerBlockEntityRenderer(FacilityRegistry.HATCH_BE.get(), ctx -> new HatchRenderer());
            e.registerBlockEntityRenderer(FacilityRegistry.REVOLVING_DOOR_BE.get(), ctx -> new RevolvingDoorRenderer());
        });
        modBus.addListener((ModelEvent.RegisterAdditional e) -> {
            for (String door : new String[]{"lab_door", "security_door"}) {
                e.register(SlidingDoorRenderer.panel(door, "left"));
                e.register(SlidingDoorRenderer.panel(door, "right"));
            }
            BigDoorRenderer.models().forEach(e::register);
            HatchRenderer.models().forEach(e::register);
            RevolvingDoorRenderer.models().forEach(e::register);
        });
        modBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions e) ->
                HazmatSuitModel.layers().forEach((slot, layer) -> e.registerLayerDefinition(layer, () -> HazmatSuitModel.create(slot))));
        modBus.addListener((EntityRenderersEvent.AddLayers e) -> HazmatSuitModel.clearCache());
        modBus.addListener((RegisterClientExtensionsEvent e) -> e.registerItem(new IClientItemExtensions() {
            @Override
            public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
                return HazmatSuitModel.get(slot);
            }
        }, ResearchRegistry.HAZMAT_HELMET.get(), ResearchRegistry.HAZMAT_CHESTPLATE.get(), ResearchRegistry.HAZMAT_LEGGINGS.get(),
                ResearchRegistry.HAZMAT_BOOTS.get()));
        modBus.addListener((RegisterColorHandlersEvent.Item e) -> e.register((stack, tint) -> tint == 1
                ? FastColor.ARGB32.opaque(StrainCureItem.strain(stack).liquidColor()) : -1, ResearchRegistry.STRAIN_CURE.get()));
    }

    private FacilityClient() { }
}
