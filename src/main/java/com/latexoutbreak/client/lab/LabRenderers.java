package com.latexoutbreak.client.lab;

import com.latexoutbreak.LatexOutbreak;
import com.latexoutbreak.lab.DartPistolItem;
import com.latexoutbreak.lab.GeoBlockItem;
import com.latexoutbreak.lab.LabRegistry;
import com.latexoutbreak.lab.SyringeContents;
import com.latexoutbreak.lab.SyringeItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.DefaultedBlockGeoModel;
import software.bernie.geckolib.model.DefaultedItemGeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

/** Item renderers for the GeckoLib lab items. Called lazily from the items' client extensions. */
public final class LabRenderers {
    public static BlockEntityWithoutLevelRenderer dartPistol() {
        GeoItemRenderer<DartPistolItem> renderer = new GeoItemRenderer<>(new DefaultedItemGeoModel<>(LatexOutbreak.id("dart_pistol")));
        renderer.addRenderLayer(new AutoGlowingGeoLayer<>(renderer));
        return renderer;
    }

    public static BlockEntityWithoutLevelRenderer syringe() {
        GeoItemRenderer<SyringeItem> renderer = new GeoItemRenderer<>(new TranslucentItemModel<>(LatexOutbreak.id("syringe"))) {
            @Override
            public void renderRecursively(PoseStack poseStack, SyringeItem animatable, GeoBone bone, RenderType renderType,
                                          MultiBufferSource bufferSource, VertexConsumer buffer, boolean isReRender,
                                          float partialTick, int packedLight, int packedOverlay, int colour) {
                if (bone.getName().equals("liquid") && currentItemStack != null) {
                    SyringeContents contents = currentItemStack.getOrDefault(LabRegistry.SYRINGE.get(), SyringeContents.EMPTY);
                    colour = contents.color();
                }
                super.renderRecursively(poseStack, animatable, bone, renderType, bufferSource, buffer, isReRender,
                        partialTick, packedLight, packedOverlay, colour);
            }
        };
        return renderer;
    }

    public static BlockEntityWithoutLevelRenderer blockItem(String name) {
        GeoItemRenderer<GeoBlockItem> renderer = new GeoItemRenderer<>(new TranslucentBlockModel<>(LatexOutbreak.id(name)));
        renderer.addRenderLayer(new AutoGlowingGeoLayer<>(renderer));
        return renderer;
    }

    /** Block geo model drawn with the translucent entity render type so glass parts show through. */
    public static class TranslucentBlockModel<T extends GeoAnimatable> extends DefaultedBlockGeoModel<T> {
        public TranslucentBlockModel(ResourceLocation id) { super(id); }

        @Override
        public RenderType getRenderType(T animatable, ResourceLocation texture) {
            return RenderType.entityTranslucent(texture);
        }
    }

    public static class TranslucentItemModel<T extends GeoAnimatable> extends DefaultedItemGeoModel<T> {
        public TranslucentItemModel(ResourceLocation id) { super(id); }

        @Override
        public RenderType getRenderType(T animatable, ResourceLocation texture) {
            return RenderType.entityTranslucent(texture);
        }
    }

    private LabRenderers() { }
}
