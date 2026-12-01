package com.justreactors.blockentity;

import com.justreactors.JustReactorsConfig;
import com.justreactors.block.CyaniteReprocessorBlock;
import com.justreactors.datagen.ModTags;
import com.justreactors.menu.CyaniteReprocessorMenu;
import com.justreactors.registry.ModBlockEntities;
import com.justreactors.registry.ModItems;
import com.justreactors.transfer.ReactorEnergyStorage;
import com.justreactors.transfer.ReactorFluidTank;
import com.justreactors.transfer.ReactorItemHandler;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.DelegatingResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jetbrains.annotations.Nullable;

/**
 * Reprocesses 2 Cyanite Ingots + 1,000 mB Water + 20,000 FE -> 1 Blutonium Ingot.
 */
public class CyaniteReprocessorBlockEntity extends BlockEntity implements MenuProvider {
    public static final int SLOT_INPUT = 0;
    public static final int SLOT_OUTPUT = 1;
    public static final int CYANITE_PER_OP = 2;

    private final ReactorItemHandler inventory = new ReactorItemHandler(2) {
        @Override
        protected void onSlotChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == SLOT_INPUT && (stack.is(ModItems.CYANITE_INGOT.get()) || stack.is(ModTags.INGOTS_CYANITE));
        }
    };

    private final ResourceHandler<ItemResource> automationHandler = new DelegatingResourceHandler<>(inventory) {
        @Override
        public int insert(int slot, ItemResource resource, int amount, TransactionContext transaction) {
            return slot == SLOT_INPUT ? super.insert(slot, resource, amount, transaction) : 0;
        }

        @Override
        public int extract(int slot, ItemResource resource, int amount, TransactionContext transaction) {
            return slot == SLOT_OUTPUT ? super.extract(slot, resource, amount, transaction) : 0;
        }

        // DelegatingResourceHandler forwards the slotless overloads straight to the wrapped handler,
        // which would let pipes extract the cyanite input. Route them through the restricted slots.
        @Override
        public int insert(ItemResource resource, int amount, TransactionContext transaction) {
            return insert(SLOT_INPUT, resource, amount, transaction);
        }

        @Override
        public int extract(ItemResource resource, int amount, TransactionContext transaction) {
            return extract(SLOT_OUTPUT, resource, amount, transaction);
        }
    };

    private final ReactorFluidTank waterTank = new ReactorFluidTank(8_000, stack -> stack.is(Fluids.WATER), this::setChanged);
    private final ReactorEnergyStorage energyStorage = new ReactorEnergyStorage(100_000, 2_000, 0, this::setChanged);

    private int progress = 0;

    public CyaniteReprocessorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CYANITE_REPROCESSOR.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CyaniteReprocessorBlockEntity reprocessor) {
        int totalTicks = JustReactorsConfig.get(JustReactorsConfig.REPROCESSOR_TICKS);
        int energyCost = JustReactorsConfig.get(JustReactorsConfig.REPROCESSOR_ENERGY_COST);
        int waterCost = JustReactorsConfig.get(JustReactorsConfig.REPROCESSOR_WATER_COST);
        int fePerTick = Math.max(1, energyCost / Math.max(1, totalTicks));

        boolean active = false;
        if (reprocessor.canProcess(waterCost)) {
            if (reprocessor.energyStorage.consumeEnergy(fePerTick)) {
                active = true;
                reprocessor.progress++;
                if (reprocessor.progress >= totalTicks) {
                    reprocessor.progress = 0;
                    reprocessor.completeProcess(waterCost);
                }
                reprocessor.setChanged();
            }
        } else if (reprocessor.progress > 0) {
            reprocessor.progress = 0;
            reprocessor.setChanged();
        }

        if (state.getValue(CyaniteReprocessorBlock.LIT) != active) {
            level.setBlock(pos, state.setValue(CyaniteReprocessorBlock.LIT, active), 3);
        }
    }

    private boolean canProcess(int waterCost) {
        ItemStack in = inventory.getStackInSlot(SLOT_INPUT);
        if (in.isEmpty() || in.getCount() < CYANITE_PER_OP) return false;
        if (!(in.is(ModItems.CYANITE_INGOT.get()) || in.is(ModTags.INGOTS_CYANITE))) return false;
        if (waterTank.getFluidAmount() < waterCost) return false;
        ItemStack out = inventory.getStackInSlot(SLOT_OUTPUT);
        if (out.isEmpty()) return true;
        return out.is(ModItems.BLUTONIUM_INGOT.get()) && out.getCount() < out.getMaxStackSize();
    }

    private void completeProcess(int waterCost) {
        ItemStack in = inventory.getStackInSlot(SLOT_INPUT);
        if (in.getCount() == CYANITE_PER_OP) {
            inventory.setStackInSlot(SLOT_INPUT, ItemStack.EMPTY);
        } else {
            inventory.setStackInSlot(SLOT_INPUT, in.copyWithCount(in.getCount() - CYANITE_PER_OP));
        }

        waterTank.drainInternal(waterCost);

        ItemStack out = inventory.getStackInSlot(SLOT_OUTPUT);
        if (out.isEmpty()) {
            inventory.setStackInSlot(SLOT_OUTPUT, new ItemStack(ModItems.BLUTONIUM_INGOT.get(), 1));
        } else {
            inventory.setStackInSlot(SLOT_OUTPUT, out.copyWithCount(out.getCount() + 1));
        }
    }

    public ReactorItemHandler getInventory() {
        return inventory;
    }

    public ReactorFluidTank getWaterTank() {
        return waterTank;
    }

    public ReactorEnergyStorage getEnergyStorage() {
        return energyStorage;
    }

    public int getProgress() {
        return progress;
    }

    public int getMaxProgress() {
        return JustReactorsConfig.get(JustReactorsConfig.REPROCESSOR_TICKS);
    }

    @Nullable
    public ResourceHandler<ItemResource> getItemHandler(@Nullable Direction side) {
        return automationHandler;
    }

    @Nullable
    public ResourceHandler<FluidResource> getFluidHandler(@Nullable Direction side) {
        return waterTank;
    }

    @Nullable
    public EnergyHandler getEnergyHandler(@Nullable Direction side) {
        return energyStorage;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level != null && !level.isClientSide()) {
            SimpleContainer drops = new SimpleContainer(inventory.getSlots());
            for (int i = 0; i < inventory.getSlots(); i++) {
                drops.setItem(i, inventory.getStackInSlot(i));
            }
            Containers.dropContents(level, worldPosition, drops);
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.justreactors.cyanite_reprocessor");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new CyaniteReprocessorMenu(containerId, playerInventory, this);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        inventory.serialize(output.child("Inventory"));
        waterTank.save(output, "WaterTank");
        energyStorage.serialize(output);
        output.putInt("Progress", progress);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        input.child("Inventory").ifPresent(inventory::deserialize);
        waterTank.load(input, "WaterTank");
        energyStorage.deserialize(input);
        progress = input.getIntOr("Progress", 0);
    }
}
