package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.fluids.FluidStack;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMagicalAbsorberProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 265范围对象的确切ABI；来源不依赖setter，世界订阅只在真实配置执行时更新。 */
final class GregTechMagicalAbsorberCodec {
    static final String TYPE = "gregtech.common.tileentities.generators.MTEMagicalEnergyAbsorber",
        GENERATOR = "gregtech.api.metatileentity.implementations.MTEBasicGenerator",
        TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock",
        TANK = "gregtech.api.metatileentity.implementations.MTEBasicTank", RANGE = TYPE + "$MagicalEnergyBB";
    static final String ROOT = "mMagicalEnergyBBTier", LABEL = "魔法吸能器";
    private GregTechMagicalAbsorberCodec() {}

    static final class SourceFacts {
        final Object prototype; final Class<?> type, rangeType; final int tierValue;
        final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final Field tier, inventory, range; final Method name, size, real, baseType, getTier, getDefaultTier, getMaxTier;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass(); rangeType = nativeClass(RANGE);
            name = method(type, "getMetaName", GregTechMetaFacts.COMMON, String.class);
            String machine = (String) call(name, prototype); int id = GregTechMagicalAbsorberProfile.nativeId(machine);
            tierValue = GregTechMagicalAbsorberProfile.tier(id);
            registry = GregTechMetaFacts.registry(prototype, TYPE, id, machine, LABEL);
            tier = field(type, "mTier", TIERED, byte.class);
            inventory = field(type, "mInventory", GregTechMetaFacts.COMMON, ItemStack[].class);
            size = GregTechInventoryAbi.size(type, GregTechMetaFacts.COMMON);
            real = method(type, "getRealInventory", GregTechMetaFacts.COMMON, ItemStack[].class);
            baseType = method(type, "getTileEntityBaseType", TIERED, byte.class);
            range = type.getDeclaredField("mMagicalEnergyBB");
            if (range.getType() != rangeType || !Modifier.isPrivate(range.getModifiers()) || !Modifier.isFinal(range.getModifiers())
                || Modifier.isStatic(range.getModifiers())) throw gap("范围对象原声明变化");
            range.setAccessible(true);
            getTier = rangeMethod(rangeType, "getTier", int.class);
            getDefaultTier = rangeMethod(rangeType, "getDefaultTier", int.class);
            getMaxTier = rangeMethod(rangeType, "getMaxTier", int.class);
            carrier = GregTechMetaFacts.carrier(type); shape(prototype);
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            registry.published(LABEL);
            if (definition == null || definition.prototype() != prototype || definition.id != registry.id || definition.pipe
                || definition.baseType != 1 || definition.circuitSlot != -1 || !registry.canonical.equals(definition.nativeCanonical))
                throw gap("固定用途或成品身份变化");
        }
        SemanticValue shape(Object meta) throws IOException {
            registry.published(LABEL);
            if (meta == null || meta.getClass() != type || !registry.canonical.equals(call(name, meta))
                || ((Byte) read(tier, meta)).intValue() != tierValue || ((Byte) call(baseType, meta)).intValue() != 1
                || !(meta instanceof IInventory) || !Integer.valueOf(GregTechMagicalAbsorberProfile.SLOTS).equals(call(size, meta)))
                throw gap("原生类型、等级或三槽布局变化");
            Object stacks = read(inventory, meta), box = read(range, meta);
            if (!(stacks instanceof ItemStack[]) || ((ItemStack[]) stacks).length != GregTechMagicalAbsorberProfile.SLOTS
                || call(real, meta) != stacks || box == null || box.getClass() != rangeType
                || !Integer.valueOf(tierValue).equals(call(getDefaultTier, box)) || !Integer.valueOf(tierValue + 2).equals(call(getMaxTier, box)))
                throw gap("真实库存backing或范围对象边界变化");
            carrier.present(meta, registry.id, 1, true, LABEL);
            SemanticValue value = GregTechMagicalAbsorberProfile.values((Integer) call(getTier, box)); checked(value, tierValue); return value;
        }
        SemanticValue source(NBTTagCompound raw, int slots) throws IOException {
            shape(prototype); resources(raw);
            if (slots != GregTechMagicalAbsorberProfile.SLOTS || raw.hasKey("Inventory") && !raw.hasKey("Inventory", 9))
                throw gap("来源真实库存布局错误");
            if (raw.hasKey(ROOT) && !raw.hasKey(ROOT, 3)) throw gap("来源范围等级不是INT");
            // 原生load缺根时getInteger=0，不采用构造默认等级。
            SemanticValue value = GregTechMagicalAbsorberProfile.values(raw.getInteger(ROOT)); checked(value, tierValue); return value;
        }
        void resources(NBTTagCompound raw) throws IOException { registry.published(LABEL); GregTechMetaFacts.zeroSteamNoFluid(raw, LABEL); }
    }
    static final class OperationFacts {
        final SourceFacts source; final Method setTier, update, remove, capacity, steam, steamCapacity, output; final Field fluid;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; setTier = rangeMethod(source.rangeType, "setTier", int.class, int.class);
            update = rangeMethod(source.rangeType, "update", void.class);
            remove = method(source.type, "onRemoval", TYPE, void.class);
            capacity = method(source.type, "getCapacity", GENERATOR, int.class);
            steam = method(source.type, "getSteamVar", GregTechMetaFacts.META, long.class);
            steamCapacity = method(source.type, "maxSteamStore", GregTechMetaFacts.META, long.class);
            output = method(source.type, "isEnetOutput", GENERATOR, boolean.class);
            method(source.type, "maxEUOutput", GENERATOR, long.class);
            fluid = field(source.type, "mFluid", TANK, FluidStack.class); shape(source.prototype);
        }
        void shape(Object meta) throws IOException {
            source.shape(meta);
            if (!Integer.valueOf(16000).equals(call(capacity, meta)) || !Long.valueOf(0).equals(call(steam, meta))
                || !Long.valueOf(0).equals(call(steamCapacity, meta)) || !Boolean.TRUE.equals(call(output, meta)) || read(fluid, meta) != null)
                throw gap("电气、零蒸汽或无可用流体燃料资格变化");
        }
        void apply(Object meta, SemanticValue wanted) throws IOException {
            shape(meta); int target = checked(wanted, source.tierValue);
            TileEntity tile = source.carrier.live(meta, source.registry.id, 1, false, LABEL);
            NBTTagCompound before = new NBTTagCompound(); tile.writeToNBT(before);
            Object box = read(source.range, meta);
            // setTier只钳制赋值；update与原生螺丝刀相同，会刷新世界水晶/源订阅，绝不在原型或预检调用。
            if (!Integer.valueOf(target).equals(call(setTier, box, target))) throw gap("原生范围setter未接受完整目标");
            try {
                call(update, box); shape(meta);
                NBTTagCompound after = new NBTTagCompound(); tile.writeToNBT(after);
                before.removeTag(ROOT); after.removeTag(ROOT);
                if (!wanted.equals(source.shape(meta)) || !before.equals(after)) throw gap("原生范围更新改变了配置以外的完整状态");
            } finally { tile.markDirty(); }
        }
    }
    private static Method rangeMethod(Class<?> type, String name, Class<?> result, Class<?>... parameters)
        throws ReflectiveOperationException, IOException {
        Method method = type.getDeclaredMethod(name, parameters); int flags = method.getModifiers();
        if (!RANGE.equals(type.getName()) || method.getReturnType() != result || Modifier.isStatic(flags)
            || Modifier.isPublic(flags) || Modifier.isProtected(flags) || Modifier.isPrivate(flags)) throw gap("范围方法原声明变化：" + name);
        method.setAccessible(true); return method;
    }
    static int checked(SemanticValue values, int tier) throws IOException {
        String problem = GregTechMagicalAbsorberProfile.INSTANCE.validate(values);
        if (!problem.isEmpty()) throw gap(problem);
        int target = SemanticFields.integer(values, "range_tier", -1);
        if (target > tier + 2) throw gap("范围等级超过固定成品上限"); return target;
    }
    static ForgeBlockContent.HostEncodingGap gap(String problem) { return new ForgeBlockContent.HostEncodingGap(LABEL + problem); }
}
