package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechWorldAcceleratorProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 来源编解码独立于工具ABI；私有配置只读，正常变更只走真实玩家工具。 */
final class GregTechWorldAcceleratorCodec {
    static final String TYPE = "gregtech.common.tileentities.machines.basic.MTEWorldAccelerator",
        TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock";
    private GregTechWorldAcceleratorCodec() {}
    static final class SourceFacts {
        final Object prototype; final Class<?> type;
        final Field tier, inventory, mode, speed, radius;
        final Method size, real, baseType, save, load;
        final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final int level, metadata;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass();
            if (!TIERED.equals(type.getSuperclass().getName())) throw gap("世界加速器直接父类变化");
            tier = field(type, "mTier", TIERED, byte.class); level = ((Byte) read(tier, prototype)).intValue();
            if (GregTechWorldAcceleratorProfile.nativeId(level) < 0) throw gap("世界加速器等级身份变化");
            registry = GregTechMetaFacts.registry(prototype, TYPE, GregTechWorldAcceleratorProfile.nativeId(level), GregTechWorldAcceleratorProfile.machine(level), "世界加速器");
            carrier = GregTechMetaFacts.carrier(type);
            inventory = field(type, "mInventory", GregTechMetaFacts.COMMON, ItemStack[].class);
            size = GregTechInventoryAbi.size(type, GregTechMetaFacts.COMMON);
            real = method(type, "getRealInventory", GregTechMetaFacts.COMMON, ItemStack[].class);
            baseType = method(type, "getTileEntityBaseType", TIERED, byte.class); metadata = ((Byte) call(baseType, prototype)).intValue();
            mode = privateField(type, "mMode", byte.class); speed = privateField(type, "_mSpeedTierOverride", int.class); radius = privateField(type, "_mRadiusTierOverride", int.class);
            save = method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class);
            load = method(type, "loadNBTData", TYPE, void.class, NBTTagCompound.class);
            shape(prototype);
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            registry.published("世界加速器");
            if (definition == null || definition.prototype() != prototype || definition.id != registry.id || definition.pipe
                || definition.baseType != metadata || definition.circuitSlot != -1 || !registry.canonical.equals(definition.nativeCanonical)) throw gap("世界加速器固定用途身份变化");
        }
        void shape(Object meta) throws IOException {
            registry.published("世界加速器");
            if (meta == null || meta.getClass() != type || !(meta instanceof IInventory) || !registry.canonical.equals(call(registry.name, meta))
                || !Byte.valueOf((byte) level).equals(read(tier, meta)) || !Byte.valueOf((byte) metadata).equals(call(baseType, meta))
                || !Integer.valueOf(0).equals(call(size, meta))) throw gap("世界加速器精确类型、等级或零槽布局变化");
            Object items = read(inventory, meta);
            if (!(items instanceof ItemStack[]) || ((ItemStack[]) items).length != 0 || call(real, meta) != items) throw gap("世界加速器零槽backing变化");
            carrier.present(meta, registry.id, metadata, true, "世界加速器");
        }
        void resources(NBTTagCompound raw) throws IOException {
            registry.published("世界加速器");
            // EU完整原始余额由共同Store承担，包含合法raw overcap；此处仅约束无蒸汽、无流体。
            if (raw.hasKey("mStoredSteam") && (!raw.hasKey("mStoredSteam", 4) || raw.getLong("mStoredSteam") != 0)) throw gap("世界加速器来源含未承担的蒸汽");
            if (raw.hasKey("mFluid") || raw.hasKey("mFluidOut")) throw gap("世界加速器来源含未承担的流体身份");
            if (raw.hasKey("Inventory")) {
                if (!raw.hasKey("Inventory", 9) || ((NBTTagList) raw.getTag("Inventory")).tagCount() != 0) throw gap("世界加速器零槽来源库存含项或类型错误");
            }
        }
        SemanticValue source(NBTTagCompound raw, int slots) throws IOException {
            resources(raw); if (slots != 0) throw gap("世界加速器来源须为零槽");
            for (String key : GregTechWorldAcceleratorProfile.INSTANCE.sourceFields()) if (raw.hasKey(key) && !raw.hasKey(key, 1)) throw gap("世界加速器来源配置须为BYTE：" + key);
            int speed = raw.hasKey("mSpeed") ? raw.getByte("mSpeed") : level;
            int radius = raw.hasKey("mRadius") ? raw.getByte("mRadius") : level;
            // -1是原生lazy getter哨兵；load后首次读取归为本机tier。
            return checked(GregTechWorldAcceleratorProfile.values(raw.getByte("mAccelMode"), speed == -1 ? level : speed, radius == -1 ? level : radius), level);
        }
        SemanticValue configuration(Object meta) throws IOException {
            shape(meta);
            int s = ((Integer) read(speed, meta)).intValue(), r = ((Integer) read(radius, meta)).intValue();
            return checked(GregTechWorldAcceleratorProfile.values(((Byte) read(mode, meta)).intValue(), s == -1 ? level : s, r == -1 ? level : r), level);
        }
    }
    static final class OperationFacts {
        final SourceFacts source; final Method wrench, screw, speed, radius;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; Class<?> type = source.type;
            wrench = method(type, "onWrenchRightClick", TYPE, boolean.class, ForgeDirection.class, ForgeDirection.class, EntityPlayer.class, float.class, float.class, float.class, ItemStack.class);
            screw = method(type, "onScrewdriverRightClick", TYPE, void.class, ForgeDirection.class, EntityPlayer.class, float.class, float.class, float.class, ItemStack.class);
            speed = method(type, "getSpeedTierOverride", TYPE, int.class); radius = method(type, "getRadiusTierOverride", TYPE, int.class);
        }
        void shape(Object meta) throws IOException { source.shape(meta); source.carrier.live(meta, source.registry.id, source.metadata, meta == source.prototype, "世界加速器"); }
        SemanticValue configuration(Object meta) throws IOException {
            shape(meta); SemanticValue value = source.configuration(meta);
            if (!Integer.valueOf(number(value, "speed")).equals(call(speed, meta)) || !Integer.valueOf(number(value, "radius")).equals(call(radius, meta))) throw gap("世界加速器原生getter完整回读不符");
            return value;
        }
        void requireActor(Object meta, EntityPlayer actor) throws IOException {
            if (meta == null) GregTechActors.require(actor == null ? null : actor.worldObj, actor);
            else { shape(meta); TileEntity tile = source.carrier.live(meta, source.registry.id, source.metadata, false, "世界加速器"); GregTechActors.require(tile.getWorldObj(), actor); }
        }
        void toggle(Object meta, EntityPlayer actor, SemanticValue before) throws IOException {
            actor.setSneaking(false); call(screw, meta, ForgeDirection.UP, actor, 0.5F, 0.5F, 0.5F, null);
            expect(meta, GregTechWorldAcceleratorProfile.values(1 - number(before, "mode"), number(before, "speed"), number(before, "radius")));
        }
        void expect(Object meta, SemanticValue expected) throws IOException {
            if (!expected.equals(configuration(meta))) throw gap("世界加速器原生工具三项完整回读不符");
        }
        void apply(Object meta, SemanticValue wanted, EntityPlayer actor) throws IOException {
            SemanticValue current = configuration(meta); if (wanted.equals(current)) return;
            requireActor(meta, actor); boolean sneaking = actor.isSneaking();
            try {
                for (int i = 0; number(current, "speed") != number(wanted, "speed") && i < source.level; i++) {
                    requireActor(meta, actor);
                    if (!Boolean.TRUE.equals(call(wrench, meta, ForgeDirection.UP, ForgeDirection.UP, actor, 0.5F, 0.5F, 0.5F, null))) throw gap("世界加速器原生扳手拒绝速度配置");
                    expect(meta, GregTechWorldAcceleratorProfile.values(number(current, "mode"), next(number(current, "speed"), source.level), number(current, "radius"))); current = configuration(meta);
                }
                if (number(current, "radius") != number(wanted, "radius")) {
                    if (number(current, "mode") != 0) { toggle(meta, actor, current); current = configuration(meta); }
                    for (int i = 0; number(current, "radius") != number(wanted, "radius") && i < source.level; i++) {
                        requireActor(meta, actor); actor.setSneaking(true); call(screw, meta, ForgeDirection.UP, actor, 0.5F, 0.5F, 0.5F, null);
                        expect(meta, GregTechWorldAcceleratorProfile.values(0, number(current, "speed"), next(number(current, "radius"), source.level))); current = configuration(meta);
                    }
                }
                if (number(current, "mode") != number(wanted, "mode")) { requireActor(meta, actor); toggle(meta, actor, current); }
                expect(meta, wanted); ((IInventory) meta).markDirty();
            } finally { actor.setSneaking(sneaking); }
        }
    }
    private static Field privateField(Class<?> type, String name, Class<?> value) throws ReflectiveOperationException, IOException {
        Field field = type.getDeclaredField(name);
        if (field.getType() != value || !Modifier.isPrivate(field.getModifiers()) || Modifier.isStatic(field.getModifiers())) throw gap("世界加速器只读字段声明变化：" + name);
        field.setAccessible(true); return field;
    }
    static int number(SemanticValue value, String key) { return (int) SemanticFields.get(value, key).bits(); }
    private static int next(int value, int tier) { return value == tier ? 1 : value + 1; }
    static SemanticValue checked(SemanticValue value, int tier) throws IOException {
        String problem = GregTechWorldAcceleratorProfile.INSTANCE.validate(value, tier); if (!problem.isEmpty()) throw gap(problem); return value;
    }
    static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
