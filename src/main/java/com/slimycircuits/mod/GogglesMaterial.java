package com.slimycircuits.mod;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;

/** Signal Goggles: worn for the strength labels, no armor value. */
public final class GogglesMaterial implements ArmorMaterial {
    public static final GogglesMaterial INSTANCE = new GogglesMaterial();

    private GogglesMaterial() {}

    @Override public int getDurabilityForType(ArmorItem.Type type) { return 0; }
    @Override public int getDefenseForType(ArmorItem.Type type) { return 0; }
    @Override public int getEnchantmentValue() { return 0; }
    @Override public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_LEATHER; }
    @Override public Ingredient getRepairIngredient() { return Ingredient.EMPTY; }
    @Override public String getName() { return SlimyCircuits.MOD_ID + ":signal_goggles"; }
    @Override public float getToughness() { return 0; }
    @Override public float getKnockbackResistance() { return 0; }
}
