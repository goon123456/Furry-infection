package com.latexoutbreak.gas;

import com.latexoutbreak.LatexOutbreak;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;

/** A rubber gas mask with twin filter canisters, drawn with its own 3D model (GasMaskModel). */
public class GasMaskItem extends ArmorItem {
    public static final ResourceLocation TEXTURE = LatexOutbreak.id("textures/models/armor/gas_mask.png");

    public GasMaskItem(Holder<ArmorMaterial> material, Properties properties) {
        super(material, Type.HELMET, properties);
    }

    @Override
    public ResourceLocation getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, ArmorMaterial.Layer layer, boolean inner) {
        return TEXTURE;
    }
}
