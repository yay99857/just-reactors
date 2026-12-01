package com.justreactors.gametest;

import com.justreactors.JustReactors;
import com.justreactors.block.ReactorControlRodBlock;
import com.justreactors.block.ReactorCoolantPortBlock;
import com.justreactors.block.ReactorFuelRodBlock;
import com.justreactors.block.ReactorGlassBlock;
import com.justreactors.multiblock.CasingPart;
import com.justreactors.multiblock.ConnectedGlassBlock;
import com.justreactors.multiblock.MultiblockTrim;
import com.justreactors.demo.DemoSetup;
import com.justreactors.blockentity.CyaniteReprocessorBlockEntity;
import com.justreactors.blockentity.ReactorAccessPortBlockEntity;
import com.justreactors.blockentity.ReactorControlRodBlockEntity;
import com.justreactors.blockentity.ReactorControllerBlockEntity;
import com.justreactors.blockentity.ReactorRedstonePortBlockEntity;
import com.justreactors.datagen.ModTags;
import com.justreactors.reactor.ReactorMode;
import com.justreactors.reactor.ReactorModerator;
import com.justreactors.reactor.ReactorSimulation;
import com.justreactors.reactor.ReactorStructure;
import com.justreactors.reactor.RedstonePortMode;
import com.justreactors.registry.ModBlocks;
import com.justreactors.registry.ModFluids;
import com.justreactors.registry.ModItems;
import com.justreactors.turbine.TurbineCoil;
import com.justreactors.turbine.TurbineRedstonePortMode;
import com.justreactors.turbine.TurbineSimulation;
import com.justreactors.turbine.TurbineVentMode;
import com.justreactors.turbine.block.TurbineFluidPortBlock;
import com.justreactors.turbine.block.TurbineRotorBladeBlock;
import com.justreactors.turbine.block.TurbineRotorShaftBlock;
import com.justreactors.turbine.blockentity.TurbineControllerBlockEntity;
import com.justreactors.turbine.blockentity.TurbineRedstonePortBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class ReactorGameTests {
    private static final Identifier STRUCTURE = JustReactors.id("empty");
    private static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS =
            DeferredRegister.create(Registries.TEST_FUNCTION, JustReactors.MOD_ID);

    private record NamedTest(String name, Consumer<GameTestHelper> body, int timeoutTicks) {
    }

    private static final List<NamedTest> TESTS = List.of(
            new NamedTest("assemble_minimal_3x3x3", ReactorGameTests::assembleMinimal3x3x3, 40),
            new NamedTest("reject_missing_control_rod", ReactorGameTests::rejectMissingControlRod, 40),
            new NamedTest("generate_energy_from_uranium", ReactorGameTests::generateEnergyFromUranium, 80),
            new NamedTest("control_rod_100_stops_burn", ReactorGameTests::controlRod100StopsBurn, 60),
            new NamedTest("moderators_boost_output", ReactorGameTests::moderatorsBoostOutput, 100),
            new NamedTest("eject_waste_to_access_port", ReactorGameTests::ejectWasteToAccessPort, 40),
            new NamedTest("redstone_port_toggles_reactor", ReactorGameTests::redstonePortTogglesReactor, 40),
            new NamedTest("redstone_port_resyncs_input", ReactorGameTests::redstonePortResyncsInput, 40),
            new NamedTest("automation_slotless_io_respects_slots", ReactorGameTests::automationSlotlessIoRespectsSlots, 40),
            new NamedTest("active_steam_respects_heat_budget", ReactorGameTests::activeSteamRespectsHeatBudget, 40),
            new NamedTest("assemble_5x5x5_checkerboard_reactor", ReactorGameTests::assemble5x5x5CheckerboardReactor, 100),
            new NamedTest("active_reactor_boils_water_to_steam", ReactorGameTests::activeReactorBoilsWaterToSteam, 100),
            new NamedTest("turbine_assembles_and_generates_fe", ReactorGameTests::turbineAssemblesAndGeneratesFe, 100),
            new NamedTest("cyanite_reprocessor_makes_blutonium", ReactorGameTests::cyaniteReprocessorMakesBlutonium, 140),
            new NamedTest("demo_setup_closed_loop_turbine", ReactorGameTests::demoSetupClosedLoopTurbine, 120),
            new NamedTest("redstone_port_output_energy_threshold", ReactorGameTests::redstonePortOutputEnergyThreshold, 40),
            new NamedTest("redstone_port_analog_control_rods", ReactorGameTests::redstonePortAnalogControlRods, 40),
            new NamedTest("datapack_moderators_and_coils_loaded", ReactorGameTests::datapackModeratorsAndCoilsLoaded, 40),
            new NamedTest("turbine_shutdown_spins_down", ReactorGameTests::turbineShutdownSpinsDown, 80),
            new NamedTest("turbine_redstone_port_controls_and_outputs", ReactorGameTests::turbineRedstonePortControlsAndOutputs, 40),
            new NamedTest("turbine_vent_modes", ReactorGameTests::turbineVentModes, 40),
            new NamedTest("jei_display_entries_populated", ReactorGameTests::jeiDisplayEntriesPopulated, 40),
            new NamedTest("reactor_coolant_makes_hot_coolant", MultiblockGameTests::reactorCoolantMakesHotCoolant, 100),
            new NamedTest("reactor_outlet_rejects_insertion", MultiblockGameTests::reactorOutletRejectsInsertion, 40),
            new NamedTest("heat_exchanger_cools_and_boils", MultiblockGameTests::heatExchangerCoolsAndBoils, 60),
            new NamedTest("heat_exchanger_needs_tubes", MultiblockGameTests::heatExchangerNeedsTubes, 40),
            new NamedTest("heat_exchanger_stops_without_water", MultiblockGameTests::heatExchangerStopsWithoutWater, 60),
            new NamedTest("battery_stores_and_releases_energy", MultiblockGameTests::batteryStoresAndReleasesEnergy, 40),
            new NamedTest("battery_sensor_follows_charge", MultiblockGameTests::batterySensorFollowsCharge, 60),
            new NamedTest("battery_keeps_energy_across_reassembly", MultiblockGameTests::batteryKeepsEnergyAcrossReassembly, 40),
            new NamedTest("reactor_visual_states_update_on_assembly", ReactorGameTests::reactorVisualStatesUpdateOnAssembly, 60),
            new NamedTest("all_multiblocks_trim_and_connected_glass", ReactorGameTests::allMultiblocksTrimAndConnectedGlass, 80)
    );

    private ReactorGameTests() {
    }

    public static void register(IEventBus modEventBus) {
        for (NamedTest test : TESTS) {
            FUNCTIONS.register(test.name(), () -> test.body());
        }
        FUNCTIONS.register(modEventBus);
        modEventBus.addListener(ReactorGameTests::registerTests);
    }

    private static void registerTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> env = event.registerEnvironment(JustReactors.id("default"));
        for (NamedTest test : TESTS) {
            Identifier id = JustReactors.id(test.name());
            event.registerTest(id, new FunctionGameTestInstance(
                    ResourceKey.create(Registries.TEST_FUNCTION, id),
                    new TestData<>(env, STRUCTURE, test.timeoutTicks(), 0, true)));
        }
    }

    static BlockPos build3x3x3Public(GameTestHelper helper, int ox, int oy, int oz) {
        return build3x3x3(helper, ox, oy, oz);
    }

    /** Builds a valid 3x3x3 reactor with origin at (ox, oy, oz). Returns the relative Controller pos. */
    private static BlockPos build3x3x3(GameTestHelper helper, int ox, int oy, int oz) {
        for (int dx = 0; dx < 3; dx++) {
            for (int dy = 0; dy < 3; dy++) {
                for (int dz = 0; dz < 3; dz++) {
                    BlockPos p = new BlockPos(ox + dx, oy + dy, oz + dz);
                    if (dx == 1 && dy == 1 && dz == 1) {
                        helper.setBlock(p, ModBlocks.REACTOR_FUEL_ROD.get());
                    } else if (dx == 1 && dy == 2 && dz == 1) {
                        helper.setBlock(p, ModBlocks.REACTOR_CONTROL_ROD.get());
                    } else if (dx == 1 && dy == 1 && dz == 0) {
                        helper.setBlock(p, ModBlocks.REACTOR_CONTROLLER.get());
                    } else if (dx == 2 && dy == 1 && dz == 1) {
                        helper.setBlock(p, ModBlocks.REACTOR_POWER_TAP.get());
                    } else if (dx == 0 && dy == 1 && dz == 1) {
                        helper.setBlock(p, ModBlocks.REACTOR_ACCESS_PORT.get());
                    } else if (dx == 1 && dy == 1 && dz == 2) {
                        helper.setBlock(p, ModBlocks.REACTOR_REDSTONE_PORT.get());
                    } else {
                        helper.setBlock(p, ModBlocks.REACTOR_CASING.get());
                    }
                }
            }
        }
        return new BlockPos(ox + 1, oy + 1, oz);
    }

    /** Builds a 5x3x5 reactor with 1 center fuel rod and a given moderator block filling the interior. */
    private static BlockPos build5x3x5(GameTestHelper helper, int ox, int oy, int oz, Block moderator) {
        for (int dx = 0; dx < 5; dx++) {
            for (int dy = 0; dy < 3; dy++) {
                for (int dz = 0; dz < 5; dz++) {
                    BlockPos p = new BlockPos(ox + dx, oy + dy, oz + dz);
                    boolean onX = dx == 0 || dx == 4;
                    boolean onY = dy == 0 || dy == 2;
                    boolean onZ = dz == 0 || dz == 4;
                    int axes = (onX ? 1 : 0) + (onY ? 1 : 0) + (onZ ? 1 : 0);

                    if (axes >= 2) {
                        helper.setBlock(p, ModBlocks.REACTOR_CASING.get());
                    } else if (axes == 1) {
                        if (dx == 2 && dy == 1 && dz == 0) {
                            helper.setBlock(p, ModBlocks.REACTOR_CONTROLLER.get());
                        } else if (dx == 2 && dy == 2 && dz == 2) {
                            helper.setBlock(p, ModBlocks.REACTOR_CONTROL_ROD.get());
                        } else if (dx == 4 && dy == 1 && dz == 2) {
                            helper.setBlock(p, ModBlocks.REACTOR_POWER_TAP.get());
                        } else if (dx == 0 && dy == 1 && dz == 2) {
                            helper.setBlock(p, ModBlocks.REACTOR_ACCESS_PORT.get());
                        } else {
                            helper.setBlock(p, ModBlocks.REACTOR_CASING.get());
                        }
                    } else {
                        if (dx == 2 && dz == 2) {
                            helper.setBlock(p, ModBlocks.REACTOR_FUEL_ROD.get());
                        } else {
                            helper.setBlock(p, moderator);
                        }
                    }
                }
            }
        }
        return new BlockPos(ox + 2, oy + 1, oz);
    }

    private static void assembleMinimal3x3x3(GameTestHelper helper) {
        BlockPos ctrlPos = build3x3x3(helper, 1, 1, 1);
        ReactorControllerBlockEntity ctrl = helper.getBlockEntity(ctrlPos, ReactorControllerBlockEntity.class);
        if (!ctrl.tryAssemble() || !ctrl.isAssembled()) {
            helper.fail(Component.literal("Expected 3x3x3 reactor to assemble, got: " + ctrl.getLastValidationError()));
            return;
        }
        if (ctrl.getStructure().fuelRodCount() != 1 || ctrl.getStructure().powerTaps().size() != 1) {
            helper.fail(Component.literal("Unexpected structure counts"));
            return;
        }
        helper.succeed();
    }

    private static void rejectMissingControlRod(GameTestHelper helper) {
        BlockPos ctrlPos = build3x3x3(helper, 1, 1, 1);
        helper.setBlock(new BlockPos(2, 3, 2), ModBlocks.REACTOR_CASING.get());
        ReactorControllerBlockEntity ctrl = helper.getBlockEntity(ctrlPos, ReactorControllerBlockEntity.class);
        if (ctrl.tryAssemble() || ctrl.isAssembled()) {
            helper.fail(Component.literal("Reactor without Control Rod should NOT assemble"));
            return;
        }
        helper.succeed();
    }

    private static void generateEnergyFromUranium(GameTestHelper helper) {
        BlockPos ctrlPos = build3x3x3(helper, 1, 1, 1);
        ReactorControllerBlockEntity ctrl = helper.getBlockEntity(ctrlPos, ReactorControllerBlockEntity.class);
        ReactorAccessPortBlockEntity port = helper.getBlockEntity(new BlockPos(1, 2, 2), ReactorAccessPortBlockEntity.class);
        port.getInventory().setStackInSlot(ReactorAccessPortBlockEntity.SLOT_FUEL, new ItemStack(ModItems.URANIUM_INGOT.get(), 4));

        ctrl.tryAssemble();
        ctrl.setActive(true);

        helper.runAfterDelay(30, () -> {
            if (ctrl.getEnergyStorage().getEnergyStored() <= 0) {
                helper.fail(Component.literal("Expected reactor to generate FE after 30 ticks"));
                return;
            }
            if (ctrl.getSimulation().getFuelHeat() <= 20.0) {
                helper.fail(Component.literal("Expected core temperature to rise"));
                return;
            }
            BlockPos tapAbs = helper.absolutePos(new BlockPos(3, 2, 2));
            EnergyHandler cap = helper.getLevel().getCapability(Capabilities.Energy.BLOCK, tapAbs, null);
            if (cap == null || cap.getAmountAsInt() <= 0) {
                helper.fail(Component.literal("Expected Power Tap to expose stored FE"));
                return;
            }
            helper.succeed();
        });
    }

    private static void controlRod100StopsBurn(GameTestHelper helper) {
        BlockPos ctrlPos = build3x3x3(helper, 1, 1, 1);
        ReactorControllerBlockEntity ctrl = helper.getBlockEntity(ctrlPos, ReactorControllerBlockEntity.class);
        ReactorControlRodBlockEntity rod = helper.getBlockEntity(new BlockPos(2, 3, 2), ReactorControlRodBlockEntity.class);
        ctrl.tryAssemble();
        ctrl.getSimulation().setFuelMb(4_000.0);
        rod.setInsertion(100);
        ctrl.setActive(true);

        helper.runAfterDelay(20, () -> {
            if (ctrl.getSimulation().getFuelMb() < 3_999.9) {
                helper.fail(Component.literal("Expected 100% control rod insertion to stop fuel burn"));
                return;
            }
            helper.succeed();
        });
    }

    private static void moderatorsBoostOutput(GameTestHelper helper) {
        BlockPos airCtrlPos = build5x3x5(helper, 1, 1, 1, Blocks.AIR);
        BlockPos graphiteCtrlPos = build5x3x5(helper, 1, 5, 1, ModBlocks.GRAPHITE_BLOCK.get());

        ReactorControllerBlockEntity airCtrl = helper.getBlockEntity(airCtrlPos, ReactorControllerBlockEntity.class);
        ReactorControllerBlockEntity graphiteCtrl = helper.getBlockEntity(graphiteCtrlPos, ReactorControllerBlockEntity.class);

        airCtrl.tryAssemble();
        graphiteCtrl.tryAssemble();
        airCtrl.getSimulation().setFuelMb(4_000.0);
        graphiteCtrl.getSimulation().setFuelMb(4_000.0);
        airCtrl.setActive(true);
        graphiteCtrl.setActive(true);

        helper.runAfterDelay(60, () -> {
            int airFe = airCtrl.getEnergyStorage().getEnergyStored();
            int graphiteFe = graphiteCtrl.getEnergyStorage().getEnergyStored();
            if (graphiteFe <= airFe) {
                helper.fail(Component.literal("Expected Graphite moderated reactor (" + graphiteFe
                        + " FE) to outperform Air reactor (" + airFe + " FE)"));
                return;
            }
            helper.succeed();
        });
    }

    private static void ejectWasteToAccessPort(GameTestHelper helper) {
        BlockPos ctrlPos = build3x3x3(helper, 1, 1, 1);
        ReactorControllerBlockEntity ctrl = helper.getBlockEntity(ctrlPos, ReactorControllerBlockEntity.class);
        ReactorAccessPortBlockEntity port = helper.getBlockEntity(new BlockPos(1, 2, 2), ReactorAccessPortBlockEntity.class);
        port.setOutlet(true);

        ctrl.tryAssemble();
        ctrl.getSimulation().setWasteMb(2_500.0);
        ctrl.ejectWaste();

        ItemStack waste = port.getInventory().getStackInSlot(ReactorAccessPortBlockEntity.SLOT_WASTE);
        if (!waste.is(ModItems.CYANITE_INGOT.get()) || waste.getCount() != 2) {
            helper.fail(Component.literal("Expected 2 Cyanite Ingots ejected, got: " + waste));
            return;
        }
        helper.succeed();
    }

    private static void redstonePortTogglesReactor(GameTestHelper helper) {
        BlockPos ctrlPos = build3x3x3(helper, 1, 1, 1);
        ReactorControllerBlockEntity ctrl = helper.getBlockEntity(ctrlPos, ReactorControllerBlockEntity.class);
        ReactorRedstonePortBlockEntity rsPort = helper.getBlockEntity(new BlockPos(2, 2, 3), ReactorRedstonePortBlockEntity.class);
        ctrl.tryAssemble();

        rsPort.onRedstoneChanged(true);
        if (!ctrl.getSimulation().isActive()) {
            helper.fail(Component.literal("Expected redstone signal ON to activate reactor"));
            return;
        }
        rsPort.onRedstoneChanged(false);
        if (ctrl.getSimulation().isActive()) {
            helper.fail(Component.literal("Expected redstone signal OFF to deactivate reactor"));
            return;
        }
        helper.succeed();
    }

    private static void redstonePortResyncsInput(GameTestHelper helper) {
        BlockPos ctrlPos = build3x3x3(helper, 1, 1, 1);
        ReactorControllerBlockEntity ctrl = helper.getBlockEntity(ctrlPos, ReactorControllerBlockEntity.class);
        ReactorRedstonePortBlockEntity port = helper.getBlockEntity(
                new BlockPos(2, 2, 3), ReactorRedstonePortBlockEntity.class);
        ctrl.tryAssemble();
        port.setMode(RedstonePortMode.TOGGLE_ON_SIGNAL);

        BlockPos powerPos = new BlockPos(2, 2, 4);
        helper.setBlock(powerPos, Blocks.REDSTONE_BLOCK);
        port.resyncInput();
        if (!ctrl.getSimulation().isActive()) {
            helper.fail(Component.literal("Expected resync to activate reactor with a powered neighbor"));
            return;
        }

        helper.setBlock(powerPos, Blocks.AIR);
        port.resyncInput();
        if (ctrl.getSimulation().isActive()) {
            helper.fail(Component.literal("Expected resync to deactivate reactor after removing power"));
            return;
        }
        helper.succeed();
    }

    private static void automationSlotlessIoRespectsSlots(GameTestHelper helper) {
        build3x3x3(helper, 1, 1, 1);
        ReactorAccessPortBlockEntity port = helper.getBlockEntity(
                new BlockPos(1, 2, 2), ReactorAccessPortBlockEntity.class);
        port.getInventory().setStackInSlot(ReactorAccessPortBlockEntity.SLOT_FUEL,
                new ItemStack(ModItems.URANIUM_INGOT.get(), 4));

        var portHandler = port.getItemHandler(null);
        if (portHandler == null) {
            helper.fail(Component.literal("Expected access port item capability"));
            return;
        }
        try (Transaction tx = Transaction.openRoot()) {
            int extracted = portHandler.extract(ItemResource.of(new ItemStack(ModItems.URANIUM_INGOT.get())), 1, tx);
            if (extracted != 0) {
                helper.fail(Component.literal("Slotless extraction must not pull fuel from the input slot"));
                return;
            }
            tx.commit();
        }

        BlockPos reprocessorPos = new BlockPos(5, 2, 2);
        helper.setBlock(reprocessorPos, ModBlocks.CYANITE_REPROCESSOR.get());
        CyaniteReprocessorBlockEntity reprocessor = helper.getBlockEntity(
                reprocessorPos, CyaniteReprocessorBlockEntity.class);
        reprocessor.getInventory().setStackInSlot(CyaniteReprocessorBlockEntity.SLOT_INPUT,
                new ItemStack(ModItems.CYANITE_INGOT.get(), 2));

        var reprocessorHandler = reprocessor.getItemHandler(null);
        if (reprocessorHandler == null) {
            helper.fail(Component.literal("Expected reprocessor item capability"));
            return;
        }
        try (Transaction tx = Transaction.openRoot()) {
            int extracted = reprocessorHandler.extract(
                    ItemResource.of(new ItemStack(ModItems.CYANITE_INGOT.get())), 1, tx);
            if (extracted != 0) {
                helper.fail(Component.literal("Slotless extraction must not pull cyanite from the input slot"));
                return;
            }
            tx.commit();
        }
        helper.succeed();
    }

    private static void assemble5x5x5CheckerboardReactor(GameTestHelper helper) {
        BlockPos smallCtrlPos = build3x3x3(helper, 1, 1, 1);
        // 5x5x5 at (1, 5, 1) with 4 checkerboard fuel columns (12 fuel rods) + Graphite moderators
        int ox = 1, oy = 5, oz = 1;
        for (int dx = 0; dx < 5; dx++) {
            for (int dy = 0; dy < 5; dy++) {
                for (int dz = 0; dz < 5; dz++) {
                    BlockPos p = new BlockPos(ox + dx, oy + dy, oz + dz);
                    boolean onX = dx == 0 || dx == 4;
                    boolean onY = dy == 0 || dy == 4;
                    boolean onZ = dz == 0 || dz == 4;
                    int axes = (onX ? 1 : 0) + (onY ? 1 : 0) + (onZ ? 1 : 0);
                    boolean rodCol = (dx == 1 && dz == 1) || (dx == 3 && dz == 1) || (dx == 1 && dz == 3) || (dx == 3 && dz == 3);
                    if (axes >= 2) {
                        helper.setBlock(p, ModBlocks.REACTOR_CASING.get());
                    } else if (axes == 1) {
                        if (dx == 2 && dy == 1 && dz == 0) {
                            helper.setBlock(p, ModBlocks.REACTOR_CONTROLLER.get());
                        } else if (dy == 4 && rodCol) {
                            helper.setBlock(p, ModBlocks.REACTOR_CONTROL_ROD.get());
                        } else {
                            helper.setBlock(p, ModBlocks.REACTOR_CASING.get());
                        }
                    } else {
                        helper.setBlock(p, rodCol ? ModBlocks.REACTOR_FUEL_ROD.get() : ModBlocks.GRAPHITE_BLOCK.get());
                    }
                }
            }
        }
        ReactorControllerBlockEntity smallCtrl = helper.getBlockEntity(smallCtrlPos, ReactorControllerBlockEntity.class);
        ReactorControllerBlockEntity bigCtrl = helper.getBlockEntity(new BlockPos(ox + 2, oy + 1, oz), ReactorControllerBlockEntity.class);
        if (!bigCtrl.tryAssemble() || bigCtrl.getStructure().fuelRodCount() != 12) {
            helper.fail(Component.literal("Expected 5x5x5 checkerboard reactor with 12 fuel rods, error: " + bigCtrl.getLastValidationError()));
            return;
        }
        smallCtrl.tryAssemble();
        smallCtrl.getSimulation().setFuelMb(4_000.0);
        bigCtrl.getSimulation().setFuelMb(16_000.0);
        smallCtrl.setActive(true);
        bigCtrl.setActive(true);

        helper.runAfterDelay(60, () -> {
            int smallFe = smallCtrl.getEnergyStorage().getEnergyStored();
            int bigFe = bigCtrl.getEnergyStorage().getEnergyStored();
            if (bigFe <= smallFe * 3) {
                helper.fail(Component.literal("Expected 5x5x5 (12 rods + Graphite: " + bigFe + " FE) >> 3x3x3 (" + smallFe + " FE)"));
                return;
            }
            helper.succeed();
        });
    }

    private static void activeReactorBoilsWaterToSteam(GameTestHelper helper) {
        BlockPos ctrlPos = build3x3x3(helper, 1, 1, 1);
        // Replace Power Tap (3, 2, 2) with Coolant Port (Inlet) and Redstone Port (2, 2, 3) with Coolant Port (Outlet)
        helper.setBlock(new BlockPos(3, 2, 2), ModBlocks.REACTOR_COOLANT_PORT.get().defaultBlockState()
                .setValue(ReactorCoolantPortBlock.OUTLET, false));
        helper.setBlock(new BlockPos(2, 2, 3), ModBlocks.REACTOR_COOLANT_PORT.get().defaultBlockState()
                .setValue(ReactorCoolantPortBlock.OUTLET, true));

        ReactorControllerBlockEntity ctrl = helper.getBlockEntity(ctrlPos, ReactorControllerBlockEntity.class);
        if (!ctrl.tryAssemble() || ctrl.getSimulation().getMode() != ReactorMode.ACTIVE) {
            helper.fail(Component.literal("Expected reactor with Coolant Ports to assemble in ACTIVE mode"));
            return;
        }
        ctrl.getSimulation().setFuelMb(4_000.0);
        ctrl.getCoolantTank().fillInternal(new FluidStack(Fluids.WATER, 4_000));
        ctrl.setActive(true);

        helper.runAfterDelay(50, () -> {
            if (ctrl.getCoolantTank().getFluidAmount() >= 4_000) {
                helper.fail(Component.literal("Expected active reactor to consume Water coolant"));
                return;
            }
            if (ctrl.getSteamTank().isEmpty()) {
                helper.fail(Component.literal("Expected active reactor to produce Steam"));
                return;
            }
            if (ctrl.getEnergyStorage().getEnergyStored() != 0) {
                helper.fail(Component.literal("Active reactor should not produce passive FE directly"));
                return;
            }
            helper.succeed();
        });
    }

    private static void activeSteamRespectsHeatBudget(GameTestHelper helper) {
        // A large active reactor used to ask for more steam than its casing heat could boil.
        // Constructing the snapshot directly keeps this test independent of world size limits.
        List<BlockPos> rods = new ArrayList<>(900);
        for (int i = 0; i < 900; i++) rods.add(new BlockPos(i % 30, i / 30, 0));
        ReactorStructure structure = new ReactorStructure(
                BlockPos.ZERO, new BlockPos(31, 31, 31), BlockPos.ZERO,
                900, 900, 600,
                List.copyOf(rods), List.of(), List.of(), List.of(), List.of(), List.of(),
                0.5, 0.5, 1.0, 0.8, 1.0);

        ReactorSimulation simulation = new ReactorSimulation();
        simulation.setMode(ReactorMode.ACTIVE);
        simulation.setActive(true);
        simulation.setFuelMb(0.0);
        simulation.setFuelHeat(2_000.0);
        simulation.setCasingHeat(2_000.0);

        ReactorSimulation.TickOutput output = simulation.tick(
                structure, 0.0, 0, 1_000_000, 1_000_000, 1.0, 1.0, 1.0);
        double heatBudget = 2_000.0 - ReactorSimulation.BOILING_TEMP;
        double steamHeat = output.steamProducedMb() * 0.04;
        if (output.steamProducedMb() <= 0 || steamHeat > heatBudget + 1e-6) {
            helper.fail(Component.literal("Steam production must stay within the casing heat budget: steam="
                    + output.steamProducedMb() + " mB, heat=" + steamHeat + " > " + heatBudget));
            return;
        }
        helper.succeed();
    }

    private static void turbineAssemblesAndGeneratesFe(GameTestHelper helper) {
        // 5x5x5 Steam Turbine at (1, 1, 1)
        int ox = 1, oy = 1, oz = 1;
        for (int dx = 0; dx < 5; dx++) {
            for (int dy = 0; dy < 5; dy++) {
                for (int dz = 0; dz < 5; dz++) {
                    BlockPos p = new BlockPos(ox + dx, oy + dy, oz + dz);
                    boolean onX = dx == 0 || dx == 4;
                    boolean onY = dy == 0 || dy == 4;
                    boolean onZ = dz == 0 || dz == 4;
                    int axes = (onX ? 1 : 0) + (onY ? 1 : 0) + (onZ ? 1 : 0);

                    if (axes >= 2) {
                        helper.setBlock(p, ModBlocks.TURBINE_CASING.get());
                    } else if (axes == 1) {
                        if (dx == 2 && dy == 1 && dz == 0) {
                            helper.setBlock(p, ModBlocks.TURBINE_CONTROLLER.get());
                        } else if (dx == 2 && dy == 2 && dz == 4) {
                            helper.setBlock(p, ModBlocks.TURBINE_ROTOR_BEARING.get());
                        } else if (dx == 4 && dy == 2 && dz == 2) {
                            helper.setBlock(p, ModBlocks.TURBINE_POWER_TAP.get());
                        } else if (dx == 0 && dy == 2 && dz == 2) {
                            helper.setBlock(p, ModBlocks.TURBINE_FLUID_PORT.get().defaultBlockState()
                                    .setValue(TurbineFluidPortBlock.OUTLET, false));
                        } else {
                            helper.setBlock(p, ModBlocks.TURBINE_CASING.get());
                        }
                    } else {
                        if (dx == 2 && dy == 2) {
                            helper.setBlock(p, ModBlocks.TURBINE_ROTOR_SHAFT.get());
                        } else if (dz == 1 && ((dx == 2 && (dy == 1 || dy == 3)) || (dy == 2 && (dx == 1 || dx == 3)))) {
                            helper.setBlock(p, ModBlocks.TURBINE_ROTOR_BLADE.get());
                        } else if (dz == 3 && dx >= 1 && dx <= 3 && dy >= 1 && dy <= 3) {
                            helper.setBlock(p, Blocks.GOLD_BLOCK);
                        } else {
                            helper.setBlock(p, Blocks.AIR);
                        }
                    }
                }
            }
        }

        TurbineControllerBlockEntity turbine = helper.getBlockEntity(new BlockPos(ox + 2, oy + 1, oz), TurbineControllerBlockEntity.class);
        if (!turbine.tryAssemble() || !turbine.isAssembled()) {
            helper.fail(Component.literal("Expected 5x5x5 turbine to assemble, got: " + turbine.getLastValidationError()));
            return;
        }
        turbine.getSteamTank().fillInternal(new FluidStack(ModFluids.STEAM_SOURCE.get(), 32_000));
        turbine.setActive(true);

        helper.runAfterDelay(25, () -> {
            if (turbine.getSimulation().getRpm() <= 10.0) {
                helper.fail(Component.literal("Expected turbine RPM to spin up, got: " + turbine.getSimulation().getRpm()));
                return;
            }
            if (turbine.getEnergyStorage().getEnergyStored() <= 0) {
                helper.fail(Component.literal("Expected turbine to generate FE from Steam"));
                return;
            }
            if (turbine.getWaterTank().isEmpty()) {
                helper.fail(Component.literal("Expected turbine to condense Steam back into Water"));
                return;
            }
            BlockPos tapAbs = helper.absolutePos(new BlockPos(ox + 4, oy + 2, oz + 2));
            EnergyHandler cap = helper.getLevel().getCapability(Capabilities.Energy.BLOCK, tapAbs, null);
            if (cap == null || cap.getAmountAsInt() <= 0) {
                helper.fail(Component.literal("Expected Turbine Power Tap to expose FE"));
                return;
            }
            helper.succeed();
        });
    }

    @SuppressWarnings("deprecation")
    private static void cyaniteReprocessorMakesBlutonium(GameTestHelper helper) {
        BlockPos pos = new BlockPos(2, 2, 2);
        helper.setBlock(pos, ModBlocks.CYANITE_REPROCESSOR.get());
        CyaniteReprocessorBlockEntity rep = helper.getBlockEntity(pos, CyaniteReprocessorBlockEntity.class);

        rep.getInventory().setStackInSlot(CyaniteReprocessorBlockEntity.SLOT_INPUT, new ItemStack(ModItems.CYANITE_INGOT.get(), 2));
        rep.getWaterTank().fillInternal(new FluidStack(Fluids.WATER, 1_000));

        EnergyHandler energyCap = helper.getLevel().getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(pos), null);
        if (energyCap == null) {
            helper.fail(Component.literal("Expected Reprocessor Energy capability"));
            return;
        }
        try (Transaction tx = Transaction.openRoot()) {
            for (int i = 0; i < 15; i++) {
                energyCap.insert(2_000, tx);
            }
            tx.commit();
        }

        helper.runAfterDelay(110, () -> {
            ItemStack out = rep.getInventory().getStackInSlot(CyaniteReprocessorBlockEntity.SLOT_OUTPUT);
            if (!out.is(ModItems.BLUTONIUM_INGOT.get()) || out.getCount() != 1) {
                helper.fail(Component.literal("Expected 1 Blutonium Ingot, got: " + out));
                return;
            }
            if (!out.is(ModTags.REACTOR_FUEL)) {
                helper.fail(Component.literal("Expected Blutonium Ingot to be tagged as reactor_fuel"));
                return;
            }
            helper.succeed();
        });
    }

    private static void demoSetupClosedLoopTurbine(GameTestHelper helper) {
        DemoSetup.DemoResult result = DemoSetup.build(helper.getLevel(), helper.absolutePos(BlockPos.ZERO));
        if (!(helper.getLevel().getBlockEntity(result.reactorControllerPos()) instanceof ReactorControllerBlockEntity reactorCtrl)
                || !reactorCtrl.isAssembled()
                || reactorCtrl.getSimulation().getMode() != ReactorMode.ACTIVE) {
            helper.fail(Component.literal("Expected demo reactor to assemble in ACTIVE mode"));
            return;
        }
        if (!(helper.getLevel().getBlockEntity(result.turbineControllerPos()) instanceof TurbineControllerBlockEntity turbineCtrl)
                || !turbineCtrl.isAssembled()
                || turbineCtrl.getStructure().bladeCount() != 12
                || turbineCtrl.getStructure().coilCount() != 16) {
            helper.fail(Component.literal("Expected demo turbine to assemble with 12 blades and 16 coils"));
            return;
        }

        helper.runAfterDelay(60, () -> {
            if (turbineCtrl.getSimulation().getRpm() <= 100.0) {
                helper.fail(Component.literal("Expected demo turbine RPM > 100, got: " + turbineCtrl.getSimulation().getRpm()));
                return;
            }
            if (turbineCtrl.getSimulation().getLastGeneratedFe() <= 0) {
                helper.fail(Component.literal("Expected demo turbine to generate FE"));
                return;
            }
            BlockPos shaftPos = turbineCtrl.getStructure().shaftPositions().getFirst();
            BlockPos bladePos = turbineCtrl.getStructure().bladePositions().getFirst();
            if (!helper.getLevel().getBlockState(shaftPos).getValue(TurbineRotorShaftBlock.SPINNING)
                    || !helper.getLevel().getBlockState(bladePos).getValue(TurbineRotorBladeBlock.SPINNING)) {
                helper.fail(Component.literal("Expected turbine shaft and blade blocks to mark SPINNING=true while turning"));
                return;
            }
            EnergyHandler accumCap = helper.getLevel().getCapability(Capabilities.Energy.BLOCK, result.accumulatorPos(), null);
            if (accumCap != null && accumCap.getAmountAsInt() <= 0) {
                helper.fail(Component.literal("Expected Voltaic accumulator in demo setup to receive FE"));
                return;
            }
            helper.succeed();
        });
    }

    private static void redstonePortOutputEnergyThreshold(GameTestHelper helper) {
        BlockPos ctrlPos = build3x3x3(helper, 1, 1, 1);
        ReactorControllerBlockEntity ctrl = helper.getBlockEntity(ctrlPos, ReactorControllerBlockEntity.class);
        BlockPos rsRelPos = new BlockPos(2, 2, 3);
        ReactorRedstonePortBlockEntity rsPort = helper.getBlockEntity(rsRelPos, ReactorRedstonePortBlockEntity.class);
        ctrl.tryAssemble();

        rsPort.setThresholdPercent(50);
        rsPort.setMode(RedstonePortMode.OUTPUT_ENERGY_BELOW);
        rsPort.tickOutput(ctrl);
        if (rsPort.getEmittedSignal() != 15) {
            helper.fail(Component.literal("Expected OUTPUT_ENERGY_BELOW to emit 15 when buffer is empty"));
            return;
        }

        // Fill buffer past 50%
        int targetFe = (int) (ctrl.getEnergyStorage().getMaxEnergyStored() * 0.75);
        ctrl.getEnergyStorage().generateEnergy(targetFe);
        rsPort.tickOutput(ctrl);
        if (rsPort.getEmittedSignal() != 0) {
            helper.fail(Component.literal("Expected OUTPUT_ENERGY_BELOW to turn OFF above 50%, got: " + rsPort.getEmittedSignal()));
            return;
        }

        rsPort.setMode(RedstonePortMode.OUTPUT_ENERGY_ABOVE);
        rsPort.tickOutput(ctrl);
        if (rsPort.getEmittedSignal() != 15) {
            helper.fail(Component.literal("Expected OUTPUT_ENERGY_ABOVE to emit 15 at 75% buffer"));
            return;
        }
        helper.succeed();
    }

    private static void redstonePortAnalogControlRods(GameTestHelper helper) {
        BlockPos ctrlPos = build3x3x3(helper, 1, 1, 1);
        ReactorControllerBlockEntity ctrl = helper.getBlockEntity(ctrlPos, ReactorControllerBlockEntity.class);
        ReactorRedstonePortBlockEntity rsPort = helper.getBlockEntity(new BlockPos(2, 2, 3), ReactorRedstonePortBlockEntity.class);
        ReactorControlRodBlockEntity rod = helper.getBlockEntity(new BlockPos(2, 3, 2), ReactorControlRodBlockEntity.class);
        ctrl.tryAssemble();

        rsPort.setMode(RedstonePortMode.CONTROL_ROD_SIGNAL);
        rsPort.onRedstoneInput(8); // round(8 * 100 / 15) = 53%
        if (rod.getInsertion() != 53) {
            helper.fail(Component.literal("Expected analog signal 8 to set rod insertion to 53%, got: " + rod.getInsertion()));
            return;
        }
        helper.succeed();
    }

    private static void datapackModeratorsAndCoilsLoaded(GameTestHelper helper) {
        if (ReactorModerator.getDatapackCount() < 11) {
            helper.fail(Component.literal("Expected >= 11 datapack reactor moderators, got: " + ReactorModerator.getDatapackCount()));
            return;
        }
        if (TurbineCoil.getDatapackCount() < 8) {
            helper.fail(Component.literal("Expected >= 8 datapack turbine coils, got: " + TurbineCoil.getDatapackCount()));
            return;
        }
        ReactorModerator copperMod = ReactorModerator.of(Blocks.COPPER_BLOCK.weathering().unaffected().defaultBlockState());
        TurbineCoil copperCoil = TurbineCoil.of(Blocks.COPPER_BLOCK.weathering().unaffected().defaultBlockState());
        if (Math.abs(copperMod.moderation() - 1.38) > 1e-4 || copperCoil == null || Math.abs(copperCoil.efficiency() - 1.1) > 1e-4) {
            helper.fail(Component.literal("Expected tag-matched Copper datapack moderator & coil to resolve"));
            return;
        }
        helper.succeed();
    }

    private static void turbineShutdownSpinsDown(GameTestHelper helper) {
        int ox = 1, oy = 1, oz = 1;
        for (int dx = 0; dx < 5; dx++) {
            for (int dy = 0; dy < 5; dy++) {
                for (int dz = 0; dz < 5; dz++) {
                    BlockPos p = new BlockPos(ox + dx, oy + dy, oz + dz);
                    boolean onX = dx == 0 || dx == 4;
                    boolean onY = dy == 0 || dy == 4;
                    boolean onZ = dz == 0 || dz == 4;
                    int axes = (onX ? 1 : 0) + (onY ? 1 : 0) + (onZ ? 1 : 0);
                    if (axes >= 2) {
                        helper.setBlock(p, ModBlocks.TURBINE_CASING.get());
                    } else if (axes == 1) {
                        if (dx == 2 && dy == 1 && dz == 0) helper.setBlock(p, ModBlocks.TURBINE_CONTROLLER.get());
                        else if (dx == 2 && dy == 2 && dz == 4) helper.setBlock(p, ModBlocks.TURBINE_ROTOR_BEARING.get());
                        else helper.setBlock(p, ModBlocks.TURBINE_CASING.get());
                    } else {
                        if (dx == 2 && dy == 2) helper.setBlock(p, ModBlocks.TURBINE_ROTOR_SHAFT.get());
                        else if (dz == 1 && ((dx == 2 && (dy == 1 || dy == 3)) || (dy == 2 && (dx == 1 || dx == 3)))) {
                            helper.setBlock(p, ModBlocks.TURBINE_ROTOR_BLADE.get());
                        } else if (dz == 3 && dx >= 1 && dx <= 3 && dy >= 1 && dy <= 3) {
                            helper.setBlock(p, Blocks.GOLD_BLOCK);
                        } else {
                            helper.setBlock(p, Blocks.AIR);
                        }
                    }
                }
            }
        }

        TurbineControllerBlockEntity turbine = helper.getBlockEntity(new BlockPos(ox + 2, oy + 1, oz), TurbineControllerBlockEntity.class);
        if (!turbine.tryAssemble() || !turbine.isAssembled()) {
            helper.fail(Component.literal("Expected 5x5x5 turbine to assemble"));
            return;
        }

        // Verify pure simulation settles from over-capped energy to 0 RPM cleanly when offline
        TurbineSimulation sim = new TurbineSimulation();
        sim.setActive(false);
        sim.setRotorEnergy(50_000_000.0);
        for (int i = 0; i < 200; i++) {
            sim.tick(turbine.getStructure(), 0, 100_000, 1.0, 2_000);
        }
        if (sim.getRpm() != 0.0 || sim.getLastGeneratedFe() != 0) {
            helper.fail(Component.literal("Expected turbine sim to spin down to 0 RPM, got RPM=" + sim.getRpm()));
            return;
        }

        // Verify live world BE clamps oversized rotorEnergy and drops visibly within 20 ticks
        turbine.getSimulation().setRotorEnergy(50_000_000.0);
        turbine.setActive(false);
        helper.runAfterDelay(20, () -> {
            if (turbine.getSimulation().getRpm() >= 2800.0) {
                helper.fail(Component.literal("Expected turbine RPM to spin down below 2800 after shutdown, got: "
                        + turbine.getSimulation().getRpm()));
                return;
            }
            helper.succeed();
        });
    }

    private static BlockPos build5x5x5Turbine(GameTestHelper helper, int ox, int oy, int oz) {
        for (int dx = 0; dx < 5; dx++) {
            for (int dy = 0; dy < 5; dy++) {
                for (int dz = 0; dz < 5; dz++) {
                    BlockPos p = new BlockPos(ox + dx, oy + dy, oz + dz);
                    boolean onX = dx == 0 || dx == 4;
                    boolean onY = dy == 0 || dy == 4;
                    boolean onZ = dz == 0 || dz == 4;
                    int axes = (onX ? 1 : 0) + (onY ? 1 : 0) + (onZ ? 1 : 0);

                    if (axes >= 2) {
                        helper.setBlock(p, ModBlocks.TURBINE_CASING.get());
                    } else if (axes == 1) {
                        if (dx == 2 && dy == 1 && dz == 0) {
                            helper.setBlock(p, ModBlocks.TURBINE_CONTROLLER.get());
                        } else if (dx == 1 && dy == 1 && dz == 0) {
                            helper.setBlock(p, ModBlocks.TURBINE_REDSTONE_PORT.get());
                        } else if (dx == 2 && dy == 2 && dz == 4) {
                            helper.setBlock(p, ModBlocks.TURBINE_ROTOR_BEARING.get());
                        } else if (dx == 4 && dy == 2 && dz == 2) {
                            helper.setBlock(p, ModBlocks.TURBINE_POWER_TAP.get());
                        } else if (dx == 0 && dy == 2 && dz == 2) {
                            helper.setBlock(p, ModBlocks.TURBINE_FLUID_PORT.get().defaultBlockState()
                                    .setValue(TurbineFluidPortBlock.OUTLET, false));
                        } else {
                            helper.setBlock(p, ModBlocks.TURBINE_CASING.get());
                        }
                    } else {
                        if (dx == 2 && dy == 2) {
                            helper.setBlock(p, ModBlocks.TURBINE_ROTOR_SHAFT.get());
                        } else if (dz == 1 && ((dx == 2 && (dy == 1 || dy == 3)) || (dy == 2 && (dx == 1 || dx == 3)))) {
                            helper.setBlock(p, ModBlocks.TURBINE_ROTOR_BLADE.get());
                        } else if (dz == 3 && dx >= 1 && dx <= 3 && dy >= 1 && dy <= 3) {
                            helper.setBlock(p, Blocks.GOLD_BLOCK);
                        } else {
                            helper.setBlock(p, Blocks.AIR);
                        }
                    }
                }
            }
        }
        return new BlockPos(ox + 2, oy + 1, oz);
    }

    private static void turbineRedstonePortControlsAndOutputs(GameTestHelper helper) {
        BlockPos ctrlPos = build5x5x5Turbine(helper, 1, 1, 1);
        TurbineControllerBlockEntity turbine = helper.getBlockEntity(ctrlPos, TurbineControllerBlockEntity.class);
        TurbineRedstonePortBlockEntity rsPort = helper.getBlockEntity(new BlockPos(2, 2, 1), TurbineRedstonePortBlockEntity.class);
        if (!turbine.tryAssemble() || turbine.getStructure().redstonePorts().size() != 1) {
            helper.fail(Component.literal("Expected turbine with Redstone Port to assemble, got: " + turbine.getLastValidationError()));
            return;
        }

        // Input: TOGGLE_ON_SIGNAL
        rsPort.setMode(TurbineRedstonePortMode.TOGGLE_ON_SIGNAL);
        rsPort.onRedstoneChanged(true);
        if (!turbine.getSimulation().isActive()) {
            helper.fail(Component.literal("Expected TOGGLE_ON_SIGNAL ON to activate turbine"));
            return;
        }
        rsPort.onRedstoneChanged(false);
        if (turbine.getSimulation().isActive()) {
            helper.fail(Component.literal("Expected TOGGLE_ON_SIGNAL OFF to deactivate turbine"));
            return;
        }

        // Input: TOGGLE_COILS_SIGNAL
        rsPort.setMode(TurbineRedstonePortMode.TOGGLE_COILS_SIGNAL);
        rsPort.onRedstoneChanged(false);
        if (turbine.getSimulation().isInductorEngaged()) {
            helper.fail(Component.literal("Expected TOGGLE_COILS_SIGNAL OFF to disengage coils"));
            return;
        }
        rsPort.onRedstoneChanged(true);
        if (!turbine.getSimulation().isInductorEngaged()) {
            helper.fail(Component.literal("Expected TOGGLE_COILS_SIGNAL ON to engage coils"));
            return;
        }

        // Input: FLOW_RATE_SIGNAL (analog 15 -> max flow)
        rsPort.setMode(TurbineRedstonePortMode.FLOW_RATE_SIGNAL);
        rsPort.onRedstoneInput(0);
        if (turbine.getSimulation().getMaxSteamFlowMb() != 0) {
            helper.fail(Component.literal("Expected FLOW_RATE_SIGNAL 0 to set flow to 0"));
            return;
        }
        rsPort.onRedstoneInput(15);
        if (turbine.getSimulation().getMaxSteamFlowMb() <= 0) {
            helper.fail(Component.literal("Expected FLOW_RATE_SIGNAL 15 to set flow > 0"));
            return;
        }

        // Output: RPM Above / Below (threshold 50% -> 1,500 RPM)
        rsPort.setThresholdPercent(50);
        rsPort.setMode(TurbineRedstonePortMode.OUTPUT_RPM_BELOW);
        rsPort.tickOutput(turbine);
        if (rsPort.getEmittedSignal() != 15) {
            helper.fail(Component.literal("Expected OUTPUT_RPM_BELOW to emit 15 at 0 RPM"));
            return;
        }
        rsPort.setMode(TurbineRedstonePortMode.OUTPUT_RPM_ABOVE);
        rsPort.tickOutput(turbine);
        if (rsPort.getEmittedSignal() != 0) {
            helper.fail(Component.literal("Expected OUTPUT_RPM_ABOVE to emit 0 at 0 RPM"));
            return;
        }

        // Output: Energy Below / Above
        rsPort.setMode(TurbineRedstonePortMode.OUTPUT_ENERGY_BELOW);
        rsPort.tickOutput(turbine);
        if (rsPort.getEmittedSignal() != 15) {
            helper.fail(Component.literal("Expected OUTPUT_ENERGY_BELOW to emit 15 when buffer empty"));
            return;
        }
        turbine.getEnergyStorage().generateEnergy((int) (turbine.getEnergyStorage().getMaxEnergyStored() * 0.75));
        rsPort.setMode(TurbineRedstonePortMode.OUTPUT_ENERGY_ABOVE);
        rsPort.tickOutput(turbine);
        if (rsPort.getEmittedSignal() != 15) {
            helper.fail(Component.literal("Expected OUTPUT_ENERGY_ABOVE to emit 15 at 75% buffer"));
            return;
        }
        helper.succeed();
    }

    private static void turbineVentModes(GameTestHelper helper) {
        BlockPos ctrlPos = build5x5x5Turbine(helper, 1, 1, 1);
        TurbineControllerBlockEntity turbine = helper.getBlockEntity(ctrlPos, TurbineControllerBlockEntity.class);
        if (!turbine.tryAssemble()) {
            helper.fail(Component.literal("Expected turbine to assemble"));
            return;
        }

        turbine.setActive(true);
        turbine.getSteamTank().fillInternal(new FluidStack(ModFluids.STEAM_SOURCE.get(), 10_000));
        turbine.getWaterTank().fillInternal(new FluidStack(Fluids.WATER, turbine.getWaterTank().getCapacity()));

        // Vent NONE: water tank is full -> must NOT consume steam
        turbine.setVentMode(TurbineVentMode.NONE);
        TurbineControllerBlockEntity.serverTick(helper.getLevel(), helper.absolutePos(ctrlPos),
                helper.getBlockState(ctrlPos), turbine);
        if (turbine.getSteamTank().getFluidAmount() != 10_000) {
            helper.fail(Component.literal("Expected Vent NONE with full water tank to stall steam intake, steam="
                    + turbine.getSteamTank().getFluidAmount()));
            return;
        }

        // Vent OVERFLOW: consumes steam even when water tank is full
        turbine.setVentMode(TurbineVentMode.OVERFLOW);
        TurbineControllerBlockEntity.serverTick(helper.getLevel(), helper.absolutePos(ctrlPos),
                helper.getBlockState(ctrlPos), turbine);
        if (turbine.getSteamTank().getFluidAmount() >= 10_000) {
            helper.fail(Component.literal("Expected Vent OVERFLOW to consume steam when water tank is full"));
            return;
        }

        // Vent ALL: drains water tank completely while consuming steam
        int beforeAll = turbine.getSteamTank().getFluidAmount();
        turbine.setVentMode(TurbineVentMode.ALL);
        TurbineControllerBlockEntity.serverTick(helper.getLevel(), helper.absolutePos(ctrlPos),
                helper.getBlockState(ctrlPos), turbine);
        if (turbine.getSteamTank().getFluidAmount() >= beforeAll || !turbine.getWaterTank().isEmpty()) {
            helper.fail(Component.literal("Expected Vent ALL to consume steam and empty water tank, water="
                    + turbine.getWaterTank().getFluidAmount()));
            return;
        }

        helper.succeed();
    }

    private static void jeiDisplayEntriesPopulated(GameTestHelper helper) {
        List<ReactorModerator.DisplayEntry> moderators = ReactorModerator.getDisplayEntries();
        if (moderators.size() < 11) {
            helper.fail(Component.literal("Expected >= 11 moderator display entries, got: " + moderators.size()));
            return;
        }
        boolean hasWaterFluid = moderators.stream().anyMatch(e -> e.fluid() == Fluids.WATER);
        if (!hasWaterFluid) {
            helper.fail(Component.literal("Expected Water fluid entry in moderator display list"));
            return;
        }

        List<TurbineCoil.DisplayEntry> coils = TurbineCoil.getDisplayEntries();
        if (coils.size() < 8) {
            helper.fail(Component.literal("Expected >= 8 coil display entries, got: " + coils.size()));
            return;
        }
        double firstScore = coils.getFirst().coil().efficiency() * coils.getFirst().coil().bonus();
        double lastScore = coils.getLast().coil().efficiency() * coils.getLast().coil().bonus();
        if (firstScore <= lastScore) {
            helper.fail(Component.literal("Expected coil display entries sorted descending"));
            return;
        }
        helper.succeed();
    }

    private static void reactorVisualStatesUpdateOnAssembly(GameTestHelper helper) {
        BlockPos ctrlPos = new BlockPos(3, 2, 5);
        for (int dx = 1; dx <= 5; dx++) {
            for (int dy = 1; dy <= 5; dy++) {
                for (int dz = 1; dz <= 5; dz++) {
                    BlockPos p = new BlockPos(dx, dy, dz);
                    boolean onX = dx == 1 || dx == 5;
                    boolean onY = dy == 1 || dy == 5;
                    boolean onZ = dz == 1 || dz == 5;
                    int axes = (onX ? 1 : 0) + (onY ? 1 : 0) + (onZ ? 1 : 0);
                    boolean rodCol = (dx == 2 || dx == 4) && dz == 3;
                    if (axes >= 2) {
                        helper.setBlock(p, ModBlocks.REACTOR_CASING.get());
                    } else if (axes == 1) {
                        if (p.equals(ctrlPos)) {
                            helper.setBlock(p, ModBlocks.REACTOR_CONTROLLER.get());
                        } else if (dy == 5 && rodCol) {
                            helper.setBlock(p, ModBlocks.REACTOR_CONTROL_ROD.get());
                        } else if (dz == 1) {
                            helper.setBlock(p, ModBlocks.REACTOR_GLASS.get());
                        } else {
                            helper.setBlock(p, ModBlocks.REACTOR_CASING.get());
                        }
                    } else {
                        helper.setBlock(p, rodCol ? ModBlocks.REACTOR_FUEL_ROD.get() : ModBlocks.GRAPHITE_BLOCK.get());
                    }
                }
            }
        }

        ReactorControllerBlockEntity ctrl = helper.getBlockEntity(ctrlPos, ReactorControllerBlockEntity.class);
        if (!ctrl.tryAssemble()) {
            helper.fail(Component.literal("Expected 5x5x5 reactor to assemble, error=" + ctrl.getLastValidationError()));
            return;
        }
        ctrl.getSimulation().setFuelMb(8_000.0);
        ctrl.setActive(true);
        ReactorControllerBlockEntity.serverTick(helper.getLevel(), helper.absolutePos(ctrlPos),
                helper.getBlockState(ctrlPos), ctrl);

        if (helper.getBlockState(new BlockPos(3, 1, 1)).getValue(MultiblockTrim.PART) != CasingPart.BASE) {
            helper.fail(Component.literal("Expected bottom edge casing to have PART=BASE"));
            return;
        }
        if (helper.getBlockState(new BlockPos(1, 3, 1)).getValue(MultiblockTrim.PART) != CasingPart.PILLAR) {
            helper.fail(Component.literal("Expected corner casing to have PART=PILLAR"));
            return;
        }
        if (helper.getBlockState(new BlockPos(3, 5, 1)).getValue(MultiblockTrim.PART) != CasingPart.TOP_EDGE) {
            helper.fail(Component.literal("Expected top edge casing to have PART=TOP_EDGE"));
            return;
        }
        if (helper.getBlockState(new BlockPos(1, 5, 1)).getValue(MultiblockTrim.PART) != CasingPart.CORNER) {
            helper.fail(Component.literal("Expected top corner casing to have PART=CORNER"));
            return;
        }
        if (helper.getBlockState(new BlockPos(5, 3, 3)).getValue(MultiblockTrim.PART) != CasingPart.PANEL) {
            helper.fail(Component.literal("Expected wall center casing to have PART=PANEL"));
            return;
        }

        var centerGlass = helper.getBlockState(new BlockPos(3, 3, 1));
        if (!centerGlass.getValue(ReactorGlassBlock.UP) || !centerGlass.getValue(ReactorGlassBlock.DOWN)
                || !centerGlass.getValue(ReactorGlassBlock.EAST) || !centerGlass.getValue(ReactorGlassBlock.WEST)
                || centerGlass.getValue(ReactorGlassBlock.NORTH) || centerGlass.getValue(ReactorGlassBlock.SOUTH)) {
            helper.fail(Component.literal("Expected center glass block to connect only in-plane: " + centerGlass));
            return;
        }

        if (!helper.getBlockState(new BlockPos(2, 3, 3)).getValue(ReactorFuelRodBlock.ACTIVE)) {
            helper.fail(Component.literal("Expected active fuel rod to have ACTIVE=true"));
            return;
        }

        BlockPos rodPos = new BlockPos(2, 5, 3);
        ReactorControlRodBlockEntity controlRod = helper.getBlockEntity(rodPos, ReactorControlRodBlockEntity.class);
        int[] insertions = {0, 30, 60, 90};
        for (int expectedLevel = 0; expectedLevel < insertions.length; expectedLevel++) {
            controlRod.setInsertion(insertions[expectedLevel]);
            int actualLevel = helper.getBlockState(rodPos).getValue(ReactorControlRodBlock.LEVEL);
            if (actualLevel != expectedLevel) {
                helper.fail(Component.literal("Expected control rod level " + expectedLevel
                        + " for insertion " + insertions[expectedLevel] + ", got " + actualLevel));
                return;
            }
        }

        helper.setBlock(new BlockPos(5, 3, 3), Blocks.AIR);
        if (ctrl.tryAssemble()) {
            helper.fail(Component.literal("Expected broken reactor to fail reassembly"));
            return;
        }
        if (helper.getBlockState(new BlockPos(3, 1, 1)).getValue(MultiblockTrim.PART) != CasingPart.NONE) {
            helper.fail(Component.literal("Expected disassembled casing to reset to PART=NONE"));
            return;
        }
        if (helper.getBlockState(new BlockPos(2, 3, 3)).getValue(ReactorFuelRodBlock.ACTIVE)) {
            helper.fail(Component.literal("Expected disassembled fuel rod to reset to ACTIVE=false"));
            return;
        }
        helper.succeed();
    }

    private static void allMultiblocksTrimAndConnectedGlass(GameTestHelper helper) {
        // 1. Turbine
        for (int dx = 1; dx <= 5; dx++) {
            for (int dy = 1; dy <= 5; dy++) {
                for (int dz = 1; dz <= 5; dz++) {
                    BlockPos p = new BlockPos(dx, dy, dz);
                    boolean onX = dx == 1 || dx == 5;
                    boolean onY = dy == 1 || dy == 5;
                    boolean onZ = dz == 1 || dz == 5;
                    int axes = (onX ? 1 : 0) + (onY ? 1 : 0) + (onZ ? 1 : 0);
                    if (axes >= 2) {
                        helper.setBlock(p, ModBlocks.TURBINE_CASING.get());
                    } else if (axes == 1) {
                        if (dx == 3 && dy == 2 && dz == 5) {
                            helper.setBlock(p, ModBlocks.TURBINE_CONTROLLER.get());
                        } else if (dx == 3 && dy == 1 && dz == 3) {
                            helper.setBlock(p, ModBlocks.TURBINE_ROTOR_BEARING.get());
                        } else if (dz == 1) {
                            helper.setBlock(p, ModBlocks.TURBINE_GLASS.get());
                        } else {
                            helper.setBlock(p, ModBlocks.TURBINE_CASING.get());
                        }
                    } else if (dx == 3 && dz == 3) {
                        helper.setBlock(p, ModBlocks.TURBINE_ROTOR_SHAFT.get());
                    } else if (dy == 2 && dx == 2 && dz == 3) {
                        helper.setBlock(p, ModBlocks.TURBINE_ROTOR_BLADE.get());
                    } else if (dy == 4 && dx >= 2 && dx <= 4 && dz >= 2 && dz <= 4) {
                        helper.setBlock(p, Blocks.GOLD_BLOCK);
                    } else {
                        helper.setBlock(p, Blocks.AIR);
                    }
                }
            }
        }
        // Simulate pre-existing saved world where glass blocks lack directional connection properties
        BlockPos glassPos = new BlockPos(3, 3, 1);
        helper.getLevel().setBlock(helper.absolutePos(glassPos),
                ModBlocks.TURBINE_GLASS.get().defaultBlockState(), Block.UPDATE_CLIENTS);

        TurbineControllerBlockEntity turbine = helper.getBlockEntity(new BlockPos(3, 2, 5), TurbineControllerBlockEntity.class);
        if (!turbine.tryAssemble()) {
            helper.fail(Component.literal("Expected 5x5x5 turbine to assemble: " + turbine.getLastValidationError()));
            return;
        }
        if (!verifyTrimAndGlass(helper, "Turbine")) return;
        helper.setBlock(new BlockPos(5, 3, 3), Blocks.AIR);
        if (turbine.tryAssemble() || helper.getBlockState(new BlockPos(3, 1, 1)).getValue(MultiblockTrim.PART) != CasingPart.NONE) {
            helper.fail(Component.literal("Expected broken turbine to reset casing trim"));
            return;
        }

        // 2. Heat Exchanger
        buildBox5(helper, ModBlocks.HEAT_EXCHANGER_CASING.get(), ModBlocks.HEAT_EXCHANGER_GLASS.get(),
                ModBlocks.HEAT_EXCHANGER_CONTROLLER.get(), ModBlocks.HEAT_EXCHANGER_TUBE.get());
        var ex = helper.getBlockEntity(new BlockPos(3, 2, 5), com.justreactors.exchanger.HeatExchangerControllerBlockEntity.class);
        if (!ex.tryAssemble()) {
            helper.fail(Component.literal("Expected 5x5x5 heat exchanger to assemble: " + ex.getLastValidationError()));
            return;
        }
        if (!verifyTrimAndGlass(helper, "Heat Exchanger")) return;
        helper.setBlock(new BlockPos(5, 3, 3), Blocks.AIR);
        if (ex.tryAssemble() || helper.getBlockState(new BlockPos(3, 1, 1)).getValue(MultiblockTrim.PART) != CasingPart.NONE) {
            helper.fail(Component.literal("Expected broken heat exchanger to reset casing trim"));
            return;
        }

        // 3. Battery
        buildBox5(helper, ModBlocks.BATTERY_CASING.get(), ModBlocks.BATTERY_GLASS.get(),
                ModBlocks.BATTERY_CONTROLLER.get(), ModBlocks.BATTERY_CELL.get());
        var bat = helper.getBlockEntity(new BlockPos(3, 2, 5), com.justreactors.battery.BatteryControllerBlockEntity.class);
        if (!bat.tryAssemble()) {
            helper.fail(Component.literal("Expected 5x5x5 battery to assemble: " + bat.getLastValidationError()));
            return;
        }
        if (!verifyTrimAndGlass(helper, "Battery")) return;
        helper.setBlock(new BlockPos(5, 3, 3), Blocks.AIR);
        if (bat.tryAssemble() || helper.getBlockState(new BlockPos(3, 1, 1)).getValue(MultiblockTrim.PART) != CasingPart.NONE) {
            helper.fail(Component.literal("Expected broken battery to reset casing trim"));
            return;
        }
        helper.succeed();
    }

    private static void buildBox5(GameTestHelper helper, Block casing, Block glass, Block controller, Block core) {
        for (int dx = 1; dx <= 5; dx++) {
            for (int dy = 1; dy <= 5; dy++) {
                for (int dz = 1; dz <= 5; dz++) {
                    BlockPos p = new BlockPos(dx, dy, dz);
                    boolean onX = dx == 1 || dx == 5;
                    boolean onY = dy == 1 || dy == 5;
                    boolean onZ = dz == 1 || dz == 5;
                    int axes = (onX ? 1 : 0) + (onY ? 1 : 0) + (onZ ? 1 : 0);
                    if (axes >= 2) {
                        helper.setBlock(p, casing);
                    } else if (axes == 1) {
                        if (dx == 3 && dy == 2 && dz == 5) {
                            helper.setBlock(p, controller);
                        } else if (dz == 1) {
                            helper.setBlock(p, glass);
                        } else {
                            helper.setBlock(p, casing);
                        }
                    } else {
                        helper.setBlock(p, core);
                    }
                }
            }
        }
    }

    private static boolean verifyTrimAndGlass(GameTestHelper helper, String label) {
        if (helper.getBlockState(new BlockPos(3, 1, 1)).getValue(MultiblockTrim.PART) != CasingPart.BASE
                || helper.getBlockState(new BlockPos(1, 3, 1)).getValue(MultiblockTrim.PART) != CasingPart.PILLAR
                || helper.getBlockState(new BlockPos(1, 5, 1)).getValue(MultiblockTrim.PART) != CasingPart.CORNER
                || helper.getBlockState(new BlockPos(3, 5, 1)).getValue(MultiblockTrim.PART) != CasingPart.TOP_EDGE
                || helper.getBlockState(new BlockPos(5, 3, 3)).getValue(MultiblockTrim.PART) != CasingPart.PANEL) {
            helper.fail(Component.literal(label + " casing trim parts mismatch"));
            return false;
        }
        var glass = helper.getBlockState(new BlockPos(3, 3, 1));
        if (!glass.getValue(ConnectedGlassBlock.UP) || !glass.getValue(ConnectedGlassBlock.DOWN)
                || !glass.getValue(ConnectedGlassBlock.EAST) || !glass.getValue(ConnectedGlassBlock.WEST)
                || glass.getValue(ConnectedGlassBlock.NORTH) || glass.getValue(ConnectedGlassBlock.SOUTH)) {
            helper.fail(Component.literal(label + " connected glass mismatch: " + glass));
            return false;
        }
        return true;
    }
}
