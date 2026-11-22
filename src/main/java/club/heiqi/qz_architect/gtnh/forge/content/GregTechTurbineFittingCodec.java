package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechTurbineFittingProfile;

/** 仅固定表内精确叶；来源只读与正常工具分别冻结，不扩大继承树准入。 */
final class GregTechTurbineFittingCodec {
    static final String KEY = "turbineFitting";
    private static final String G = "gregtech.common.tileentities.machines.multi.", M = G + "turbines.",
        X = "gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.production.turbines.",
        MULTI = "gregtech.api.metatileentity.implementations.MTEMultiBlockBase";
    private GregTechTurbineFittingCodec() {}
    private static final class Descriptor {
        final String type, owner, canonical; final int id; final boolean xl, modernXL;
        Descriptor(String prefix, String leaf, String parent, int id, String canonical, boolean xl) {
            type = prefix + leaf; owner = prefix + parent; this.id = id; this.canonical = canonical; this.xl = xl;
            this.modernXL = GregTechModernTurbineResourceFacts.BASE.equals(owner);
        }
    }
    private static final Descriptor[] TYPES = {
        new Descriptor(GregTechModernTurbineResourceFacts.PREFIX, "MTEXLTurbineSteam", "MTEXLTurbineBase", 15519, "multimachine.largerturbine", false),
        new Descriptor(GregTechModernTurbineResourceFacts.PREFIX, "MTEXLTurbineHPSteam", "MTEXLTurbineBase", 15520, "multimachine.largerhpturbine", false),
        new Descriptor(GregTechModernTurbineResourceFacts.PREFIX, "MTEXLTurbineSCSteam", "MTEXLTurbineBase", 15521, "multimachine.largerscturbine", false),
        new Descriptor(GregTechModernTurbineResourceFacts.PREFIX, "MTEXLTurbineGas", "MTEXLTurbineBase", 15522, "multimachine.largergasturbine", false),
        new Descriptor(GregTechModernTurbineResourceFacts.PREFIX, "MTEXLTurbinePlasma", "MTEXLTurbineBase", 15523, "multimachine.largerplasmaturbine", false),
        new Descriptor(G, "MTELargeTurbineSteamLegacy", "MTELargeTurbineLegacy", 1131, "multimachine.largeturbine", false),
        new Descriptor(G, "MTELargeTurbineGasLegacy", "MTELargeTurbineLegacy", 1151, "multimachine.largegasturbine", false),
        new Descriptor(G, "MTELargeTurbineHPSteamLegacy", "MTELargeTurbineLegacy", 1152, "multimachine.largehpturbine", false),
        new Descriptor(G, "MTELargeTurbinePlasmaLegacy", "MTELargeTurbineLegacy", 1153, "multimachine.largeplasmaturbine", false),
        new Descriptor(M, "MTELargeTurbineSteam", "MTELargeTurbineBase", 15524, "multimachine.largeturbine", false),
        new Descriptor(M, "MTELargeTurbineHPSteam", "MTELargeTurbineBase", 15525, "multimachine.largehpturbine", false),
        new Descriptor(M, "MTELargeTurbineSCSteam", "MTELargeTurbineBase", 15526, "supercriticalsteamturbine", false),
        new Descriptor(M, "MTELargeTurbineGas", "MTELargeTurbineBase", 15527, "multimachine.largegasturbine", false),
        new Descriptor(M, "MTELargeTurbinePlasma", "MTELargeTurbineBase", 15528, "multimachine.largeplasmaturbine", false),
        new Descriptor(X, "MTELargerTurbineSteamLegacy", "MTELargerTurbineBaseLegacy", 865, "multimachine.largerturbine", true),
        new Descriptor(X, "MTELargerTurbineHPSteamLegacy", "MTELargerTurbineBaseLegacy", 866, "multimachine.largerhpturbine", true),
        new Descriptor(X, "MTELargerTurbineGasLegacy", "MTELargerTurbineBaseLegacy", 31073, "multimachine.largergasturbine", true),
        new Descriptor(X, "MTELargerTurbinePlasmaLegacy", "MTELargerTurbineBaseLegacy", 31074, "multimachine.largerplasmaturbine", true),
        new Descriptor(X, "MTELargerTurbineSCSteamLegacy", "MTELargerTurbineBaseLegacy", 31076, "multimachine.largerscturbine", true)
    };
    static Descriptor descriptor(Object prototype) {
        if (prototype != null) for (Descriptor type : TYPES) if (type.type.equals(prototype.getClass().getName())) return type;
        return null;
    }
    static final class SourceFacts {
        final Class<?> type; final Descriptor descriptor;
        final GregTechMetaFacts.Registry registry;
        final GregTechMetaFacts.Carrier carrier;
        final Field looseFit, inventory;
        final Method save, slots, looseMode;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            descriptor = descriptor(prototype);
            if (descriptor == null) throw gap("未声明的精确原型");
            type = prototype.getClass();
            if (!descriptor.owner.equals(type.getSuperclass().getName())) throw gap("精确父链变化");
            registry = GregTechMetaFacts.registry(prototype, descriptor.type, descriptor.id, descriptor.canonical, "涡轮松紧");
            carrier = GregTechMetaFacts.carrier(type);
            looseFit = flag(type, descriptor.owner);
            inventory = field(type, "mInventory", GregTechMetaFacts.COMMON, ItemStack[].class);
            slots = GregTechInventoryAbi.size(type, GregTechMetaFacts.COMMON);
            save = method(type, "saveNBTData", descriptor.owner, void.class, NBTTagCompound.class);
            method(type, "loadNBTData", descriptor.owner, void.class, NBTTagCompound.class);
            looseMode = descriptor.xl || descriptor.modernXL ? method(type, "isLooseMode", descriptor.owner, boolean.class) : null;
            shape(prototype);
            if (!GregTechTurbineFittingProfile.values(false).equals(configuration(prototype))) throw gap("原型松紧缺省变化");
        }
        void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            registry.published("涡轮松紧");
            if (definition.prototype() != registry.prototype || definition.id != registry.id) throw gap("固定Definition身份变化");
            Object value = meta == null ? registry.prototype : meta; shape(value);
            if (!registry.canonical.equals(call(registry.name, value))) throw gap("运行canonical变化");
            carrier.present(value, registry.id, definition.baseType, true, "涡轮松紧");
        }
        private void shape(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type || !Integer.valueOf(2).equals(call(slots, meta))) throw gap("精确运行类或两槽布局变化");
            Object backing = read(inventory, meta);
            if (!(backing instanceof ItemStack[]) || ((ItemStack[]) backing).length != 2) throw gap("两槽backing变化");
        }
        SemanticValue source(NBTTagCompound raw) throws IOException {
            if (!raw.hasKey(KEY)) return GregTechTurbineFittingProfile.values(false);
            // 原生getBoolean先按numeric 99窄化BYTE；合法数值不局限于0/1。
            if (!raw.hasKey(KEY, 99)) throw gap("松紧开关不是原生数值类型");
            return GregTechTurbineFittingProfile.values(raw.getBoolean(KEY));
        }
        SemanticValue configuration(Object meta) throws IOException {
            shape(meta);
            NBTTagCompound raw = new NBTTagCompound(); call(save, meta, raw);
            if (!raw.hasKey(KEY)) throw gap("原生保存缺松紧开关");
            SemanticValue actual = source(raw); boolean stored = (Boolean) read(looseFit, meta);
            if (!actual.equals(GregTechTurbineFittingProfile.values(stored))) throw gap("字段与原生保存不符");
            if (looseMode != null && !Boolean.valueOf(stored).equals(call(looseMode, meta))) throw gap("公开getter与原生保存不符");
            return actual;
        }
    }
    static final class OperationFacts {
        final SourceFacts source; final Method screw, front;
        final Field inputHatches, inputBusses;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source;
            if (source.descriptor.xl) {
                screw = method(source.type, "onModeChangeByScrewdriver", source.descriptor.owner, void.class,
                    ForgeDirection.class, EntityPlayer.class, float.class, float.class, float.class);
                inputHatches = field(source.type, "mInputHatches", MULTI, ArrayList.class);
                inputBusses = field(source.type, "mInputBusses", MULTI, ArrayList.class);
            } else {
                screw = method(source.type, "onScrewdriverRightClick", source.descriptor.owner, void.class,
                    ForgeDirection.class, EntityPlayer.class, float.class, float.class, float.class, ItemStack.class);
                inputHatches = inputBusses = null;
            }
            front = method(source.carrier.carrierType, "getFrontFacing", GregTechMetaFacts.BASE, ForgeDirection.class);
        }
        void preflight(Object meta, SemanticValue wanted) throws IOException {
            if (meta == null || wanted.equals(source.configuration(meta)) || inputHatches == null) return;
            // 旧XL正常hook清外仓recipeMap，而外仓会持久化该键；形成态不能以单格配置改写外仓。
            // 来源照常捕获松紧；新机不搬运扫描列表，空列表可正常回调；相等时保持原现场。
            Object hatches = read(inputHatches, meta), busses = read(inputBusses, meta);
            if (!(hatches instanceof ArrayList) || !(busses instanceof ArrayList)) throw gap("旧XL输入仓扫描列表变化");
            if (!((ArrayList<?>) hatches).isEmpty() || !((ArrayList<?>) busses).isEmpty())
                throw gap("旧XL松紧切换会清除关联输入仓的持久recipeMap，须先解除输入仓关联");
        }
        void requireActor(Object meta, EntityPlayer actor, int metadata) throws IOException {
            if (meta == null) GregTechActors.require(actor == null ? null : actor.worldObj, actor);
            else live(meta, actor, metadata);
        }
        private TileEntity live(Object meta, EntityPlayer actor, int metadata) throws IOException {
            source.registry.published("涡轮松紧");
            TileEntity tile = source.carrier.live(meta, source.registry.id, metadata, false, "涡轮松紧");
            GregTechActors.require(tile.getWorldObj(), actor); return tile;
        }
        void apply(Object meta, SemanticValue wanted, EntityPlayer actor, int metadata) throws IOException {
            if (wanted.equals(source.configuration(meta))) return;
            preflight(meta, wanted);
            TileEntity tile = live(meta, actor, metadata);
            ForgeDirection side = (ForgeDirection) call(front, tile);
            if (side == null || side == ForgeDirection.UNKNOWN) throw gap("现场front无效");
            NBTTagCompound before = new NBTTagCompound(); tile.writeToNBT(before);
            ItemStack[] backing = (ItemStack[]) read(source.inventory, meta); ItemStack[] items = backing.clone();
            boolean sneaking = actor.isSneaking(); float yaw = actor.rotationYaw, pitch = actor.rotationPitch;
            if (source.descriptor.xl) call(screw, meta, side, actor, 0.5F, 0.5F, 0.5F);
            else call(screw, meta, side, actor, 0.5F, 0.5F, 0.5F, null);
            SemanticValue actual = source.configuration(meta);
            if (live(meta, actor, metadata) != tile || call(front, tile) != side || read(source.inventory, meta) != backing)
                throw gap("工具改变载体、front或库存backing");
            for (int slot = 0; slot < items.length; slot++) if (backing[slot] != items[slot]) throw gap("工具替换库存实物引用");
            NBTTagCompound after = new NBTTagCompound(); tile.writeToNBT(after);
            before.removeTag(KEY); after.removeTag(KEY);
            if (!wanted.equals(actual) || !before.equals(after) || actor.isSneaking() != sneaking
                || Float.compare(actor.rotationYaw, yaw) != 0 || Float.compare(actor.rotationPitch, pitch) != 0)
                throw gap("工具改变所属松紧以外的持久状态或玩家姿态");
            ((IInventory) meta).markDirty();
        }
    }
    private static Field flag(Class<?> type, String owner) throws ReflectiveOperationException, IOException {
        // 从精确叶向上取最近声明，阻止子类隐藏字段；这里只读，不注入protected字段。
        Class<?> declaring = type;
        while (declaring != null) {
            try {
                Field field = declaring.getDeclaredField("looseFit"); int flags = field.getModifiers();
                if (!owner.equals(declaring.getName()) || field.getType() != boolean.class || !Modifier.isProtected(flags)
                    || Modifier.isStatic(flags) || Modifier.isFinal(flags)) throw gap("looseFit最近owner或声明变化");
                field.setAccessible(true); return field;
            } catch (NoSuchFieldException absent) { declaring = declaring.getSuperclass(); }
        }
        throw gap("缺少looseFit字段");
    }
    static void checked(SemanticValue value) throws IOException {
        String problem = GregTechTurbineFittingProfile.INSTANCE.validate(value); if (!problem.isEmpty()) throw gap(problem);
    }
    static IOException gap(String problem) { return GregTechMetaFacts.gap("GT涡轮松紧：" + problem); }
}
