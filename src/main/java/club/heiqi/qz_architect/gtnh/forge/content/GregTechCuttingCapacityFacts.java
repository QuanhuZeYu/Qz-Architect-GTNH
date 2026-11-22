package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/** 刀片属于真实库存；这里只读固定物品事实派生容量，不把刀片或运行容量变成配置。 */
final class GregTechCuttingCapacityFacts {
    private static final String TYPE = "gregtech.common.tileentities.machines.multi.MTEIndustrialCuttingMachine";
    private static final String ITEM_LIST = "gregtech.api.enums.ItemList", UTILITY = "gregtech.api.util.GTUtility";
    private final Method inventory, controllerSlot, slotIndex, inputVoltage, voltageTier, recipeSlot, equivalent;
    private final Blade[] blades;

    GregTechCuttingCapacityFacts(Class<?> type) throws ReflectiveOperationException, IOException {
        if (!TYPE.equals(type.getName())) throw gap("不是现代切割机精确叶类");
        inventory = method(type, "getRealInventory", GregTechMetaFacts.COMMON, ItemStack[].class);
        controllerSlot = method(type, "getControllerSlot", GregTechStandardControllerType.MULTI, ItemStack.class);
        slotIndex = method(type, "getControllerSlotIndex", GregTechStandardControllerType.MULTI, int.class);
        inputVoltage = method(type, "getMaxInputVoltage", GregTechStandardControllerType.EXTENDED, long.class);
        Class<?> utility = nativeClass(UTILITY, type.getClassLoader());
        voltageTier = staticMethod(utility, "getTier", UTILITY, byte.class, long.class);
        equivalent = staticMethod(utility, "areUnificationsEqual", UTILITY, boolean.class, ItemStack.class, ItemStack.class, boolean.class);
        recipeSlot = type.getDeclaredMethod("canUseControllerSlotForRecipe");
        if (recipeSlot.getReturnType() != boolean.class || !Modifier.isProtected(recipeSlot.getModifiers())
            || Modifier.isStatic(recipeSlot.getModifiers())) throw gap("刀片非配方消耗槽声明变化");
        recipeSlot.setAccessible(true);
        Class<?> items = nativeClass(ITEM_LIST, type.getClassLoader());
        Method form = method(items, "get", ITEM_LIST, ItemStack.class, long.class, Object[].class);
        Class<?> tiers = nativeClass(TYPE + "$SawbladeTiers", type.getClassLoader());
        Object[] constants = tiers.getEnumConstants();
        if (constants == null || constants.length != 4) throw gap("原生刀片等级域变化");
        Field multiplier = tiers.getDeclaredField("parallelPerVoltageTier");
        if (multiplier.getType() != int.class || !Modifier.isFinal(multiplier.getModifiers())
            || Modifier.isStatic(multiplier.getModifiers())) throw gap("刀片倍率字段声明变化");
        multiplier.setAccessible(true);
        blades = new Blade[] {
            new Blade(items, form, constants, multiplier, "T1Sawblade", "TungstenTitaniumCarbide", 2),
            new Blade(items, form, constants, multiplier, "T2Sawblade", "MysteriousCrystal", 3),
            new Blade(items, form, constants, multiplier, "T3Sawblade", "Neutronium", 4),
            new Blade(items, form, constants, multiplier, "T4Sawblade", "TranscendentMetal", 6)
        };
    }

    int expected(Object meta) throws IOException {
        if (!Integer.valueOf(1).equals(call(slotIndex, meta)) || !Boolean.FALSE.equals(call(recipeSlot, meta)))
            throw gap("真实刀片槽或非消耗合同变化");
        ItemStack[] items = (ItemStack[]) call(inventory, meta);
        if (items == null || items.length != 2 || call(controllerSlot, meta) != items[1]) throw gap("刀片槽不属于两槽真实库存");
        ItemStack blade = items[1];
        int factor = 0;
        for (Blade fact : blades) {
            fact.published();
            // 265 isStackInvalid只拒负数量，0数量也识别刀片；真实物料数量准入仍归Inventory。
            // isStackEqual(stack,false,true)沿统一化比较并忽略NBT；完整NBT仍由Inventory保存。
            if (factor == 0 && blade != null && blade.stackSize >= 0 && blade.getItem() != null
                && Boolean.TRUE.equals(call(equivalent, null, blade, fact.form, true))) factor = fact.multiplier;
        }
        // 空刀/非刀片原生容量为0；与面板parallel.limit的配置下限相互独立，新装前后都按各自现场核验。
        if (factor == 0) return 0;
        int tier = ((Number) call(voltageTier, null, ((Number) call(inputVoltage, meta)).longValue())).intValue();
        if (tier < 0) throw gap("输入电压等级越界");
        return factor * tier;
    }

    private static final class Blade {
        final ItemStack form;
        final int multiplier;
        private final String identity;

        Blade(Class<?> items, Method get, Object[] tiers, Field factor, String item, String tier, int multiplier)
            throws ReflectiveOperationException, IOException {
            Field entry = staticField(items, item, ITEM_LIST, items);
            if (!Modifier.isFinal(entry.getModifiers())) throw gap("刀片ItemList声明可变");
            ItemStack stack = (ItemStack) call(get, read(entry, null), 1L, new Object[0]);
            if (stack == null || stack.getItem() == null || stack.stackSize != 1) throw gap("固定刀片物品不可用：" + item);
            form = stack.copy();
            identity = Item.itemRegistry.getNameForObject(form.getItem());
            this.multiplier = multiplier;
            boolean matched = false;
            for (Object value : tiers) if (tier.equals(((Enum<?>) value).name())) {
                if (!Integer.valueOf(multiplier).equals(read(factor, value))) throw gap("刀片等级倍率变化：" + tier);
                matched = true;
            }
            if (!matched) throw gap("缺少固定刀片等级：" + tier);
            published();
        }

        void published() throws IOException {
            if (identity == null || Item.itemRegistry.getObject(identity) != form.getItem()
                || !identity.equals(Item.itemRegistry.getNameForObject(form.getItem()))) throw gap("刀片固定物品注册变化");
        }
    }

    private static IOException gap(String detail) { return GregTechMetaFacts.gap("GT现代切割机容量：" + detail); }
}
