package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.LinkedHashSet;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBuckProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** Buck来源只读，GUI公开setter写入单独要求真实actor/live；不回放历史NBT。 */
final class GregTechBuckCodec {
    static final String TYPE = "tectech.thing.metaTileEntity.single.MTEBuckConverter";
    private static final String TIERED = "gregtech.api.metatileentity.implementations.MTETieredMachineBlock";
    private static final String[] ROOTS = {"eVoltage", "eVoltageTier", "eUsingTiers", "eAmperage"};
    private GregTechBuckCodec() {}
    static final class SourceFacts {
        final Object prototype; final Class<?> type; final int tier, metadata;
        final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier; final GregTechMetaFacts.ZeroSlotTiered layout;
        final Method save, raw, level, using, amps, actual, input, output, inAmps, outAmps, capacity, minimum, inputFace, outputFace, facing, work, front;
        final Field voltageField; final long[] voltages; final long[] original; final long voltage;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            this.prototype = prototype; type = prototype.getClass(); Class<?> parent = type;
            for (String expected : new String[]{TYPE, TIERED, GregTechMetaFacts.META, GregTechMetaFacts.COMMON}) {
                if (parent != nativeClass(expected)) throw gap("Buck精确父链变化"); parent = parent.getSuperclass();
            }
            layout = new GregTechMetaFacts.ZeroSlotTiered(prototype); tier = layout.level; metadata = layout.metadata;
            String canonical = (String) call(method(type, "getMetaName", GregTechMetaFacts.COMMON, String.class), prototype);
            int id = GregTechBuckProfile.nativeId(canonical);
            if (tier != GregTechBuckProfile.tier(id) || tier < 0 || metadata != GregTechBuckProfile.metadata(tier)) throw gap("Buck注册等级或metadata变化");
            registry = GregTechMetaFacts.registry(prototype, TYPE, id, canonical, "Buck"); carrier = GregTechMetaFacts.carrier(type);
            save = method(type, "saveNBTData", TYPE, void.class, NBTTagCompound.class); method(type, "loadNBTData", TYPE, void.class, NBTTagCompound.class);
            raw = method(type, "getVoltage", TYPE, int.class); level = method(type, "getVoltageTier", TYPE, byte.class);
            using = method(type, "isUsingTiers", TYPE, boolean.class); amps = method(type, "getAmperage", TYPE, int.class);
            actual = method(type, "getActualVoltage", TYPE, long.class); input = method(type, "maxEUInput", TYPE, long.class); output = method(type, "maxEUOutput", TYPE, long.class);
            inAmps = method(type, "maxAmperesIn", TYPE, long.class); outAmps = method(type, "maxAmperesOut", TYPE, long.class);
            capacity = method(type, "maxEUStore", TYPE, long.class); minimum = method(type, "getMinimumStoredEU", TYPE, long.class);
            inputFace = method(type, "isInputFacing", TYPE, boolean.class, ForgeDirection.class); outputFace = method(type, "isOutputFacing", TYPE, boolean.class, ForgeDirection.class);
            facing = method(type, "isFacingValid", TYPE, boolean.class, ForgeDirection.class); work = method(nativeClass(GregTechMetaFacts.BASE), "isAllowedToWork", GregTechMetaFacts.BASE, boolean.class);
            front = method(nativeClass(GregTechMetaFacts.BASE), "getFrontFacing", GregTechMetaFacts.BASE, ForgeDirection.class);
            method(type, "onPostTick", GregTechMetaFacts.COMMON, void.class, nativeClass(GregTechMetaFacts.TILE), long.class);
            method(type, "initDefaultModes", GregTechMetaFacts.COMMON, void.class, NBTTagCompound.class);
            method(type, "setItemNBT", GregTechMetaFacts.COMMON, void.class, NBTTagCompound.class);
            Class<?> values = nativeClass("gregtech.api.enums.GTValues"); voltageField = staticField(values, "V", values.getName(), long[].class);
            voltages = (long[]) read(voltageField, null); original = voltages.clone(); voltage = GregTechBuckProfile.voltage(tier);
            if (voltages.length <= tier) throw gap("Buck电压表缺等级");
            for (int i = 0; i <= tier; i++) if (voltages[i] != GregTechBuckProfile.voltage(i)) throw gap("Buck原V表变化");
            shape(prototype);
        }
        void published() throws IOException {
            registry.published("Buck"); if (read(voltageField, null) != voltages || !Arrays.equals(original, voltages)) throw gap("Buck固定电压表变化");
        }
        void definition(ForgeGregTechMachines.Definition definition) throws IOException {
            published(); if (definition == null || definition.prototype() != prototype || definition.pipe || definition.id != registry.id
                || !registry.canonical.equals(definition.nativeCanonical) || !layout.matchesDefinition(definition.baseType, definition.circuitSlot)) throw gap("Buck固定用途变化");
        }
        /** 同次校形返回已核配置；各操作阶段仍重新观察现场。 */
        SemanticValue shape(Object value) throws IOException {
            published(); if (value == null || value.getClass() != type || !registry.canonical.equals(call(registry.name, value))) throw gap("Buck精确身份变化");
            layout.shape(value, tier, "Buck"); carrier.present(value, registry.id, metadata, true, "Buck");
            SemanticValue configuration = saved(value); checked(configuration, tier);
            // 265公式使用LONG移位；UMV/UXV容量超过INT，不能经进度条的int getter取值。
            if (!Long.valueOf(voltage << 4).equals(call(capacity, value)) || !Long.valueOf(voltage << 2).equals(call(minimum, value))
                || !Long.valueOf(voltage).equals(call(input, value)) || !Long.valueOf(2).equals(call(inAmps, value))) throw gap("Buck固定电气公式变化");
            for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) if (!Boolean.TRUE.equals(call(facing, value, side))) throw gap("Buck六侧front资格变化");
            return configuration;
        }
        private SemanticValue saved(Object value) throws IOException {
            NBTTagCompound tag = new NBTTagCompound(); call(save, value, tag);
            if (!tag.func_150296_c().equals(new LinkedHashSet<>(Arrays.asList(ROOTS)))) throw gap("Buck叶save不再精确四根");
            SemanticValue configuration = sourceValue(tag);
            if (!configuration.equals(GregTechBuckProfile.values((Integer)call(raw,value), (Byte)call(level,value), (Boolean)call(using,value), (Integer)call(amps,value)))) throw gap("Buck公开getter与save不符");
            return configuration;
        }
        SemanticValue configuration(Object value) throws IOException { return shape(value); }
        void resources(NBTTagCompound raw) throws IOException { published(); GregTechMetaFacts.zeroSteamNoFluid(raw,"Buck"); GregTechMetaFacts.emptyInventory(raw,"Buck库存不是列表","Buck零槽来源含库存"); }
        SemanticValue source(NBTTagCompound raw, int slots) throws IOException {
            resources(raw); if (slots != 0 || !raw.hasKey("Inventory",9)) throw gap("Buck来源缺完整零槽Inventory");
            SemanticValue result = sourceValue(raw); checked(result,tier); return result;
        }
        void verifyRuntime(Object value, SemanticValue expected, Boolean expectedWork) throws IOException {
            SemanticValue config = configuration(value); if (expected != null && !expected.equals(config)) throw gap("Buck四项配置读回不符");
            Object tile = carrier.tile(value); boolean allowed = (Boolean)call(work,tile);
            if (expectedWork != null && allowed != expectedWork.booleanValue()) throw gap("Buck工作许可读回不符");
            long selected = SemanticFields.flag(config,"using_tiers") ? voltages[(int)SemanticFields.get(config,"voltage_tier").bits()] : SemanticFields.integer(config,"raw_voltage",0);
            long outputVoltage = allowed ? Math.min(selected,voltage) : 0, outputAmps = allowed ? Math.min(SemanticFields.integer(config,"amperage",0),64) : 0;
            if (!Long.valueOf(selected).equals(call(actual,value)) || !Long.valueOf(outputVoltage).equals(call(output,value)) || !Long.valueOf(outputAmps).equals(call(outAmps,value))) throw gap("Buck实际电压安培与配置关系不符");
            // front发光图标不是输出口；背面始终输入，只有work许可下四侧输出。
            ForgeDirection front = (ForgeDirection)call(this.front,tile), back = front.getOpposite();
            for (ForgeDirection side : ForgeDirection.VALID_DIRECTIONS) if ((Boolean)call(inputFace,value,side) != (side == back)
                || (Boolean)call(outputFace,value,side) != (allowed && side != front && side != back)) throw gap("Buck六侧端口关系变化");
        }
        void verifyState(Object value, SemanticValue state) throws IOException {
            SemanticValue wanted = GregTechMetaProfiles.values(state,GregTechBuckProfile.ID); checked(wanted,tier);
            SemanticValue allowed = SemanticFields.get(state,"work_allowed"); if (allowed != null && allowed.type != SemanticValue.Type.BOOLEAN) throw gap("Buck工作许可须为BOOLEAN");
            verifyRuntime(value,wanted,allowed == null ? null : allowed.bits()!=0);
        }
    }
    static final class OperationFacts {
        final SourceFacts source; final Method raw, level, using, amps;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source=source; Class<?> type=source.type;
            raw=method(type,"setVoltage",TYPE,void.class,int.class); level=method(type,"setVoltageTier",TYPE,void.class,byte.class);
            using=method(type,"setUsingTiers",TYPE,void.class,boolean.class); amps=method(type,"setAmperage",TYPE,void.class,int.class);
        }
        void requireActor(Object meta, EntityPlayer actor) throws IOException {
            if(meta==null)GregTechActors.require(actor==null?null:actor.worldObj,actor);
            else{source.shape(meta);TileEntity tile=source.carrier.live(meta,source.registry.id,source.metadata,false,"Buck");GregTechActors.require(tile.getWorldObj(),actor);}
        }
        void apply(Object meta, SemanticValue wanted, EntityPlayer actor) throws IOException {
            SemanticValue current=source.configuration(meta); if(wanted.equals(current)){source.verifyRuntime(meta,wanted,null);return;}
            requireActor(meta,actor); TileEntity tile=source.carrier.live(meta,source.registry.id,source.metadata,false,"Buck");
            NBTTagCompound before=new NBTTagCompound();tile.writeToNBT(before);
            // 四个GUI Sync入口只putfield，保留inactive值与合法的高amp组合，不执行按钮附加clamp。
            call(raw,meta,SemanticFields.integer(wanted,"raw_voltage",0));call(level,meta,(byte)SemanticFields.get(wanted,"voltage_tier").bits());
            call(using,meta,SemanticFields.flag(wanted,"using_tiers"));call(amps,meta,SemanticFields.integer(wanted,"amperage",0));
            requireActor(meta,actor);source.verifyRuntime(meta,wanted,null);NBTTagCompound after=new NBTTagCompound();tile.writeToNBT(after);
            for(String root:ROOTS){before.removeTag(root);after.removeTag(root);}
            if(!before.equals(after))throw gap("Buck正常setter改变四配置以外的完整状态");((IInventory)meta).markDirty();
        }
    }
    static SemanticValue sourceValue(NBTTagCompound raw) throws IOException {
        if(!raw.hasKey("eVoltage",3)||!raw.hasKey("eVoltageTier",1)||!raw.hasKey("eUsingTiers",1)||!raw.hasKey("eAmperage",3)
            ||raw.getByte("eUsingTiers")<0||raw.getByte("eUsingTiers")>1)throw gap("Buck来源须为INT/BYTE/BOOLEAN BYTE/INT四根");
        // capture只消费原生save后的新根；eEUT/eAMP是load优先别名，不能进入回放。
        return GregTechBuckProfile.values(raw.getInteger("eVoltage"),raw.getByte("eVoltageTier"),raw.getBoolean("eUsingTiers"),raw.getInteger("eAmperage"));
    }
    static void checked(SemanticValue value,int tier)throws IOException{String problem=GregTechBuckProfile.validateTier(value,tier);if(!problem.isEmpty())throw gap(problem);}
    static ForgeBlockContent.HostEncodingGap gap(String reason){return new ForgeBlockContent.HostEncodingGap(reason);}
}
