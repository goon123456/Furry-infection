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
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;

import java.util.EnumMap;
import java.util.Map;

/**
 * The Hazmat Suit as a proper 3D model instead of flat armor layers. Each armor slot gets its own model holding only
 * its own pieces, so they stack without z-fighting:
 * <ul>
 *     <li>hood: bulky hood, curved visor with side panes, a breathing filter and a top vent</li>
 *     <li>suit: jacket with a sealed collar, twin air tanks with valves and a hose to the hood, sleeves, cuffs and
 *     thick gloves</li>
 *     <li>trousers: waist belt, legs and knee pads</li>
 *     <li>boots: tall rubber boots with toe caps and chunky soles</li>
 * </ul>
 * All four share one 128x64 texture, painted by tools/gen_facility.py to match the boxes here.
 */
public final class HazmatSuitModel {
    public static final int TEX_W = 128;
    public static final int TEX_H = 64;
    private static final Map<EquipmentSlot, ModelLayerLocation> LAYERS = new EnumMap<>(EquipmentSlot.class);
    private static final Map<EquipmentSlot, HumanoidModel<LivingEntity>> BAKED = new EnumMap<>(EquipmentSlot.class);

    static {
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            LAYERS.put(slot, new ModelLayerLocation(LatexOutbreak.id("hazmat_suit"), slot.getName()));
        }
    }

    public static Map<EquipmentSlot, ModelLayerLocation> layers() {
        return LAYERS;
    }

    /** The baked model for a slot (re-baked after a resource reload clears the cache). */
    public static HumanoidModel<LivingEntity> get(EquipmentSlot slot) {
        return BAKED.computeIfAbsent(slot, s -> new HumanoidModel<>(Minecraft.getInstance().getEntityModels().bakeLayer(LAYERS.get(s))));
    }

    public static void clearCache() {
        BAKED.clear();
    }

    public static LayerDefinition create(EquipmentSlot slot) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        CubeListBuilder head = CubeListBuilder.create();
        CubeListBuilder body = CubeListBuilder.create();
        CubeListBuilder rightArm = CubeListBuilder.create();
        CubeListBuilder leftArm = CubeListBuilder.create();
        CubeListBuilder rightLeg = CubeListBuilder.create();
        CubeListBuilder leftLeg = CubeListBuilder.create();
        boolean visorWings = false;

        switch (slot) {
            case HEAD -> {
                head.texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8, new CubeDeformation(1.25f));      // hood
                head.texOffs(32, 0).addBox(-3, -7, -5.9f, 6, 4, 1);                                // visor
                head.texOffs(32, 8).addBox(-2, -3, -7, 4, 3, 2);                                  // filter
                head.texOffs(48, 8).addBox(-1.5f, -2.5f, -8, 3, 2, 1);                            // filter cap
                head.texOffs(96, 0).addBox(-3, -10.25f, -3, 6, 1, 6);                             // top vent
                visorWings = true;
            }
            case CHEST -> {
                body.texOffs(0, 16).addBox(-4, 0, -2, 8, 12, 4, new CubeDeformation(1.01f));     // jacket
                body.texOffs(24, 16).addBox(-4, -1.2f, -2, 8, 2, 4, new CubeDeformation(1.3f));  // collar seal
                body.texOffs(64, 0).addBox(-3.75f, 1, 3.1f, 3, 9, 3);                             // air tanks
                body.texOffs(64, 0).mirror().addBox(0.75f, 1, 3.1f, 3, 9, 3).mirror(false);
                body.texOffs(64, 12).addBox(-3.25f, -1, 3.6f, 2, 2, 2);                           // valves
                body.texOffs(64, 12).mirror().addBox(1.25f, -1, 3.6f, 2, 2, 2).mirror(false);
                body.texOffs(80, 8).addBox(-5.2f, -0.8f, 4.1f, 3, 1, 1);                          // hose: valve to shoulder
                body.texOffs(80, 0).addBox(-5.2f, -0.8f, -1, 1, 1, 5);                            // hose: over the shoulder
                for (CubeListBuilder arm : new CubeListBuilder[]{rightArm, leftArm}) {
                    boolean left = arm == leftArm;
                    float x = left ? -1 : -3;
                    arm.mirror(left);
                    arm.texOffs(0, 32).addBox(x, -2, -2, 4, 12, 4, new CubeDeformation(1.01f));  // sleeve
                    arm.texOffs(32, 32).addBox(x, 5, -2, 4, 1, 4, new CubeDeformation(1.6f));    // cuff
                    arm.texOffs(16, 32).addBox(x, 6, -2, 4, 4, 4, new CubeDeformation(1.35f));   // glove
                    arm.mirror(false);
                }
            }
            case LEGS -> {
                body.texOffs(48, 32).addBox(-4, 9, -2, 8, 3, 4, new CubeDeformation(0.6f));      // waist belt
                for (CubeListBuilder leg : new CubeListBuilder[]{rightLeg, leftLeg}) {
                    leg.mirror(leg == leftLeg);
                    leg.texOffs(0, 48).addBox(-2, 0, -2, 4, 12, 4, new CubeDeformation(0.55f));  // trouser leg
                    leg.texOffs(16, 48).addBox(-2, 3.5f, -3.2f, 4, 3, 1, new CubeDeformation(0.2f)); // knee pad
                    leg.mirror(false);
                }
            }
            case FEET -> {
                for (CubeListBuilder leg : new CubeListBuilder[]{rightLeg, leftLeg}) {
                    leg.mirror(leg == leftLeg);
                    leg.texOffs(32, 48).addBox(-2, 7, -2, 4, 5, 4, new CubeDeformation(0.95f));  // boot
                    leg.texOffs(72, 48).addBox(-2, 9.5f, -3.6f, 4, 2, 1, new CubeDeformation(0.6f)); // toe cap
                    leg.texOffs(48, 48).addBox(-2.5f, 12, -3.5f, 5, 1, 5, new CubeDeformation(0.25f)); // sole
                    leg.mirror(false);
                }
            }
            default -> { }
        }

        PartDefinition headPart = root.addOrReplaceChild("head", head, PartPose.ZERO);
        if (visorWings) {
            // side panes angled back so the visor wraps around the face
            headPart.addOrReplaceChild("visor_right", CubeListBuilder.create().texOffs(48, 0).addBox(-1, -2, -0.5f, 2, 4, 1),
                    PartPose.offsetAndRotation(-3.6f, -5,  -5.15f, 0, 0.6f, 0));
            headPart.addOrReplaceChild("visor_left", CubeListBuilder.create().texOffs(48, 0).mirror().addBox(-1, -2, -0.5f, 2, 4, 1),
                    PartPose.offsetAndRotation(3.6f, -5,  -5.15f, 0, -0.6f, 0));
        }
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("body", body, PartPose.ZERO);
        root.addOrReplaceChild("right_arm", rightArm, PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", leftArm, PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", rightLeg, PartPose.offset(-1.9f, 12, 0));
        root.addOrReplaceChild("left_leg", leftLeg, PartPose.offset(1.9f, 12, 0));
        return LayerDefinition.create(mesh, TEX_W, TEX_H);
    }

    private HazmatSuitModel() { }
}
