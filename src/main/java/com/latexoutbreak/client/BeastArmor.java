package com.latexoutbreak.client;

import com.latexoutbreak.client.model.AnthroBeastModel;
import com.latexoutbreak.client.model.BeastArmorModels;
import com.latexoutbreak.infection.Strain;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/**
 * Armour on a transformed player. The normal armour is a human-shaped shell, which floats around a beast's
 * tapered body and bent legs and swallows its head. This draws armour rebuilt around the beast's own boxes
 * ({@link BeastArmorModels}) with the item's normal textures, dye, trim and enchantment glint, and follows the
 * body's pose part by part. HumanoidArmorLayerMixin turns the normal armour off for the same pieces.
 */
public final class BeastArmor {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.HEAD};

    /** A fitted piece tied to the body it follows: for every armour part, the body part whose pose it copies. */
    private record Bound(ModelPart root, ModelPart[] armour, ModelPart[] body) { }

    private static final Map<Strain, Map<EquipmentSlot, Bound>> FITS = new EnumMap<>(Strain.class);

    /**
     * Whether this player's armour in a slot is drawn fitted to their beast form (so the normal armour must not
     * be). False for humans, for body parts the transformation hasn't reached yet, and for armour that brings
     * its own model, which is left exactly as its mod draws it.
     */
    public static boolean handles(AbstractClientPlayer player, EquipmentSlot slot) {
        Strain strain = LatexPlayerFeature.beastStrain(player);
        if (strain == null) return false;
        float p = LatexPlayerFeature.transformProgress(player);
        if (p >= 0 && p < revealedAt(slot)) return false;
        ItemStack stack = player.getItemBySlot(slot);
        return fitted(player, stack, slot, LatexPlayerFeature.modelFor(strain));
    }

    private static float revealedAt(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> LatexPlayerFeature.HEAD_AT;
            case CHEST -> LatexPlayerFeature.BODY_AT;
            default -> LatexPlayerFeature.LEGS_AT;
        };
    }

    private static boolean fitted(AbstractClientPlayer player, ItemStack stack, EquipmentSlot slot, AnthroBeastModel<AbstractClientPlayer> model) {
        if (!(stack.getItem() instanceof ArmorItem armor) || armor.getEquipmentSlot() != slot) return false;
        // An item that swaps in a model of its own hands back something other than the one it was offered.
        return ClientHooks.getArmorModel(player, stack, slot, model) == model;
    }

    /** Draws every armour piece the player wears, on the beast model as it is posed right now. */
    public static void render(AnthroBeastModel<AbstractClientPlayer> model, Strain strain, AbstractClientPlayer player,
                              PoseStack matrices, MultiBufferSource buffers, int light) {
        for (EquipmentSlot slot : SLOTS) {
            ItemStack stack = player.getItemBySlot(slot);
            if (!handles(player, slot)) continue;
            Bound fit = FITS.computeIfAbsent(strain, s -> new EnumMap<>(EquipmentSlot.class))
                    .computeIfAbsent(slot, s -> bind(BeastArmorModels.create(strain, s), model));
            if (fit.armour.length == 0) continue; // nowhere to wear it: boots on a serpent
            for (int i = 0; i < fit.armour.length; i++) {
                fit.armour[i].copyFrom(fit.body[i]);
                fit.armour[i].visible = fit.body[i].visible;
            }
            draw(fit.root, (ArmorItem) stack.getItem(), stack, slot, player, matrices, buffers, light);
        }
    }

    private static Bound bind(BeastArmorModels.Fit fit, AnthroBeastModel<AbstractClientPlayer> model) {
        String[] paths = fit.paths();
        ModelPart[] armour = new ModelPart[paths.length], body = new ModelPart[paths.length];
        for (int i = 0; i < paths.length; i++) {
            String[] names = paths[i].split("/");
            ModelPart a = fit.root().getChild(names[0]);
            ModelPart b = switch (names[0]) {
                case "head" -> model.head;
                case "body" -> model.body;
                case "right_arm" -> model.rightArm;
                case "left_arm" -> model.leftArm;
                case "right_leg" -> model.rightLeg;
                case "left_leg" -> model.leftLeg;
                default -> throw new IllegalStateException("armour on an unknown part: " + paths[i]);
            };
            for (int n = 1; n < names.length; n++) {
                a = a.getChild(names[n]);
                b = b.getChild(names[n]);
            }
            armour[i] = a;
            body[i] = b;
        }
        return new Bound(fit.root(), armour, body);
    }

    /** The same passes as the normal armour layer: each texture layer in its tint, then the trim, then the glint. */
    private static void draw(ModelPart piece, ArmorItem armor, ItemStack stack, EquipmentSlot slot, AbstractClientPlayer player,
                             PoseStack matrices, MultiBufferSource buffers, int light) {
        boolean inner = slot == EquipmentSlot.LEGS; // leggings use the second texture
        ArmorMaterial material = armor.getMaterial().value();
        IClientItemExtensions extensions = IClientItemExtensions.of(stack);
        int fallback = extensions.getDefaultDyeColor(stack);
        for (int i = 0; i < material.layers().size(); i++) {
            ArmorMaterial.Layer layer = material.layers().get(i);
            int tint = extensions.getArmorLayerTintColor(stack, player, layer, i, fallback);
            if (tint == 0) continue;
            ResourceLocation texture = ClientHooks.getArmorTexture(player, stack, layer, inner, slot);
            piece.render(matrices, buffers.getBuffer(RenderType.armorCutoutNoCull(texture)), light, OverlayTexture.NO_OVERLAY, tint);
        }
        ArmorTrim trim = stack.get(DataComponents.TRIM);
        if (trim != null) {
            TextureAtlasSprite sprite = Minecraft.getInstance().getModelManager().getAtlas(Sheets.ARMOR_TRIMS_SHEET)
                    .getSprite(inner ? trim.innerTexture(armor.getMaterial()) : trim.outerTexture(armor.getMaterial()));
            VertexConsumer consumer = sprite.wrap(buffers.getBuffer(Sheets.armorTrimsSheet(trim.pattern().value().decal())));
            piece.render(matrices, consumer, light, OverlayTexture.NO_OVERLAY);
        }
        if (stack.hasFoil()) {
            piece.render(matrices, buffers.getBuffer(RenderType.armorEntityGlint()), light, OverlayTexture.NO_OVERLAY);
        }
    }

    private BeastArmor() { }
}
