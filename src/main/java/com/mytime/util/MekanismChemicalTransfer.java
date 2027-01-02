package com.mytime.util;

import com.mytime.block.PipeBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

/**
 * Best-effort reflective bridge for Mekanism's chemical capability.
 * All lookups are lazy and guarded; no compile-time dependency is required.
 */
final class MekanismChemicalTransfer {
    private static Boolean available;
    private static Object chemicalCapability;
    private static Class<?> chemicalHandlerClass;
    private static Object actionSimulate;
    private static Object actionExecute;
    private static Method getTanksMethod;
    private static Method getStackMethod;
    private static Method extractMethod;
    private static Method insertMethod;
    private static Method stackAmountMethod;
    private static Method stackEmptyMethod;
    private static Method stackCopyMethod;

    private MekanismChemicalTransfer() {
    }

    private static synchronized boolean init() {
        if (available != null) {
            return available;
        }
        available = false;
        try {
            if (!ModList.get().isLoaded("mekanism")) {
                return false;
            }
            Class<?> capHolder = null;
            for (String name : new String[]{"mekanism.api.chemical.Capabilities", "mekanism.common.capabilities.Capabilities"}) {
                try {
                    capHolder = Class.forName(name);
                    break;
                } catch (ClassNotFoundException ignored) {
                }
            }
            if (capHolder == null) {
                return false;
            }
            for (String fieldName : new String[]{"CHEMICAL", "CHEMICAL_HANDLER"}) {
                try {
                    Field f = capHolder.getField(fieldName);
                    Object value = f.get(null);
                    if (value != null) {
                        chemicalCapability = value;
                        break;
                    }
                } catch (NoSuchFieldException ignored) {
                }
            }
            if (chemicalCapability == null) {
                return false;
            }
            chemicalHandlerClass = Class.forName("mekanism.api.chemical.IChemicalHandler");
            Class<?> actionClass = Class.forName("mekanism.api.Action");
            for (Object constant : actionClass.getEnumConstants()) {
                String n = ((Enum<?>) constant).name();
                if (n.equals("SIMULATE")) {
                    actionSimulate = constant;
                } else if (n.equals("EXECUTE")) {
                    actionExecute = constant;
                }
            }
            if (actionSimulate == null || actionExecute == null) {
                return false;
            }
            getTanksMethod = find(chemicalHandlerClass, "getChemicalTanks", "getTanks");
            getStackMethod = find(chemicalHandlerClass, "getChemicalInTank", "getChemical");
            stackAmountMethod = find(Class.forName("mekanism.api.chemical.ChemicalStack"), "getAmount");
            stackEmptyMethod = find(Class.forName("mekanism.api.chemical.ChemicalStack"), "isEmpty");
            stackCopyMethod = find(Class.forName("mekanism.api.chemical.ChemicalStack"), "copy");
            extractMethod = findAction(chemicalHandlerClass, "extractChemical", 3, 2);
            insertMethod = findInsert(chemicalHandlerClass);
            available = getTanksMethod != null && getStackMethod != null && stackAmountMethod != null
                    && extractMethod != null && insertMethod != null;
        } catch (Throwable t) {
            available = false;
        }
        return available;
    }

    private static Method find(Class<?> cls, String... names) {
        for (String name : names) {
            for (Method m : cls.getMethods()) {
                if (m.getName().equals(name) && m.getParameterCount() == 0) {
                    return m;
                }
            }
        }
        return null;
    }

    private static Method findAction(Class<?> cls, String name, int... argCounts) {
        for (Method m : cls.getMethods()) {
            if (!m.getName().equals(name)) {
                continue;
            }
            for (int count : argCounts) {
                if (m.getParameterCount() == count && (m.getParameterTypes()[count - 1].isEnum())) {
                    return m;
                }
            }
        }
        return null;
    }

    private static Method findInsert(Class<?> cls) {
        for (Method m : cls.getMethods()) {
            if (!m.getName().equals("insertChemical")) {
                continue;
            }
            for (Class<?> p : m.getParameterTypes()) {
                if (p.isEnum()) {
                    return m;
                }
            }
        }
        return null;
    }

    private static Object getCapability(Level level, BlockPos pos, Direction side) {
        @SuppressWarnings({"rawtypes", "unchecked"})
        Object handler = level.getCapability((net.neoforged.neoforge.capabilities.BlockCapability) chemicalCapability, pos, side);
        if (handler == null || (chemicalHandlerClass != null && !chemicalHandlerClass.isInstance(handler))) {
            return null;
        }
        return handler;
    }

    private static int amountOf(Object stack) {
        try {
            if (stack == null || (stackEmptyMethod != null && Boolean.TRUE.equals(stackEmptyMethod.invoke(stack)))) {
                return 0;
            }
            Object amount = stackAmountMethod.invoke(stack);
            return amount instanceof Number n ? (int) Math.min(Integer.MAX_VALUE, Math.max(0L, n.longValue())) : 0;
        } catch (Throwable t) {
            return 0;
        }
    }

    public static boolean hasChemicalHandler(Level level, BlockPos pos, Direction side) {
        if (!init()) {
            return false;
        }
        try {
            return getCapability(level, pos, side) != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void transfer(Level level, List<PipeBlockEntity.Endpoint> inputs,
                                List<PipeBlockEntity.Endpoint> outputs, long limit) {
        transfer(level, inputs, outputs, limit, null);
    }

    public static void transfer(Level level, List<PipeBlockEntity.Endpoint> inputs,
                                List<PipeBlockEntity.Endpoint> outputs, long limit,
                                ChemicalCompat.OutputOrderer orderer) {
        if (!init() || level.isClientSide) {
            return;
        }
        long moved = 0L;
        for (PipeBlockEntity.Endpoint in : inputs) {
            if (moved >= limit) {
                break;
            }
            Object inHandler = getCapability(level, in.pos(), in.context());
            if (inHandler == null) {
                continue;
            }
            List<PipeBlockEntity.Endpoint> orderedOutputs = orderer == null ? outputs : orderer.order(in, outputs);
            for (PipeBlockEntity.Endpoint out : orderedOutputs) {
                if (moved >= limit) {
                    break;
                }
                Object outHandler = getCapability(level, out.pos(), out.context());
                if (outHandler == null) {
                    continue;
                }
                try {
                    int inTanks = (int) getTanksMethod.invoke(inHandler);
                    int outTanks = (int) getTanksMethod.invoke(outHandler);
                    for (int tin = 0; tin < inTanks && moved < limit; tin++) {
                        Object stack = getStackMethod.invoke(inHandler, tin);
                        int available = amountOf(stack);
                        if (available <= 0) {
                            continue;
                        }
                        int ask = (int) Math.min(available, Math.min(limit - moved, Integer.MAX_VALUE));
                        Object simStack = extractMethod.getParameterCount() == 3
                                ? invokeExtract3(inHandler, tin, ask, actionSimulate)
                                : extractMethod.invoke(inHandler, (long) ask, actionSimulate);
                        int simAmount = amountOf(simStack);
                        if (simAmount <= 0) {
                            continue;
                        }
                        for (int tout = 0; tout < outTanks && simAmount > 0; tout++) {
                            Object toInsert = stackCopyMethod != null ? stackCopyMethod.invoke(simStack) : simStack;
                            Object rem = invokeInsert(outHandler, tout, toInsert, actionSimulate);
                            int remAmount = amountOf(rem);
                            int accepted = Math.min(simAmount, Math.max(0, (stackAmountMethod.invoke(toInsert) instanceof Number n ? (int) n.longValue() : 0) - remAmount));
                            if (accepted <= 0) {
                                continue;
                            }
                            // Execute actual extraction and insertion for the accepted amount.
                            Object drained = extractMethod.getParameterCount() == 3
                                    ? invokeExtract3(inHandler, tin, accepted, actionExecute)
                                    : extractMethod.invoke(inHandler, (long) accepted, actionExecute);
                            int drainedAmount = amountOf(drained);
                            if (drainedAmount <= 0) {
                                continue;
                            }
                            Object remainder = invokeInsert(outHandler, tout, drained, actionExecute);
                            int filled = drainedAmount - amountOf(remainder);
                            if (filled > 0) {
                                moved += filled;
                            }
                            break;
                        }
                    }
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static Object invokeExtract3(Object handler, int tank, int amount, Object action) throws Exception {
        return extractMethod.invoke(handler, tank, (long) amount, action);
    }

    private static Object invokeInsert(Object handler, int tank, Object stack, Object action) throws Exception {
        Class<?>[] types = insertMethod.getParameterTypes();
        if (types.length == 3 && types[0] == int.class) {
            return insertMethod.invoke(handler, tank, stack, action);
        }
        return insertMethod.invoke(handler, stack, action);
    }
}
