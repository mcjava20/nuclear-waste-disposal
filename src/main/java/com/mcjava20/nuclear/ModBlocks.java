package com.mcjava20.nuclear;

import com.mcjava20.nuclear.block.DrillingMachineBlock;
import com.mcjava20.nuclear.block.DrillPipeBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(nuclearwastedisposal.MODID);

    public static final DeferredBlock<Block> DRILLING_MACHINE = BLOCKS.register("drilling_machine",
            () -> new DrillingMachineBlock(BlockBehaviour.Properties.of().mapColor(MapColor.STONE)
                    .strength(3.0f)
                    .requiresCorrectToolForDrops()
                    .noOcclusion()));

    public static final DeferredBlock<Block> DRILLING_MACHINE_TOP_EMPTY = BLOCKS.register("drilling_machine_top_empty",
            () -> new DrillPipeBlock(BlockBehaviour.Properties.of().mapColor(MapColor.STONE)
                    .strength(3.0f)
                    .requiresCorrectToolForDrops()
                    .noOcclusion()));
}
