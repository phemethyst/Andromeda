package com.simibubi.create.content.logistics.vault;

import com.simibubi.create.Create;
import com.simibubi.create.api.boiler.BoilerHeater;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;

import net.createmod.catnip.animation.LerpedFloat.Chaser;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Arrays;

public class BlasterData {
	public boolean needsHeatLevelUpdate;
	public boolean inventoryLocked;
	public int activeHeat;

	public void tick(ItemVaultBlockEntity controller) {
		if (needsHeatLevelUpdate && updateTemperature(controller)) {
			controller.notifyUpdate();
		}
	}

	public void clear() {

	}

	public boolean updateTemperature(ItemVaultBlockEntity controller) {
		BlockPos controllerPos = controller.getBlockPos();
		Level level = controller.getLevel();
		needsHeatLevelUpdate = false;

		int prevActive = activeHeat;
		activeHeat = 0;

		for (int xOffset = 0; xOffset < controller.length; xOffset++) {
			for (int zOffset = 0; zOffset < controller.length; zOffset++) {
				BlockPos pos = controllerPos.offset(xOffset, -1, zOffset);
				BlockState blockState = level.getBlockState(pos);
				float heat = BoilerHeater.findHeat(level, pos, blockState);
				if (heat >= 0) {
					activeHeat += heat;
				}
			}
		}

		Create.LOGGER.info("ooh its getting hot like " + activeHeat + " hot in here");

		return prevActive != activeHeat;
	}

	public boolean isActive() {
		return false;
	}

	public boolean evaluate(ItemVaultBlockEntity controller) {
		needsHeatLevelUpdate = true;
		return true;
	}

	public void read(CompoundTag nbt, int boilerSize) {
		needsHeatLevelUpdate = nbt.getBoolean("Update");
		inventoryLocked = nbt.getBoolean("InvLock");
		activeHeat = nbt.getInt("ActiveHeat");
	}

	public CompoundTag write() {
		CompoundTag nbt = new CompoundTag();
		nbt.putBoolean("Update", needsHeatLevelUpdate);
		nbt.putBoolean("InvLock", inventoryLocked);
		nbt.putInt("ActiveHeat", activeHeat);
		return nbt;
	}
}
