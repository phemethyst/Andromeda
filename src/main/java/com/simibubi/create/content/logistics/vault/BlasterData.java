package com.simibubi.create.content.logistics.vault;

import net.createmod.catnip.animation.LerpedFloat.Chaser;
import net.minecraft.nbt.CompoundTag;

import java.util.Arrays;

public class BlasterData {
	public boolean needsHeatLevelUpdate;

	public void tick(ItemVaultBlockEntity controller) {

	}

	public void clear() {

	}

	public boolean isActive() {
		return false;
	}

	public boolean evaluate(ItemVaultBlockEntity controller) {
		return false;
	}

	public void read(CompoundTag nbt, int boilerSize) {

	}

	public CompoundTag write() {
		CompoundTag nbt = new CompoundTag();
		nbt.putBoolean("Update", needsHeatLevelUpdate);
		return nbt;
	}
}
