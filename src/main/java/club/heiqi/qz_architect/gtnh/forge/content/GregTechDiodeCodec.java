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
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDiodeProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 二极管只读来源事实与正常螺丝刀操作分开冻结；原生私有字段只读。 */
final class GregTechDiodeCodec {
    static final String TYPE = "bartworks.common.tileentities.tiered.MTEDiode", HULL = "gregtech.api.metatileentity.implementations.MTEBasicHull";
    private GregTechDiodeCodec() {}
    static final class SourceFacts {
        final Object prototype; final Class<?> type; final Field maximum, amperage, inventory; final Method real, size;
        final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final GregTechMetaFacts.ZeroSlotTiered layout; final int tier, metadata, limit;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass();
            if (!HULL.equals(type.getSuperclass().getName())) throw gap("二极管父类变化");
            layout = new GregTechMetaFacts.ZeroSlotTiered(prototype); tier = layout.level; metadata = layout.metadata;
            String canonical = (String) call(method(type, "getMetaName", GregTechMetaFacts.COMMON, String.class), prototype);
            int id = GregTechDiodeProfile.nativeId(canonical); limit = GregTechDiodeProfile.maximum(id);
            if (limit < 0 || GregTechDiodeProfile.tier(id) != tier) throw gap("二极管型号或等级变化");
            registry = GregTechMetaFacts.registry(prototype, TYPE, id, canonical, "二极管"); carrier = GregTechMetaFacts.carrier(type);
            maximum = privateLong(type, "maxAmps"); amperage = privateLong(type, "aAmps");
            inventory = field(type, "mInventory", GregTechMetaFacts.COMMON, ItemStack[].class);
            real = method(type, "getRealInventory", GregTechMetaFacts.COMMON, ItemStack[].class); size = GregTechInventoryAbi.size(type, GregTechMetaFacts.COMMON);
            method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class); method(type, "loadNBTData", TYPE, void.class, NBTTagCompound.class);
            method(type, "getCapacity", TYPE, int.class); method(type, "canTankBeFilled", TYPE, boolean.class);
            shape(prototype);
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            registry.published("二极管");
            if (definition == null || definition.prototype() != prototype || definition.pipe || definition.id != registry.id
                || !registry.canonical.equals(definition.nativeCanonical) || !layout.matchesDefinition(definition.baseType, definition.circuitSlot)) throw gap("二极管固定用途身份变化");
        }
        void shape(Object meta) throws IOException {
            registry.published("二极管");
            if (meta == null || meta.getClass() != type || !registry.canonical.equals(call(registry.name, meta)) || ((Long) read(maximum, meta)).longValue() != limit) throw gap("二极管精确类型、名称或额定安培变化");
            // 注册构造继承Hull的一槽；newMetaEntity明确构造零槽，不能把原型占位槽当作现场库存。
            if (meta == prototype) {
                Object stacks = read(inventory, meta);
                if (!(stacks instanceof ItemStack[]) || ((ItemStack[]) stacks).length != 1 || ((ItemStack[]) stacks)[0] != null
                    || !Integer.valueOf(1).equals(call(size, meta)) || call(real, meta) != stacks) throw gap("二极管注册原型占位槽变化");
            } else layout.shape(meta, tier, "二极管");
            // 完整恢复的写前token会只读尚未绑定世界的replacement；正常工具和库存写入另核真实live现场。
            carrier.present(meta, registry.id, metadata, true, "二极管");
        }
        void resources(NBTTagCompound raw) throws IOException {
            registry.published("二极管"); GregTechMetaFacts.zeroSteamNoFluid(raw, "二极管");
            GregTechMetaFacts.emptyInventory(raw, "二极管来源库存类型错误", "二极管零槽来源库存含项");
        }
        SemanticValue source(NBTTagCompound raw, int slots) throws IOException {
            resources(raw); if (slots != 0) throw gap("二极管来源须为零槽");
            if (!raw.hasKey("maxAmp", 4) || raw.getLong("maxAmp") != limit || !raw.hasKey("Amps", 4)) throw gap("二极管来源额定安培或LONG配置不符");
            return checked(GregTechDiodeProfile.values(raw.getLong("Amps")), limit);
        }
        SemanticValue configuration(Object meta) throws IOException { shape(meta); return checked(GregTechDiodeProfile.values(((Long) read(amperage, meta)).longValue()), limit); }
    }
    static final class OperationFacts {
        final SourceFacts source; final Method screw, input, output;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; Class<?> type = source.type;
            screw = method(type, "onScrewdriverRightClick", TYPE, void.class, ForgeDirection.class, EntityPlayer.class, float.class, float.class, float.class, ItemStack.class);
            input = method(type, "maxAmperesIn", TYPE, long.class); output = method(type, "maxAmperesOut", TYPE, long.class);
        }
        SemanticValue configuration(Object meta) throws IOException {
            SemanticValue value = source.configuration(meta); long current = GregTechDiodeProfile.amperage(value);
            if (((Number) call(input, meta)).longValue() != current || ((Number) call(output, meta)).longValue() != current) throw gap("二极管原生双向安培读回不符");
            return value;
        }
        void requireActor(Object meta, EntityPlayer actor) throws IOException {
            if (meta == null) GregTechActors.require(actor == null ? null : actor.worldObj, actor);
            else { source.shape(meta); TileEntity tile = source.carrier.live(meta, source.registry.id, source.metadata, false, "二极管"); GregTechActors.require(tile.getWorldObj(), actor); }
        }
        void apply(Object meta, SemanticValue wanted, EntityPlayer actor) throws IOException {
            SemanticValue current = configuration(meta); if (wanted.equals(current)) return;
            requireActor(meta, actor); boolean sneaking = actor.isSneaking();
            try {
                actor.setSneaking(true);
                for (int step = 0; !wanted.equals(current) && step <= source.limit; step++) {
                    requireActor(meta, actor);
                    long expected = GregTechDiodeProfile.amperage(current) == source.limit ? 0 : GregTechDiodeProfile.amperage(current) + 1;
                    call(screw, meta, ForgeDirection.UP, actor, 0.5F, 0.5F, 0.5F, null);
                    current = configuration(meta);
                    if (!GregTechDiodeProfile.values(expected).equals(current)) throw gap("二极管正常工具完整读回不符");
                }
                if (!wanted.equals(current)) throw gap("二极管正常工具未到达目标安培");
                ((IInventory) meta).markDirty();
            } finally { actor.setSneaking(sneaking); }
        }
    }
    private static Field privateLong(Class<?> type, String name) throws ReflectiveOperationException, IOException {
        Field value = type.getDeclaredField(name); int flags = value.getModifiers();
        if (value.getType() != long.class || !Modifier.isPrivate(flags) || Modifier.isStatic(flags) || Modifier.isFinal(flags)) throw gap("二极管只读字段变化：" + name);
        value.setAccessible(true); return value;
    }
    static SemanticValue checked(SemanticValue value, int maximum) throws IOException { String invalid = GregTechDiodeProfile.INSTANCE.validate(value, maximum); if (!invalid.isEmpty()) throw gap(invalid); return value; }
    static ForgeBlockContent.HostEncodingGap gap(String detail) { return new ForgeBlockContent.HostEncodingGap(detail); }
}
