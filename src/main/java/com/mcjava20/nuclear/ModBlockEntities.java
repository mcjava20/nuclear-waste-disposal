package com.mcjava20.nuclear;

import com.mcjava20.nuclear.block.DrillPipeBlockEntity;
import com.mcjava20.nuclear.block.DrillingMachineBlockEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = 
        DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, nuclearwastedisposal.MODID);
    
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DrillPipeBlockEntity>> DRILL_PIPE = 
        BLOCK_ENTITIES.register("drill_pipe",
            () -> BlockEntityType.Builder.of(
                DrillPipeBlockEntity::new,
                ModBlocks.DRILLING_MACHINE_TOP_EMPTY.get()
            ).build(null)
        );
    
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DrillingMachineBlockEntity>> DRILLING_MACHINE = 
        BLOCK_ENTITIES.register("drilling_machine",
            () -> BlockEntityType.Builder.of(
                DrillingMachineBlockEntity::new,
                ModBlocks.DRILLING_MACHINE.get()
            ).build(null)
        );
    
    public static void register(IEventBus eventBus) {
        BLOCK_ENTITIES.register(eventBus);
    }
}