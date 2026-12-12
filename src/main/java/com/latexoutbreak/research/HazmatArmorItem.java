package com.latexoutbreak.research;

import com.latexoutbreak.LatexOutbreak;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;

/** A Hazmat Suit piece. Every piece draws from one texture laid out for the suit's own 3D model (HazmatSuitModel). */
public class HazmatArmorItem extends ArmorItem {
    public static final ResourceLocation TEXTURE = LatexOutbreak.id("textures/models/armor/hazmat_suit.png");

    public HazmatArmorItem(Holder<ArmorMaterial> material, Type type, Properties properties) {
        super(material, type, properties);
    }

    @Override
    public ResourceLocation getArmorTexture(ItemStack stack, Entity entity, EquipmentSlot slot, ArmorMaterial.Layer layer, boolean inner) {
        return TEXTURE;
    }
}
