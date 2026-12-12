package com.latexoutbreak.client.facility;

import com.latexoutbreak.facility.FacilityRegistry;
import com.latexoutbreak.research.ResearchRegistry;
import com.latexoutbreak.research.StrainCureItem;
import net.minecraft.util.FastColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/** Client wiring for lab building blocks and research items. */
public final class FacilityClient {
    public static void init(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerBlockEntityRenderer(FacilityRegistry.SLIDING_DOOR_BE.get(), ctx -> new SlidingDoorRenderer()));
        modBus.addListener((ModelEvent.RegisterAdditional e) -> {
            for (String door : new String[]{"lab_door", "security_door"}) {
                e.register(SlidingDoorRenderer.panel(door, "left"));
                e.register(SlidingDoorRenderer.panel(door, "right"));
            }
        });
        modBus.addListener((RegisterColorHandlersEvent.Item e) -> e.register((stack, tint) -> tint == 1
                ? FastColor.ARGB32.opaque(StrainCureItem.strain(stack).liquidColor()) : -1, ResearchRegistry.STRAIN_CURE.get()));
    }

    private FacilityClient() { }
}
