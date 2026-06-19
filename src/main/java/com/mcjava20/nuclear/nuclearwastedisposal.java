package com.mcjava20.nuclear;

import java.util.LinkedList;
import java.util.Queue;

import org.slf4j.Logger;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import com.mcjava20.nuclear.block.DrillPipeBlockEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@Mod(nuclearwastedisposal.MODID)
public class nuclearwastedisposal {
    public static final String MODID = "nuclearwastedisposal";
    public static final Logger LOGGER = LogUtils.getLogger();
    
    private static final Queue<DrillTask> drillQueue = new LinkedList<>();
    private static int tickCounter = 0;

    public nuclearwastedisposal(IEventBus modEventBus) {
        ModBlocks.BLOCKS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModBlockEntities.register(modEventBus);
        ModCapabilities.register(modEventBus);
        modEventBus.addListener(this::addCreative);
        NeoForge.EVENT_BUS.register(this);
    }

    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) {
            event.accept(new ItemStack(ModItems.DRILLING_MACHINE_ITEM.get()));
        }
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        LOGGER.info("[nuclear waste disposal] server starting");
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        tickCounter++;
        
        if (tickCounter % 4 != 0) {
            return;
        }
        
        if (drillQueue.isEmpty()) {
            return;
        }
        
        DrillTask task = drillQueue.poll();
        if (task == null) {
            return;
        }
        
        ServerLevel level = event.getServer().getLevel(task.dimension);
        if (level == null) {
            return;
        }
        
        boolean success = level.setBlock(task.pos, ModBlocks.DRILLING_MACHINE_TOP_EMPTY.get().defaultBlockState(), 2);
        
        if (!success) {
            return;
        }
        
        // 创建BlockEntity来标记这是钻孔
        level.setBlockEntity(new DrillPipeBlockEntity(task.pos, ModBlocks.DRILLING_MACHINE_TOP_EMPTY.get().defaultBlockState()));
        
        BlockPos nextPos = task.pos.below();
        drillQueue.add(new DrillTask(nextPos, task.dimension));
    }

    public static void addDrillTarget(BlockPos pos, ResourceKey<Level> dimension) {
        drillQueue.add(new DrillTask(pos, dimension));
    }

    public static class DrillTask {
        public final BlockPos pos;
        public final ResourceKey<Level> dimension;

        public DrillTask(BlockPos pos, ResourceKey<Level> dimension) {
            this.pos = pos;
            this.dimension = dimension;
        }
    }
}
