package com.mcjava20.nuclear.block;

import com.mcjava20.nuclear.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

public class DrillingMachineBlockEntity extends BlockEntity {
    // 拉取速率
    private static final long PULL_RATE = 256_000L;

    // 已处理的化学品总量 (统计用)
    private long totalProcessed = 0;
    // 最后处理的化学品类型标识
    private String chemicalType = "";
    // 是否正在工作
    private boolean isProcessing = false;
    // 是否正在钻孔 (只有钻孔时才能处理化学品)
    private boolean isDrilling = false;
    
    public DrillingMachineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.DRILLING_MACHINE.get(), pos, state);
    }
    
    /**
     * 服务端 tick 处理
     */
    public void tickServer() {
        // 从相邻管道拉取化学品
        pullFromPipes();
        
        // 处理/清除化学品
        processChemicals();
    }
    
    /**
     * 从相邻的加压管道/流体管道拉取化学品 (无容量限制，直接吸入处理)
     */
    private void pullFromPipes() {
        if (level == null) return;

        for (Direction direction : Direction.values()) {
            BlockPos neighborPos = worldPosition.relative(direction);
            IFluidHandler fluidHandler = level.getCapability(
                Capabilities.FluidHandler.BLOCK,
                neighborPos,
                direction.getOpposite()
            );

            if (fluidHandler != null) {
                FluidStack extracted = fluidHandler.drain((int) PULL_RATE, IFluidHandler.FluidAction.SIMULATE);
                if (!extracted.isEmpty()) {
                    FluidStack actual = fluidHandler.drain((int) PULL_RATE, IFluidHandler.FluidAction.EXECUTE);
                    totalProcessed += actual.getAmount();
                    if (chemicalType.isEmpty()) {
                        chemicalType = BuiltInRegistries.FLUID.getKey(actual.getFluid()).toString();
                    }
                    isProcessing = true;
                    setChanged();
                    break;
                }
            }
        }
    }

    /**
     * 处理/清除化学品 - 钻孔时即时清空，内置管道保持0mb
     */
    private void processChemicals() {
        if (!isDrilling) {
            isProcessing = false;
            return;
        }
        // 内置管道始终为0，吸入即处理完毕
    }
    
    /**
     * 获取当前存储量比例 - 内置管道始终为0
     */
    public double getStorageRatio() {
        return 0.0;
    }

    /**
     * 获取已处理的化学品总量
     */
    public long getTotalProcessed() {
        return totalProcessed;
    }

    /**
     * 获取容量 - 内置管道不存储，容量为0
     */
    public long getCapacity() {
        return 0;
    }
    
    /**
     * 是否正在处理
     */
    public boolean isProcessing() {
        return isProcessing;
    }

    /**
     * 是否正在钻孔
     */
    public boolean isDrilling() {
        return isDrilling;
    }

    /**
     * 设置钻孔状态
     */
    public void setDrilling(boolean drilling) {
        this.isDrilling = drilling;
        setChanged();
    }

    /**
     * 获取化学品类型
     */
    public String getChemicalType() {
        return chemicalType;
    }
    
    /**
     * 获取流体处理器 (用于外部输入) - 无容量限制，直接吸走
     */
    public IFluidHandler getFluidHandler(Direction side) {
        return new IFluidHandler() {
            @Override
            public int getTanks() {
                return 1;
            }

            @Override
            public FluidStack getFluidInTank(int tank) {
                return FluidStack.EMPTY; // 内置管道始终为空
            }

            @Override
            public int getTankCapacity(int tank) {
                return 0; // 不存储，容量为0
            }

            @Override
            public boolean isFluidValid(int tank, FluidStack stack) {
                return true;
            }

            @Override
            public int fill(FluidStack resource, FluidAction action) {
                if (resource.isEmpty()) return 0;
                if (action.execute()) {
                    totalProcessed += resource.getAmount();
                    if (chemicalType.isEmpty()) {
                        chemicalType = BuiltInRegistries.FLUID.getKey(resource.getFluid()).toString();
                    }
                    isProcessing = true;
                    setChanged();
                }
                return resource.getAmount(); // 全部接受
            }

            @Override
            public FluidStack drain(FluidStack resource, FluidAction action) {
                return FluidStack.EMPTY;
            }

            @Override
            public FluidStack drain(int maxDrain, FluidAction action) {
                return FluidStack.EMPTY;
            }
        };
    }
    
    // 存储当前化学品类型 (Mekanism ChemicalStack 对象，通过反射持有)
    private Object storedChemicalStack = null;

    /**
     * 获取化学品处理器 (用于 Mekanism 加压管道连接) - 无容量限制
     */
    public Object getChemicalHandler(Direction side) {
        try {
            Class<?> iChemicalHandlerClass = Class.forName("mekanism.api.chemical.IChemicalHandler");
            Class<?> actionClass = Class.forName("mekanism.api.Action");

            return java.lang.reflect.Proxy.newProxyInstance(
                iChemicalHandlerClass.getClassLoader(),
                new Class<?>[] { iChemicalHandlerClass },
                (proxy, method, args) -> {
                    String methodName = method.getName();
                    int paramCount = (args == null) ? 0 : args.length;

                    switch (methodName) {
                        case "getChemicalTanks":
                            return 1;

                        case "getChemicalInTank":
                            // 内置管道始终为空
                            return getEmptyChemicalStack();

                        case "setChemicalInTank":
                            if (paramCount >= 2 && args[1] != null) {
                                try {
                                    Object stack = args[1];
                                    java.lang.reflect.Method isEmptyMethod = stack.getClass().getMethod("isEmpty");
                                    boolean isEmpty = (boolean) isEmptyMethod.invoke(stack);
                                    if (!isEmpty) {
                                        java.lang.reflect.Method getAmountMethod = stack.getClass().getMethod("getAmount");
                                        totalProcessed += (long) getAmountMethod.invoke(stack);
                                        storedChemicalStack = stack;
                                        java.lang.reflect.Method getChemicalMethod = stack.getClass().getMethod("getChemical");
                                        Object chemical = getChemicalMethod.invoke(stack);
                                        java.lang.reflect.Method getRegisteredNameMethod = chemical.getClass().getMethod("getRegisteredName");
                                        chemicalType = getRegisteredNameMethod.invoke(chemical).toString();
                                        isProcessing = true;
                                    } else {
                                        storedChemicalStack = null;
                                    }
                                    setChanged();
                                } catch (Exception ignored) {}
                            }
                            return null;

                        case "getChemicalTankCapacity":
                            return 0L; // 内置管道不存储

                        case "isValid":
                            return true;

                        case "insertChemical":
                            if (paramCount == 3) {
                                return insertChemicalInternal(args[1], isExecute(args[2], actionClass));
                            } else if (paramCount == 2) {
                                return insertChemicalInternal(args[0], isExecute(args[1], actionClass));
                            }
                            return getEmptyChemicalStack();

                        case "extractChemical":
                            return getEmptyChemicalStack();

                        default:
                            if (method.getReturnType() == boolean.class) return false;
                            if (method.getReturnType() == int.class || method.getReturnType() == long.class) return 0;
                            return null;
                    }
                }
            );
        } catch (ClassNotFoundException e) {
            return null;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 判断 Action 是否为 EXECUTE
     */
    private static boolean isExecute(Object action, Class<?> actionClass) {
        try {
            java.lang.reflect.Field executeField = actionClass.getField("EXECUTE");
            return executeField.get(null) == action;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 获取空的 ChemicalStack
     */
    private Object getEmptyChemicalStack() {
        try {
            Class<?> chemicalStackClass = Class.forName("mekanism.api.chemical.ChemicalStack");
            java.lang.reflect.Field emptyField = chemicalStackClass.getField("EMPTY");
            return emptyField.get(null);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 插入化学品 (内部实现) - 无容量限制，全部接受
     */
    private Object insertChemicalInternal(Object chemicalStack, boolean execute) {
        try {
            java.lang.reflect.Method getAmountMethod = chemicalStack.getClass().getMethod("getAmount");
            long amount = (long) getAmountMethod.invoke(chemicalStack);

            java.lang.reflect.Method isEmptyMethod = chemicalStack.getClass().getMethod("isEmpty");
            if ((boolean) isEmptyMethod.invoke(chemicalStack)) {
                return chemicalStack;
            }

            if (execute) {
                totalProcessed += amount;
                try {
                    java.lang.reflect.Method getChemicalMethod = chemicalStack.getClass().getMethod("getChemical");
                    Object chemical = getChemicalMethod.invoke(chemicalStack);
                    java.lang.reflect.Method getRegisteredNameMethod = chemical.getClass().getMethod("getRegisteredName");
                    chemicalType = getRegisteredNameMethod.invoke(chemical).toString();
                } catch (Exception ignored) {}
                try {
                    java.lang.reflect.Method copyWithAmountMethod = chemicalStack.getClass().getMethod("copyWithAmount", long.class);
                    storedChemicalStack = copyWithAmountMethod.invoke(chemicalStack, amount);
                } catch (Exception e) {
                    storedChemicalStack = null;
                }
                isProcessing = true;
                setChanged();
            }

            return getEmptyChemicalStack(); // 全部接受，无剩余
        } catch (Exception e) {
            return chemicalStack;
        }
    }
    
    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("totalProcessed", totalProcessed);
        tag.putString("chemicalType", chemicalType);
        tag.putBoolean("isProcessing", isProcessing);
        tag.putBoolean("isDrilling", isDrilling);
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        totalProcessed = tag.getLong("totalProcessed");
        chemicalType = tag.getString("chemicalType");
        isProcessing = tag.getBoolean("isProcessing");
        isDrilling = tag.getBoolean("isDrilling");
    }
}