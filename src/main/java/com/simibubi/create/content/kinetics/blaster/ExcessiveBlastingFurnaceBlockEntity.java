package com.simibubi.create.content.kinetics.blaster;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.Create;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.api.equipment.goggles.IHaveHoveringInformation;
import com.simibubi.create.content.contraptions.bearing.WindmillBearingBlockEntity.RotationDirection;
import com.simibubi.create.content.fluids.tank.SoundPool;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.content.kinetics.fan.processing.AllFanProcessingTypes;
import com.simibubi.create.content.kinetics.steamEngine.PoweredShaftBlockEntity;
import com.simibubi.create.content.kinetics.steamEngine.SteamJetParticleData;
import com.simibubi.create.content.logistics.vault.ItemVaultBlock;
import com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollOptionBehaviour;
import com.simibubi.create.foundation.utility.CreateLang;

import com.simibubi.create.infrastructure.config.AllConfigs;

import net.createmod.catnip.animation.LerpedFloat;
import net.createmod.catnip.animation.LerpedFloat.Chaser;
import net.createmod.catnip.math.AngleHelper;
import net.createmod.catnip.math.VecHelper;
import net.createmod.catnip.nbt.NBTHelper;
import net.createmod.catnip.platform.CatnipServices;
import net.createmod.catnip.theme.Color;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

import net.neoforged.neoforge.items.ItemStackHandler;

import org.jetbrains.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Objects;

import static com.simibubi.create.content.kinetics.blaster.ExcessiveBlastingFurnaceBlock.RUNNING;

public class ExcessiveBlastingFurnaceBlockEntity extends SmartBlockEntity implements IHaveHoveringInformation, IHaveGoggleInformation {
	public WeakReference<ItemVaultBlockEntity> source;

	float prevAngle = 0;
	public boolean running = false;

	private int processingTicks = -1;

	public ExcessiveBlastingFurnaceBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
		super(type, pos, state);
		source = new WeakReference<>(null);
		running = false;
	}

	public boolean sizeRequirementMet() {
		if (getVault() == null) {
			return false;
		}

		if (getVault().getWidth() < 3) {
			return false;
		}

		if (getVault().getHeight() < 3) {
			return false;
		}

		return true;
	}

	public void startProcessing() {
		processingTicks = 100;
		for (int i = 0; i < Objects.requireNonNull(source.get()).getControllerBE().getCapability().getCapability().getSlots(); i++) {
			Objects.requireNonNull(source.get()).getControllerBE().processingInv.setStackInSlot(i,
				Objects.requireNonNull(source.get()).getControllerBE().getCapability().getCapability().extractItem(i, 64, false));
		}
		source.get().clearContent();
	}

	@Override
	public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

	private void onDirectionChanged() {}

	@Override
	public void tick() {
		super.tick();
		ItemVaultBlockEntity vault = getVault();

		running = processingTicks > 0;

		if (running) {
			processingTicks--;
			source.get().blaster.inventoryLocked = true;

			CatnipServices.PLATFORM.executeOnClientOnly(() -> this::spawnParticles);

			if (!getBlockState().getValue(RUNNING)) {
				BlockState state = getBlockState().setValue(RUNNING, true);
				level.setBlock(getBlockPos(), state, 3);
			}

			if (Math.random() < 0.1) {
				AllSoundEvents.EBF_SMELT.playOnServer(level, getBlockPos(), 1, 0.9f + 0.2f * (float) Math.random());
			}
		}

		if (processingTicks == 0 && running) {
			running = false;
			Objects.requireNonNull(source.get()).blaster.inventoryLocked = false;

			ItemVaultBlockEntity controller = Objects.requireNonNull(source.get()).getControllerBE();

			int heat = controller.blaster.activeHeat;
			int stacks = Objects.requireNonNull(controller.getCapability().getCapability()).getSlots();

			int nonEmptyStacks = 0;
			for (int i = 0; i < controller.processingInv.getSlots(); i++) {
				if (controller.processingInv.getStackInSlot(i).isEmpty()) {
					nonEmptyStacks = i;
					break;
				}
			}

			int stacksToSmelt = stacks * heat / 18;

			int stacksToBurn = 0;
			if (nonEmptyStacks < stacksToSmelt) {
				stacksToBurn = stacksToSmelt - nonEmptyStacks;
			}

			for (int i = 0; i < stacks; i++) {
				ItemStack slot;

				if (controller.processingInv.getStackInSlot(i).isEmpty()) {
					continue;
				}

				if (stacksToBurn > 0) {
					slot = new ItemStack(AllItems.ASH.get(), controller.processingInv.getStackInSlot(i).getCount());

					stacksToBurn--;
				} else {
					if (stacksToSmelt > 0) {
						if (level == null) {
							continue;
						}

						slot = Objects.requireNonNull(AllFanProcessingTypes.BLASTING.process(controller.processingInv.getStackInSlot(i),
							level)).getFirst();
					} else {
						slot = controller.processingInv.getStackInSlot(i);
					}
				}

				controller.getCapability().getCapability().extractItem(i, 64, false);
				controller.getCapability().getCapability().insertItem(i, slot, false);
			}

			AllSoundEvents.STEAM.playOnServer(level, getBlockPos(), 1, 0.5f + 0.2f * (float) Math.random());

			if (getBlockState().getValue(RUNNING)) {
				BlockState state = getBlockState().setValue(RUNNING, false);
				level.setBlock(getBlockPos(), state, 3);
			}
			// recipe done ^^
		}

		if (vault == null || !isValid()) {
			if (level.isClientSide())
				return;
			return;
		}

		boolean verticalTarget = false;
		Axis targetAxis = Axis.X;
		verticalTarget = targetAxis == Axis.Y;

		BlockState blockState = getBlockState();
		if (!AllBlocks.STEAM_ENGINE.has(blockState))
			return;
		Direction facing = ExcessiveBlastingFurnaceBlock.getFacing(blockState);
		if (facing.getAxis() == Axis.Y)
			facing = blockState.getValue(ExcessiveBlastingFurnaceBlock.FACING);

		/*float efficiency = Mth.clamp(vault.boiler.getEngineEfficiency(vault.getHeight() * Mth.square(vault.getWidth())), 0, 1);

		int conveyedSpeedLevel =
			efficiency == 0 ? 1 : verticalTarget ? 1 : (int) GeneratingKineticBlockEntity.convertToDirection(1, facing);
		if (targetAxis == Axis.Z)
			conveyedSpeedLevel *= -1;
		if (movementDirection.get() == RotationDirection.COUNTER_CLOCKWISE)
			conveyedSpeedLevel *= -1;

		float shaftSpeed = shaft.getTheoreticalSpeed();
		if (shaft.hasSource() && shaftSpeed != 0 && conveyedSpeedLevel != 0
			&& (shaftSpeed > 0) != (conveyedSpeedLevel > 0)) {
			movementDirection.setValue(1 - movementDirection.get()
				.ordinal());
			conveyedSpeedLevel *= -1;
		}

		shaft.update(worldPosition, conveyedSpeedLevel, efficiency);

		if (!level.isClientSide)
			return;

		CatnipServices.PLATFORM.executeOnClientOnly(() -> this::spawnParticles);*/
	}

	@Override
	public void remove() {
		super.remove();
	}

	@Override
	@OnlyIn(Dist.CLIENT)
	protected AABB createRenderBoundingBox() {
		return super.createRenderBoundingBox().inflate(2);
	}

	public ItemVaultBlockEntity getVault() {
		ItemVaultBlockEntity vault = source.get();
		if (vault == null || vault.isRemoved()) {
			if (vault != null)
				source = new WeakReference<>(null);
			Direction facing = ExcessiveBlastingFurnaceBlock.getFacing(getBlockState());
			BlockEntity be = level.getBlockEntity(worldPosition.relative(facing.getOpposite()));
			if (be instanceof ItemVaultBlockEntity vaultBe)
				source = new WeakReference<>(vault = vaultBe);
		}
		if (vault == null)
			return null;
		return vault.getControllerBE();
	}

	public boolean isValid() {
		Direction dir = ExcessiveBlastingFurnaceBlock.getConnectedDirection(getBlockState()).getOpposite();

		Level level = getLevel();
		if (level == null)
			return false;

		return level.getBlockState(getBlockPos().relative(dir)).is(AllBlocks.ITEM_VAULT.get());
	}

	@OnlyIn(Dist.CLIENT)
	private void spawnParticles() {
		Direction facing = ExcessiveBlastingFurnaceBlock.getFacing(getBlockState());

		Vec3 offset = VecHelper.rotate(new Vec3(0, 0, 0.3).add(VecHelper.offsetRandomly(Vec3.ZERO, level.random, 1)
			.multiply(1, 1, 0)
			.normalize()
			.scale(.5f)), AngleHelper.verticalAngle(facing), Axis.X);
		offset = VecHelper.rotate(offset, AngleHelper.horizontalAngle(facing), Axis.Y);
		Vec3 v = offset.scale(.5f)
			.add(Vec3.atCenterOf(worldPosition));
		level.addParticle(ParticleTypes.SMOKE, v.x, v.y, v.z, 0, 0, 0);
	}

	@Override
	public boolean addToTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
		if (!sizeRequirementMet()) {
			CreateLang.translate("tooltip.excessive_blasting_furnace.too_small")
				.style(ChatFormatting.RED)
				.forGoggles(tooltip);

			return true;
		}

		if (source.get().getControllerBE().blaster.activeHeat == 0) {
			CreateLang.translate("tooltip.excessive_blasting_furnace.unheated")
				.style(ChatFormatting.RED)
				.forGoggles(tooltip);
		}

		return true;
	}

	@Override
	protected void read(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
		super.read(compound, registries, clientPacket);

		running = compound.getBoolean("Running");
		processingTicks = compound.getInt("ProcessingTicks");
	}

	@Override
	public void write(CompoundTag compound, HolderLookup.Provider registries, boolean clientPacket) {
		compound.putBoolean("Running", running);
		compound.putInt("ProcessingTicks", processingTicks);
	}
}
