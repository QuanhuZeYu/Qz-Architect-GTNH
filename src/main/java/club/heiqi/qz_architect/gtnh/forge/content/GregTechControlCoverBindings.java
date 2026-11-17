package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.util.List;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagInt;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverControlProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 命名通行与检测策略只保存配置；快门另沿原生入口刷新确切管道派生锁。 */
public final class GregTechControlCoverBindings {
    static final String ACTIVITY_TYPE = "gregtech.common.covers.CoverDoesWork", WORK_TYPE = "gregtech.common.covers.CoverControlsWork";
    private GregTechControlCoverBindings() {}

    public static GregTechCoverBindings.Binding workController() {
        return new GregTechCoverBindings.Binding() {
            @Override public String implementation() { return WORK_TYPE; }
            @Override public GregTechCoverBindings.Prepared prepare(GregTechCoverBindings.RegistrationFacts facts) throws IOException {
                try {
                    Class<?> type = facts.nativeType;
                    String cover = "gregtech.common.covers.Cover", legacy = "gregtech.common.covers.CoverLegacyData";
                    method(type, "getMinimumTickRate", WORK_TYPE, int.class);
                    method(type, "getVariable", legacy, int.class);
                    method(type, "readFromNbt", cover, void.class, NBTTagCompound.class);
                    method(type, "onPlayerAttach", cover, void.class, net.minecraft.entity.player.EntityPlayer.class, net.minecraft.item.ItemStack.class);
                    method(type, "onCoverRemoval", WORK_TYPE, void.class);
                    method(type, "onCoverScrewdriverClick", WORK_TYPE, void.class, net.minecraft.entity.player.EntityPlayer.class, float.class, float.class, float.class);
                    method(type, "doCoverThings", WORK_TYPE, void.class, byte.class, long.class);
                    method(type, "isRedstoneSensitive", WORK_TYPE, boolean.class, long.class);
                    method(type, "manipulatesSidedRedstoneOutput", cover, boolean.class);
                    staticMethod(type, "isCoverPlaceable", WORK_TYPE, boolean.class, net.minecraftforge.common.util.ForgeDirection.class,
                        net.minecraft.item.ItemStack.class, nativeClass("gregtech.api.interfaces.tileentity.ICoverable"));
                } catch (ReflectiveOperationException | SecurityException failure) { throw new IOException("工作控制盖板正常操作ABI不可用", failure); }
                // 拆除hook会启用机器；施工只回放配置，许可与安全故障退档交正常tick处理。
                GregTechPipeCoverHandling pipes = new GregTechPipeCoverHandling(facts.nativeType.getClassLoader());
                return GregTechCoverObservation.fixed(GregTechCoverBindings.standard(WORK_TYPE, 1, 1, true,
                    GregTechCoverBindings.PlacerAdmission.FIXED_REGISTERED, new WorkData(), new GregTechCoverBindings.Hooks() {
                        @Override public void preflightPrototype(Object prototype) throws IOException {
                            if (GregTechPipeCoverHandling.isPipe(prototype)) pipes.prototype(prototype);
                            else detectorMachine(prototype, GregTechMetaFacts.META);
                        }
                        @Override public void preflightCarrier(Object host) throws IOException {
                            if (GregTechPipeCoverHandling.isPipe(host)) pipes.preflightCarrier(host);
                            else detectorMachine(host, GregTechMetaFacts.BASE);
                        }
                        // Pipe/Frame同样实现IMachineProgress并自然派生许可；运输tick是否消费许可由原生管道决定。
                    }), "gregtech.common.covers.CoverLegacyData", -1, 0, 2,
                    GregTechCoverObservation.longest(GregTechCoverControlProfiles.WORK_CONDITIONS)).prepare(facts);
            }
        };
    }
    private static final class WorkData implements GregTechCoverBindings.Data {
        private static final GregTechCoverProfiles.Profile PROFILE = GregTechCoverControlProfiles.workController();
        @Override public SemanticValue decode(NBTBase data) throws IOException {
            if (!(data instanceof NBTTagInt)) throw gap("工作控制盖板来源d需要INT");
            int mode = ((NBTTagInt) data).func_150287_d();
            if (mode < 0 || mode > 5) throw gap("工作控制盖板来源超出完整0..5范围");
            return SemanticValue.properties(
                SemanticValue.property("condition", SemanticValue.text(GregTechCoverControlProfiles.WORK_CONDITIONS.get(mode % 3))),
                SemanticValue.property("safe_mode", SemanticValue.bool(mode >= 3)));
        }
        @Override public NBTBase encode(SemanticValue values) throws IOException {
            String problem = PROFILE.problem(values); if (!problem.isEmpty()) throw gap(problem);
            return new NBTTagInt((SemanticFields.flag(values, "safe_mode") ? 3 : 0)
                + GregTechCoverControlProfiles.WORK_CONDITIONS.indexOf(SemanticFields.text(values, "condition")));
        }
    }

    public static GregTechCoverBindings.Binding activityDetector() { return detector(ACTIVITY_TYPE, 5, 5, new OrdinalSignalData(GregTechCoverControlProfiles.activityDetector(),
        "detection", GregTechCoverControlProfiles.DETECTIONS, "活动检测"), true); }
    public static GregTechCoverBindings.Binding playerDetector() {
        return detector("gregtech.common.covers.CoverPlayerDetector", 20, 20, new PolicyData(GregTechCoverControlProfiles.playerDetector(),
            "player_scope", GregTechCoverControlProfiles.PLAYER_SCOPES, "玩家检测"), true);
    }
    public static GregTechCoverBindings.Binding liquidMeter() {
        return detector("gregtech.common.covers.CoverLiquidMeter", 1, 5,
            new QuantityData(GregTechCoverControlProfiles.liquidMeter(), "minimum_amount", false, "液量检测"), false);
    }
    public static GregTechCoverBindings.Binding itemMeter() {
        return detector("gregtech.common.covers.CoverItemMeter", 1, 5,
            new QuantityData(GregTechCoverControlProfiles.itemMeter(), "load_threshold", true, "物品量检测"), false);
    }
    public static GregTechCoverBindings.Binding energyMeter() {
        return detector("gregtech.common.covers.CoverEUMeter", 20, 20, new EnergyData(), false);
    }
    public static GregTechCoverBindings.Binding maintenanceDetector() {
        return detector("gregtech.common.covers.CoverNeedMaintainance", 60, 60, new OrdinalSignalData(
            GregTechCoverControlProfiles.maintenanceDetector(), "condition", GregTechCoverControlProfiles.MAINTENANCE_CONDITIONS, "维护检测"), true);
    }
    private static GregTechCoverBindings.Binding detector(String implementation, int minimum, int initial, GregTechCoverBindings.Data data, boolean legacy) {
        GregTechCoverBindings.Binding delegate = GregTechCoverBindings.standard(implementation, minimum, initial, true, data, new GregTechCoverBindings.Hooks() {
            @Override public void preflightPrototype(Object prototype) throws IOException { detectorMachine(prototype, GregTechMetaFacts.META); }
            @Override public void preflightCarrier(Object host) throws IOException { detectorMachine(host, GregTechMetaFacts.BASE); }
        });
        return new GregTechCoverBindings.Binding() {
            @Override public String implementation() { return implementation; }
            @Override public GregTechCoverBindings.Prepared prepare(GregTechCoverBindings.RegistrationFacts facts) throws IOException {
                Class<?> type = facts.nativeType;
                try {
                    String cover = "gregtech.common.covers.Cover";
                    method(type, "getMinimumTickRate", implementation, int.class);
                    if (legacy) method(type, "getVariable", "gregtech.common.covers.CoverLegacyData", int.class);
                    method(type, "onPlayerAttach", cover, void.class, net.minecraft.entity.player.EntityPlayer.class, net.minecraft.item.ItemStack.class);
                    method(type, "onCoverRemoval", cover, void.class);
                    method(type, "onCoverScrewdriverClick", implementation, void.class, net.minecraft.entity.player.EntityPlayer.class, float.class, float.class, float.class);
                    method(type, "doCoverThings", implementation, void.class, byte.class, long.class);
                    method(type, "manipulatesSidedRedstoneOutput", implementation, boolean.class);
                    for (String name : new String[] {"letsEnergyIn", "letsEnergyOut"}) method(type, name, implementation, boolean.class);
                } catch (ReflectiveOperationException | SecurityException failure) { throw new IOException("红石检测盖板正常操作ABI不可用", failure); }
                // 机器规范化已排除派生红石；只在正常tick更新，不在安装时主动推进tick或回放输出。
                return delegate.prepare(facts);
            }
        };
    }

    private static void detectorMachine(Object value, String expectedBase) throws IOException {
        // 管道/框架仍把六面redstone_outputs作为正式目标；本族不扩展其派生输出归属，首写前明确拒绝。
        if (value != null) for (Class<?> type = value.getClass(); type != null; type = type.getSuperclass())
            if (expectedBase.equals(type.getName())) return;
        throw gap("控制与检测盖板施工只支持标准GT机器，管道和框架尚未准入");
    }

    private static final class QuantityData implements GregTechCoverBindings.Data {
        private final GregTechCoverProfiles.Profile profile;
        private final String thresholdField, label;
        private final boolean selectedSlot;
        QuantityData(GregTechCoverProfiles.Profile profile, String thresholdField, boolean selectedSlot, String label) {
            this.profile = profile; this.thresholdField = thresholdField; this.selectedSlot = selectedSlot; this.label = label;
        }
        @Override public SemanticValue decode(NBTBase data) throws IOException {
            if (!(data instanceof NBTTagCompound)) throw gap(label + "来源d需要COMPOUND");
            NBTTagCompound tag = (NBTTagCompound) data;
            if (tag.func_150296_c().size() != (selectedSlot ? 3 : 2) || !tag.hasKey("invert", 1) || !tag.hasKey("threshold", 3)
                || (selectedSlot && !tag.hasKey("slot", 3)) || tag.getByte("invert") < 0 || tag.getByte("invert") > 1)
                throw gap(label + "来源需要唯一BOOLEAN invert、INT threshold和所属槽配置");
            SemanticValue values = SemanticValue.properties(
                SemanticValue.property("signal", SemanticValue.text(GregTechCoverControlProfiles.SIGNALS.get(tag.getByte("invert")))),
                SemanticValue.property(thresholdField, SemanticValue.intValue(tag.getInteger("threshold"))));
            if (selectedSlot) values = SemanticFields.with(values, "slot", SemanticValue.intValue(tag.getInteger("slot")));
            String problem = profile.problem(values); if (!problem.isEmpty()) throw gap(problem);
            return values;
        }
        @Override public NBTBase encode(SemanticValue values) throws IOException {
            String problem = profile.problem(values); if (!problem.isEmpty()) throw gap(problem);
            NBTTagCompound tag = new NBTTagCompound();
            tag.setBoolean("invert", "inverted".equals(SemanticFields.text(values, "signal")));
            tag.setInteger("threshold", (int) SemanticFields.get(values, thresholdField).bits());
            if (selectedSlot) tag.setInteger("slot", (int) SemanticFields.get(values, "slot").bits());
            return tag;
        }
    }

    private static final class OrdinalSignalData implements GregTechCoverBindings.Data {
        private final GregTechCoverProfiles.Profile profile;
        private final String field, label;
        private final List<String> choices;
        OrdinalSignalData(GregTechCoverProfiles.Profile profile, String field, List<String> choices, String label) {
            this.profile = profile; this.field = field; this.choices = choices; this.label = label;
        }
        @Override public SemanticValue decode(NBTBase data) throws IOException {
            if (!(data instanceof NBTTagInt)) throw gap(label + "来源d需要INT");
            int value = ((NBTTagInt) data).func_150287_d();
            // 活动旧6/7的互斥位不在命名域；维护完整保留七条件×两极性，未知编码保原资料并拒绝。
            if (value < 0 || value >= choices.size() * 2) throw gap(label + "来源d超出正常命名策略域");
            return SemanticValue.properties(
                SemanticValue.property(field, SemanticValue.text(choices.get(value / 2))),
                SemanticValue.property("signal", SemanticValue.text(GregTechCoverControlProfiles.SIGNALS.get(value % 2))));
        }
        @Override public NBTBase encode(SemanticValue values) throws IOException {
            String problem = profile.problem(values); if (!problem.isEmpty()) throw gap(problem);
            return new NBTTagInt(2 * choices.indexOf(SemanticFields.text(values, field))
                + GregTechCoverControlProfiles.SIGNALS.indexOf(SemanticFields.text(values, "signal")));
        }
    }
    private static final class EnergyData implements GregTechCoverBindings.Data {
        private static final GregTechCoverProfiles.Profile PROFILE = GregTechCoverControlProfiles.energyMeter();
        @Override public SemanticValue decode(NBTBase data) throws IOException {
            if (!(data instanceof NBTTagCompound)) throw gap("能源检测来源d需要COMPOUND");
            NBTTagCompound tag = (NBTTagCompound) data;
            if (tag.func_150296_c().size() != 3 || !tag.hasKey("typeOrdinal", 3) || !tag.hasKey("inverted", 1) || !tag.hasKey("threshold", 4)
                || tag.getInteger("typeOrdinal") < 0 || tag.getInteger("typeOrdinal") >= GregTechCoverControlProfiles.ENERGY_MEASUREMENTS.size()
                || tag.getByte("inverted") < 0 || tag.getByte("inverted") > 1 || tag.getLong("threshold") < 0)
                throw gap("能源检测来源需要正常模式INT、BOOLEAN inverted与非负LONG threshold");
            return SemanticValue.properties(
                SemanticValue.property("measurement", SemanticValue.text(GregTechCoverControlProfiles.ENERGY_MEASUREMENTS.get(tag.getInteger("typeOrdinal")))),
                SemanticValue.property("signal", SemanticValue.text(GregTechCoverControlProfiles.SIGNALS.get(tag.getByte("inverted")))),
                SemanticValue.property("minimum_reading", SemanticValue.longValue(tag.getLong("threshold"))));
        }
        @Override public NBTBase encode(SemanticValue values) throws IOException {
            String problem = PROFILE.problem(values); if (!problem.isEmpty()) throw gap(problem);
            NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger("typeOrdinal", GregTechCoverControlProfiles.ENERGY_MEASUREMENTS.indexOf(SemanticFields.text(values, "measurement")));
            tag.setBoolean("inverted", "inverted".equals(SemanticFields.text(values, "signal")));
            tag.setLong("threshold", SemanticFields.get(values, "minimum_reading").bits());
            return tag;
        }
    }

    public static GregTechCoverBindings.Binding shutter() {
        return new GregTechCoverBindings.Binding() {
            @Override public String implementation() { return "gregtech.common.covers.CoverShutter"; }
            @Override public GregTechCoverBindings.Prepared prepare(GregTechCoverBindings.RegistrationFacts facts) throws IOException {
                GregTechPipeCoverHandling pipes = new GregTechPipeCoverHandling(facts.nativeType.getClassLoader());
                GregTechCoverBindings.Prepared delegate = GregTechCoverBindings.standard(implementation(), 0, true, new PolicyData(GregTechCoverControlProfiles.shutter(), "mode", GregTechCoverControlProfiles.SHUTTER_MODES, "快门"), new GregTechCoverBindings.Hooks() {
                    @Override public void preflightPrototype(Object prototype) throws IOException { pipes.prototype(prototype); }
                    @Override public void preflightCarrier(Object host) throws IOException { pipes.preflightCarrier(host); }
                    @Override public void afterApply(Object host) throws IOException { pipes.afterApply(host); }
                }).prepare(facts);
                return delegate == null ? null : new ShutterPrepared(GregTechCoverObservation.attach(delegate, facts,
                    "gregtech.common.covers.CoverLegacyData", -1, 0, 1, GregTechCoverObservation.longest(GregTechCoverControlProfiles.SHUTTER_MODES), null), pipes);
            }
        };
    }

    /** 与当前Prepared一同固定ABI；恢复不另建能力表或保留旧MTE。 */
    static GregTechPipeCoverHandling pipes(GregTechCoverBindings.Prepared prepared) throws IOException {
        if (!(prepared instanceof ShutterPrepared)) throw gap("当前快门绑定未声明已核管道恢复能力");
        return ((ShutterPrepared) prepared).pipes;
    }
    private static final class ShutterPrepared implements GregTechCoverObservation.Qualified {
        final GregTechCoverBindings.Prepared delegate;
        final GregTechPipeCoverHandling pipes;
        ShutterPrepared(GregTechCoverBindings.Prepared delegate, GregTechPipeCoverHandling pipes) { this.delegate = delegate; this.pipes = pipes; }
        @Override public GregTechCoverObservation.Fixed observation() { return ((GregTechCoverObservation.Qualified) delegate).observation(); }
        @Override public String implementation() { return delegate.implementation(); }
        @Override public int minimumTickRate() { return delegate.minimumTickRate(); }
        @Override public SemanticValue decode(NBTBase data) throws IOException { return delegate.decode(data); }
        @Override public NBTBase encode(SemanticValue configuration) throws IOException { return delegate.encode(configuration); }
        @Override public Object create(net.minecraft.item.ItemStack item, net.minecraftforge.common.util.ForgeDirection side, Object host) throws IOException { return delegate.create(item, side, host); }
        @Override public void preflightPrototype(Object prototype) throws IOException { delegate.preflightPrototype(prototype); }
        @Override public void preflightCarrier(Object host) throws IOException { delegate.preflightCarrier(host); }
        @Override public void afterApply(Object host) throws IOException { delegate.afterApply(host); }
    }

    private static final class PolicyData implements GregTechCoverBindings.Data {
        private final GregTechCoverProfiles.Profile profile;
        private final String field, label;
        private final List<String> choices;
        PolicyData(GregTechCoverProfiles.Profile profile, String field, List<String> choices, String label) {
            this.profile = profile; this.field = field; this.choices = choices; this.label = label;
        }
        @Override public SemanticValue decode(NBTBase data) throws IOException {
            if (!(data instanceof NBTTagInt)) throw gap(label + "盖板来源d需要INT");
            int ordinal = ((NBTTagInt) data).func_150287_d();
            if (ordinal < 0 || ordinal >= choices.size()) throw gap(label + "来源含未知模式，保留原资料");
            return SemanticValue.properties(SemanticValue.property(field, SemanticValue.text(choices.get(ordinal))));
        }
        @Override public NBTBase encode(SemanticValue values) throws IOException {
            String problem = profile.problem(values); if (!problem.isEmpty()) throw gap(problem);
            return new NBTTagInt(choices.indexOf(SemanticFields.text(values, field)));
        }
    }

    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
