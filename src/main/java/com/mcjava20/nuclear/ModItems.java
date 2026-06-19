package com.mcjava20.nuclear;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(nuclearwastedisposal.MODID);

    public static final DeferredItem<BlockItem> DRILLING_MACHINE_ITEM = ITEMS.register("drilling_machine",
            () -> new BlockItem(ModBlocks.DRILLING_MACHINE.get(), new Item.Properties()));
}
