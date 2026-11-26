package com.simibubi.create.content.logistics.vault;

import net.createmod.catnip.animation.LerpedFloat.Chaser;
import net.minecraft.nbt.CompoundTag;

import java.util.Arrays;

public class BlasterData {
	public boolean needsHeatLevelUpdate;
	public boolean inventoryLocked;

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
		needsHeatLevelUpdate = nbt.getBoolean("Update");
		inventoryLocked = nbt.getBoolean("InvLock");
	}

	public CompoundTag write() {
		CompoundTag nbt = new CompoundTag();
		nbt.putBoolean("Update", needsHeatLevelUpdate);
		nbt.putBoolean("InvLock", inventoryLocked);
		return nbt;
	}
}
