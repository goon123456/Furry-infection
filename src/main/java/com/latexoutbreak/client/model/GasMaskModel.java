package com.latexoutbreak.client.model;

import com.latexoutbreak.LatexOutbreak;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.world.entity.LivingEntity;

/**
 * The Gas Mask's 3D model: head straps, a rubber face plate, round goggles, a snout and a filter canister on each
 * cheek. Texture (64x32) painted by tools/gen_security.py.
 */
public final class GasMaskModel {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(LatexOutbreak.id("gas_mask"), "main");
    private static HumanoidModel<LivingEntity> baked;

    public static HumanoidModel<LivingEntity> get() {
        if (baked == null) baked = new HumanoidModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(LAYER));
        return baked;
    }

    public static void clearCache() {
        baked = null;
    }

    public static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8, new CubeDeformation(0.35f))       // straps
                .texOffs(32, 0).addBox(-3.5f, -4.5f, -4.9f, 7, 5, 1)                           // face plate
                .texOffs(48, 0).addBox(-3.6f, -6.6f, -5.1f, 3, 2, 1)                           // goggles
                .texOffs(48, 0).mirror().addBox(0.6f, -6.6f, -5.1f, 3, 2, 1).mirror(false)
                .texOffs(32, 8).addBox(-1.5f, -3.5f, -6.6f, 3, 3, 2),                          // snout
                PartPose.ZERO);
        // filter canisters angled down and out from the cheeks
        head.addOrReplaceChild("filter_right", CubeListBuilder.create().texOffs(48, 8).addBox(-1, -1.5f, -2, 2, 3, 2),
                PartPose.offsetAndRotation(-3.2f, -1.6f, -5.4f, 0.35f, 0.5f, 0));
        head.addOrReplaceChild("filter_left", CubeListBuilder.create().texOffs(48, 8).mirror().addBox(-1, -1.5f, -2, 2, 3, 2),
                PartPose.offsetAndRotation(3.2f, -1.6f, -5.4f, 0.35f, -0.5f, 0));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9f, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9f, 12, 0));
        return LayerDefinition.create(mesh, 64, 32);
    }

    private GasMaskModel() { }
}
