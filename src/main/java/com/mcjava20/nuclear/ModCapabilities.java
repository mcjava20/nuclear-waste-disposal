package com.mcjava20.nuclear;

import com.mcjava20.nuclear.block.DrillPipeBlockEntity;
import com.mcjava20.nuclear.block.DrillingMachineBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.ICapabilityProvider;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

public class ModCapabilities {
    
    // Mekanism 化学品能力的类名（运行时检测）
    private static final String MEKANISM_CAPABILITIES_CLASS = "mekanism.common.capabilities.Capabilities";
    
    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(RegisterCapabilitiesEvent.class, ModCapabilities::onRegisterCapabilities);
    }
    
    private static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        // 注册 NeoForge 流体能力
        event.registerBlockEntity(
            Capabilities.FluidHandler.BLOCK,
            ModBlockEntities.DRILL_PIPE.get(),
            (blockEntity, direction) -> blockEntity.getFluidHandler(direction)
        );
        
        event.registerBlockEntity(
            Capabilities.FluidHandler.BLOCK,
            ModBlockEntities.DRILLING_MACHINE.get(),
            (blockEntity, direction) -> blockEntity.getFluidHandler(direction)
        );
        
        // 尝试注册 Mekanism 化学品能力（如果 Mekanism 存在）
        tryRegisterMekanismChemicalCapability(event);
    }
    
    /**
     * 尝试注册 Mekanism 化学品能力（使用反射绕过类型检查）
     */
    @SuppressWarnings("unchecked")
    private static void tryRegisterMekanismChemicalCapability(RegisterCapabilitiesEvent event) {
        try {
            // 动态加载 Mekanism 的 Capabilities 类
            Class<?> mekanismCapabilitiesClass = Class.forName(MEKANISM_CAPABILITIES_CLASS);
            
            // 获取 CHEMICAL 字段
            java.lang.reflect.Field chemicalField = mekanismCapabilitiesClass.getField("CHEMICAL");
            Object chemicalCapabilityObj = chemicalField.get(null);
            
            // 获取 block() 方法
            java.lang.reflect.Method blockMethod = chemicalCapabilityObj.getClass().getMethod("block");
            Object chemicalBlockCapability = blockMethod.invoke(chemicalCapabilityObj);
            
            // 使用反射调用 registerBlockEntity 方法
            // 方法签名: <T, C, BE> void registerBlockEntity(BlockCapability<T, C> capability, BlockEntityType<BE> blockEntityType, ICapabilityProvider<? super BE, C, T> provider)
            java.lang.reflect.Method registerMethod = event.getClass().getMethod(
                "registerBlockEntity",
                BlockCapability.class,  // 使用正确的 BlockCapability 类型
                BlockEntityType.class,
                ICapabilityProvider.class
            );
            
            // 创建钻杆的化学品能力提供者
            ICapabilityProvider<DrillPipeBlockEntity, Direction, Object> drillPipeProvider =
                (blockEntity, direction) -> blockEntity.getChemicalHandler(direction);
            
            // 创建钻孔机的化学品能力提供者
            ICapabilityProvider<DrillingMachineBlockEntity, Direction, Object> drillingMachineProvider =
                (blockEntity, direction) -> blockEntity.getChemicalHandler(direction);
            
            // 注册钻杆的化学品能力
            registerMethod.invoke(event, chemicalBlockCapability, ModBlockEntities.DRILL_PIPE.get(), drillPipeProvider);
            
            // 注册钻孔机的化学品能力
            registerMethod.invoke(event, chemicalBlockCapability, ModBlockEntities.DRILLING_MACHINE.get(), drillingMachineProvider);
            
            nuclearwastedisposal.LOGGER.info("[nuclear waste disposal] Successfully registered Mekanism chemical capability");
        } catch (ClassNotFoundException e) {
            nuclearwastedisposal.LOGGER.info("[nuclear waste disposal] Mekanism not found, skipping chemical capability registration");
        } catch (NoSuchMethodException e) {
            nuclearwastedisposal.LOGGER.warn("[nuclear waste disposal] registerBlockEntity method not found: {}", e.getMessage());
        } catch (Exception e) {
            nuclearwastedisposal.LOGGER.warn("[nuclear waste disposal] Failed to register Mekanism chemical capability: {}", e.getMessage());
        }
    }
}