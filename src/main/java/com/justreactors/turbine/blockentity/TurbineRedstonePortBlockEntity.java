package com.justreactors.turbine.blockentity;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import com.justreactors.JustReactorsConfig;
import com.justreactors.registry.ModBlockEntities;
import com.justreactors.turbine.TurbineRedstonePortMode;
import com.justreactors.turbine.block.TurbineRedstonePortBlock;
import com.justreactors.turbine.menu.TurbineRedstonePortMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.state.BlockState;
import com.justreactors.compat.nbt.ValueInput;
import com.justreactors.compat.nbt.ValueOutput;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

/**
 * Configurable redstone automation port for Steam Turbines:
 * supports ON/OFF toggle, coil engagement, analog steam flow scaling, and RPM/energy threshold outputs.
 */
public class TurbineRedstonePortBlockEntity extends TurbinePartBlockEntity implements MenuProvider {
    private TurbineRedstonePortMode mode = TurbineRedstonePortMode.TOGGLE_ON_SIGNAL;
    private int thresholdPercent = 50;
    private int emittedSignal = 0;
    private int lastInputSignal = 0;

    public TurbineRedstonePortBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TURBINE_REDSTONE_PORT.get(), pos, state);
    }

    @Override
    public void setControllerPos(@Nullable BlockPos controllerPos) {
        BlockPos previous = getControllerPos();
        super.setControllerPos(controllerPos);
        if (!Objects.equals(previous, controllerPos)) resyncInput();
    }

    /** Re-reads the current redstone level and forces it through the port. */
    public void resyncInput() {
        if (level == null || level.isClientSide()) return;
        int signal = Math.max(0, Math.min(15, level.getBestNeighborSignal(worldPosition)));
        lastInputSignal = -1;
        onNeighborSignal(signal);
        if (!mode.isOutput()) updatePoweredState(signal > 0);
    }

    public void onRedstoneChanged(boolean powered) {
        onRedstoneInput(powered ? 15 : 0);
    }

    /**
     * Called by the block on neighbor updates. Only reacts when the input signal actually changes, so a
     * neighbor update without a signal change (e.g. the controller toggling its own block state) does not
     * switch the machine off.
     */
    public void onNeighborSignal(int signal) {
        if (Math.max(0, Math.min(15, signal)) != lastInputSignal) onRedstoneInput(signal);
    }

    public void onRedstoneInput(int signal) {
        int clamped = Math.max(0, Math.min(15, signal));
        this.lastInputSignal = clamped;
        if (mode.isOutput()) return;

        TurbineControllerBlockEntity controller = getController();
        if (controller == null) return;

        switch (mode) {
            case TOGGLE_ON_SIGNAL -> controller.setActive(clamped > 0);
            case TOGGLE_COILS_SIGNAL -> controller.setInductorEngaged(clamped > 0);
            case FLOW_RATE_SIGNAL -> {
                int maxFlow = JustReactorsConfig.get(JustReactorsConfig.TURBINE_MAX_STEAM_FLOW);
                controller.setMaxSteamFlowMb((int) Math.round(clamped * (double) maxFlow / 15.0));
            }
            default -> {
            }
        }
    }

    public void tickOutput(TurbineControllerBlockEntity controller) {
        if (level == null || level.isClientSide()) return;
        if (!mode.isOutput()) {
            if (emittedSignal != 0) {
                setEmittedSignal(0);
            }
            return;
        }

        boolean conditionMet = evaluateCondition(controller);
        setEmittedSignal(conditionMet ? 15 : 0);
    }

    private boolean evaluateCondition(TurbineControllerBlockEntity controller) {
        return switch (mode) {
            case OUTPUT_RPM_ABOVE -> controller.getSimulation().getRpm() >= thresholdPercent * 30.0;
            case OUTPUT_RPM_BELOW -> controller.getSimulation().getRpm() < thresholdPercent * 30.0;
            case OUTPUT_ENERGY_ABOVE -> energyPercent(controller) >= thresholdPercent;
            case OUTPUT_ENERGY_BELOW -> energyPercent(controller) < thresholdPercent;
            default -> false;
        };
    }

    private static double energyPercent(TurbineControllerBlockEntity controller) {
        int maxFe = Math.max(1, controller.getEnergyStorage().getMaxEnergyStored());
        return (controller.getEnergyStorage().getEnergyStored() * 100.0) / maxFe;
    }

    private void setEmittedSignal(int next) {
        if (emittedSignal == next) return;
        emittedSignal = next;
        updatePoweredState(next > 0);
        if (level != null) {
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }
        setChanged();
    }

    private void updatePoweredState(boolean powered) {
        if (level == null || level.isClientSide()) return;
        BlockState state = getBlockState();
        if (state.hasProperty(TurbineRedstonePortBlock.POWERED)
                && state.getValue(TurbineRedstonePortBlock.POWERED) != powered) {
            level.setBlock(worldPosition, state.setValue(TurbineRedstonePortBlock.POWERED, powered), 3);
        }
    }

    public TurbineRedstonePortMode getMode() {
        return mode;
    }

    public void setMode(TurbineRedstonePortMode newMode) {
        if (this.mode == newMode) return;
        this.mode = newMode;
        setChanged();
        if (level != null && !level.isClientSide()) {
            if (newMode.isOutput()) {
                TurbineControllerBlockEntity ctrl = getController();
                if (ctrl != null) {
                    tickOutput(ctrl);
                } else {
                    setEmittedSignal(0);
                }
            } else {
                setEmittedSignal(0);
                int sig = level.getBestNeighborSignal(worldPosition);
                updatePoweredState(sig > 0);
                onRedstoneInput(sig);
            }
        }
    }

    public int getThresholdPercent() {
        return thresholdPercent;
    }

    public void setThresholdPercent(int thresholdPercent) {
        int clamped = Math.max(0, Math.min(100, thresholdPercent));
        if (this.thresholdPercent != clamped) {
            this.thresholdPercent = clamped;
            setChanged();
            TurbineControllerBlockEntity ctrl = getController();
            if (ctrl != null && level != null && !level.isClientSide()) {
                tickOutput(ctrl);
            }
        }
    }

    public void adjustThreshold(int delta) {
        setThresholdPercent(this.thresholdPercent + delta);
    }

    public int getEmittedSignal() {
        return emittedSignal;
    }

    public int getCurrentDisplaySignal() {
        return mode.isOutput() ? emittedSignal : lastInputSignal;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.justreactors.turbine_redstone_port");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new TurbineRedstonePortMenu(containerId, playerInventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ValueOutput output = new ValueOutput(tag, registries);
        output.putInt("Mode", mode.ordinal());
        output.putInt("Threshold", thresholdPercent);
        output.putInt("LastInputSignal", lastInputSignal);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ValueInput input = new ValueInput(tag, registries);
        this.mode = TurbineRedstonePortMode.byOrdinal(input.getIntOr("Mode", 0));
        this.thresholdPercent = Math.max(0, Math.min(100, input.getIntOr("Threshold", 50)));
        this.lastInputSignal = Math.max(-1, Math.min(15, input.getIntOr("LastInputSignal", 0)));
    }
}
