package com.mcjava20.nuclear.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

public class DrillPipeBlockEntity extends BlockEntity {
    private static final long CAPACITY = 1_024_000L;
    private static final long PULL_AMOUNT = 256_000L;
    private static final long ABSORB_RATE = 1_000L;
    private static final int PROCESS_INTERVAL = 20;
    
    private long storedAmount = 0;
    private int processTicks = 0;
    
    public DrillPipeBlockEntity(BlockPos pos, BlockState state) {
        super(com.mcjava20.nuclear.ModBlockEntities.DRILL_PIPE.get(), pos, state);
    }
    
    public void tickServer() {
        pullFromConnectedPipes();
        absorbAndClearFluids();
    }
    
    private void pullFromConnectedPipes() {
        if (storedAmount >= CAPACITY || level == null) return;
        
        for (Direction direction : Direction.values()) {
            BlockPos neighborPos = worldPosition.relative(direction);
            IFluidHandler handler = level.getCapability(Capabilities.FluidHandler.BLOCK, neighborPos, direction.getOpposite());
            if (handler == null) continue;
            
            int toPull = (int) Math.min(PULL_AMOUNT, CAPACITY - storedAmount);
            FluidStack extracted = handler.drain(toPull, IFluidHandler.FluidAction.SIMULATE);
            
            if (!extracted.isEmpty() && storedAmount + extracted.getAmount() <= CAPACITY) {
                FluidStack actualExtracted = handler.drain(toPull, IFluidHandler.FluidAction.EXECUTE);
                storedAmount += actualExtracted.getAmount();
                setChanged();
                break;
            }
        }
    }
    
    private void absorbAndClearFluids() {
        if (storedAmount <= 0) return;
        
        processTicks++;
        if (processTicks < PROCESS_INTERVAL) return;
        processTicks = 0;
        
        long toRemove = Math.min(ABSORB_RATE, storedAmount);
        storedAmount -= toRemove;
        setChanged();
    }
    
    public double getFluidScale() {
        return storedAmount / (double) CAPACITY;
    }
    
    public long getStoredAmount() {
        return storedAmount;
    }
    
    public long getCapacity() {
        return CAPACITY;
    }
    
    /**
     * 获取流体处理器 (用于外部输入和 Jade mod 检测)
     */
    public IFluidHandler getFluidHandler(Direction side) {
        return new IFluidHandler() {
            @Override
            public int getTanks() {
                return 1;
            }
            
            @Override
            public FluidStack getFluidInTank(int tank) {
                return FluidStack.EMPTY;
            }
            
            @Override
            public int getTankCapacity(int tank) {
                return (int) CAPACITY;
            }
            
            @Override
            public boolean isFluidValid(int tank, FluidStack stack) {
                return true; // 接受所有流体
            }
            
            @Override
            public int fill(FluidStack resource, FluidAction action) {
                if (resource.isEmpty()) return 0;
                long canFill = Math.min(resource.getAmount(), CAPACITY - storedAmount);
                if (action.execute()) {
                    storedAmount += canFill;
                    setChanged();
                }
                return (int) canFill;
            }
            
            @Override
            public FluidStack drain(FluidStack resource, FluidAction action) {
                return FluidStack.EMPTY; // 不允许输出
            }
            
            @Override
            public FluidStack drain(int maxDrain, FluidAction action) {
                return FluidStack.EMPTY; // 不允许输出
            }
        };
    }
    
    // 存储的化学品类型 (Mekanism ChemicalStack 对象，通过反射持有)
    private Object storedChemicalStack = null;
    // 化学品类型标识
    private String chemicalType = "";

    /**
     * 获取化学品处理器 (用于 Mekanism 加压管道连接)
     * 使用动态代理实现 IChemicalHandler 接口
     */
    public Object getChemicalHandler(Direction side) {
        try {
            // 动态加载 Mekanism 的 IChemicalHandler 接口
            Class<?> iChemicalHandlerClass = Class.forName("mekanism.api.chemical.IChemicalHandler");
            // 加载 Action 枚举
            Class<?> actionClass = Class.forName("mekanism.api.Action");

            // 创建动态代理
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
                            if (storedChemicalStack != null && storedAmount > 0) {
                                return storedChemicalStack;
                            }
                            return getEmptyChemicalStack();

                        case "setChemicalInTank":
                            if (paramCount >= 2 && args[1] != null) {
                                try {
                                    Object stack = args[1];
                                    java.lang.reflect.Method isEmptyMethod = stack.getClass().getMethod("isEmpty");
                                    boolean isEmpty = (boolean) isEmptyMethod.invoke(stack);
                                    if (isEmpty) {
                                        storedAmount = 0;
                                        storedChemicalStack = null;
                                        chemicalType = "";
                                    } else {
                                        java.lang.reflect.Method getAmountMethod = stack.getClass().getMethod("getAmount");
                                        storedAmount = (long) getAmountMethod.invoke(stack);
                                        storedChemicalStack = stack;
                                        java.lang.reflect.Method getChemicalMethod = stack.getClass().getMethod("getChemical");
                                        Object chemical = getChemicalMethod.invoke(stack);
                                        java.lang.reflect.Method getRegisteredNameMethod = chemical.getClass().getMethod("getRegisteredName");
                                        chemicalType = getRegisteredNameMethod.invoke(chemical).toString();
                                    }
                                    setChanged();
                                } catch (Exception ignored) {}
                            }
                            return null;

                        case "getChemicalTankCapacity":
                            return CAPACITY;

                        case "isValid":
                            // 接受所有化学品
                            return true;

                        case "insertChemical":
                            // 区分两个重载:
                            // insertChemical(int tank, ChemicalStack stack, Action action) - 3参数
                            // insertChemical(ChemicalStack stack, Action action) - 2参数
                            if (paramCount == 3) {
                                return insertChemicalInternal(args[1], isExecute(args[2], actionClass));
                            } else if (paramCount == 2) {
                                return insertChemicalInternal(args[0], isExecute(args[1], actionClass));
                            }
                            return getEmptyChemicalStack();

                        case "extractChemical":
                            // 不允许输出，返回空 ChemicalStack
                            return getEmptyChemicalStack();

                        default:
                            if (method.getReturnType() == boolean.class) {
                                return false;
                            }
                            if (method.getReturnType() == int.class || method.getReturnType() == long.class) {
                                return 0;
                            }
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
     * 插入化学品 (内部实现)
     */
    private Object insertChemicalInternal(Object chemicalStack, boolean execute) {
        try {
            java.lang.reflect.Method getAmountMethod = chemicalStack.getClass().getMethod("getAmount");
            long amount = (long) getAmountMethod.invoke(chemicalStack);

            java.lang.reflect.Method isEmptyMethod = chemicalStack.getClass().getMethod("isEmpty");
            if ((boolean) isEmptyMethod.invoke(chemicalStack)) {
                return chemicalStack;
            }

            long canInsert = Math.min(amount, CAPACITY - storedAmount);
            if (canInsert <= 0) {
                return chemicalStack;
            }

            if (execute) {
                storedAmount += canInsert;
                try {
                    java.lang.reflect.Method getChemicalMethod = chemicalStack.getClass().getMethod("getChemical");
                    Object chemical = getChemicalMethod.invoke(chemicalStack);
                    java.lang.reflect.Method getRegisteredNameMethod = chemical.getClass().getMethod("getRegisteredName");
                    chemicalType = getRegisteredNameMethod.invoke(chemical).toString();
                } catch (Exception ignored) {}
                try {
                    java.lang.reflect.Method copyWithAmountMethod = chemicalStack.getClass().getMethod("copyWithAmount", long.class);
                    storedChemicalStack = copyWithAmountMethod.invoke(chemicalStack, storedAmount);
                } catch (Exception e) {
                    storedChemicalStack = null;
                }
                setChanged();
            }

            if (canInsert >= amount) {
                return getEmptyChemicalStack();
            }

            java.lang.reflect.Method copyWithAmountMethod = chemicalStack.getClass().getMethod("copyWithAmount", long.class);
            return copyWithAmountMethod.invoke(chemicalStack, amount - canInsert);
        } catch (Exception e) {
            return chemicalStack;
        }
    }
    
    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("isDrillHole", true);
        tag.putLong("storedAmount", storedAmount);
        tag.putInt("processTicks", processTicks);
        if (!chemicalType.isEmpty()) {
            tag.putString("chemicalType", chemicalType);
        }
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        storedAmount = tag.getLong("storedAmount");
        processTicks = tag.getInt("processTicks");
        if (tag.contains("chemicalType")) {
            chemicalType = tag.getString("chemicalType");
        }
    }
}