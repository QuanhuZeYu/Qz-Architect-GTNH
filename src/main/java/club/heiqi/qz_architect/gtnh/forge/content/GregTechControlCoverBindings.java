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
                            else standardMachine(prototype, GregTechMetaFacts.META);
                        }
                        @Override public void preflightCarrier(Object host) throws IOException {
                            if (GregTechPipeCoverHandling.isPipe(host)) pipes.preflightCarrier(host);
                            else standardMachine(host, GregTechMetaFacts.BASE);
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
        "detection", GregTechCoverControlProfiles.DETECTIONS, "活动检测"), true, -1, 2,
        Math.max(GregTechCoverObservation.longest(GregTechCoverControlProfiles.DETECTIONS), GregTechCoverObservation.longest(GregTechCoverControlProfiles.SIGNALS))); }
    public static GregTechCoverBindings.Binding playerDetector() {
        return detector("gregtech.common.covers.CoverPlayerDetector", 20, 20, new PolicyData(GregTechCoverControlProfiles.playerDetector(),
            "player_scope", GregTechCoverControlProfiles.PLAYER_SCOPES, "玩家检测"), true, -1, 1,
            GregTechCoverObservation.longest(GregTechCoverControlProfiles.PLAYER_SCOPES));
    }
    public static GregTechCoverBindings.Binding liquidMeter() {
        return detector("gregtech.common.covers.CoverLiquidMeter", 1, 5,
            new QuantityData(GregTechCoverControlProfiles.liquidMeter(), "minimum_amount", false, "液量检测"), false, 2, 2,
            GregTechCoverObservation.longest(GregTechCoverControlProfiles.SIGNALS));
    }
    public static GregTechCoverBindings.Binding itemMeter() {
        return detector("gregtech.common.covers.CoverItemMeter", 1, 5,
            new QuantityData(GregTechCoverControlProfiles.itemMeter(), "load_threshold", true, "物品量检测"), false, 3, 3,
            GregTechCoverObservation.longest(GregTechCoverControlProfiles.SIGNALS));
    }
    public static GregTechCoverBindings.Binding energyMeter() {
        return detector("gregtech.common.covers.CoverEUMeter", 20, 20, new EnergyData(), false, 3, 3,
            Math.max(GregTechCoverObservation.longest(GregTechCoverControlProfiles.ENERGY_MEASUREMENTS), GregTechCoverObservation.longest(GregTechCoverControlProfiles.SIGNALS)));
    }
    public static GregTechCoverBindings.Binding maintenanceDetector() {
        return detector("gregtech.common.covers.CoverNeedMaintainance", 60, 60, new OrdinalSignalData(
            GregTechCoverControlProfiles.maintenanceDetector(), "condition", GregTechCoverControlProfiles.MAINTENANCE_CONDITIONS, "维护检测"), true, -1, 2,
            Math.max(GregTechCoverObservation.longest(GregTechCoverControlProfiles.MAINTENANCE_CONDITIONS), GregTechCoverObservation.longest(GregTechCoverControlProfiles.SIGNALS)));
    }
    private static GregTechCoverBindings.Binding detector(String implementation, int minimum, int initial, GregTechCoverBindings.Data data, boolean legacy,
        int savedFields, int configurationFields, int configurationText) {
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
                // 输出归属由共同CoverState表达；六类均只等原生tick，不在安装或恢复中主动检测。
                // GT265三类legacy继承INT保存；其余确切类保存固定标量compound，正文无STRING。
                // 原decode最多三个平面字段；物品量with的中间两字段树沿共同四份配置包络覆盖。
                // 所有保存/配置键均不超过16字符；含LONG的标量统一由flat的TEXT结构保守报价，并非heap实测。
                return GregTechCoverObservation.attach(GregTechCoverBindings.standard(implementation, minimum, initial, true, data,
                    new DetectorCarrier(type.getClassLoader(), implementation)).prepare(facts), facts,
                    legacy ? "gregtech.common.covers.CoverLegacyData" : implementation, savedFields, 0, configurationFields, configurationText, null);
            }
        };
    }

    private static void standardMachine(Object value, String expectedBase) throws IOException {
        if (value != null) for (Class<?> type = value.getClass(); type != null; type = type.getSuperclass())
            if (expectedBase.equals(type.getName())) return;
        throw gap("工作控制盖板需要标准GT机器载体");
    }

    /** 标准原型决定载体类型，实际载体另核所需接口；不借用快门的MTE窄名单。 */
    private static final class DetectorCarrier implements GregTechCoverBindings.Hooks {
        private final Class<?> machine, pipe, machineBase, pipeBase;
        private final Class<?>[] required;
        DetectorCarrier(ClassLoader loader, String implementation) throws IOException {
            try {
                machine = nativeClass(GregTechMetaFacts.META, loader);
                pipe = nativeClass("gregtech.api.metatileentity.MetaPipeEntity", loader);
                machineBase = nativeClass(GregTechMetaFacts.BASE, loader);
                pipeBase = nativeClass("gregtech.api.metatileentity.BaseMetaPipeEntity", loader);
                java.util.List<Class<?>> interfaces = new java.util.ArrayList<>();
                Class<?> coverable = nativeClass("gregtech.api.interfaces.tileentity.ICoverable", loader);
                interfaces.add(coverable);
                // ItemMeter硬转IGregTechTileEntity；标准两类载体也由此取得MTE与原生库存事实。
                interfaces.add(nativeClass(GregTechMetaFacts.TILE, loader));
                if (ACTIVITY_TYPE.equals(implementation)) interfaces.add(nativeClass("gregtech.api.interfaces.tileentity.IMachineProgress", loader));
                if ("gregtech.common.covers.CoverLiquidMeter".equals(implementation)) interfaces.add(nativeClass("net.minecraftforge.fluids.IFluidHandler", loader));
                if ("gregtech.common.covers.CoverEUMeter".equals(implementation)) interfaces.add(nativeClass("gregtech.api.interfaces.tileentity.IBasicEnergyContainer", loader));
                if ("gregtech.common.covers.CoverPlayerDetector".equals(implementation)) {
                    if (coverable.getMethod("getWorld").getReturnType() != net.minecraft.world.World.class)
                        throw gap("玩家检测盖板世界ABI不符");
                    // GT265仅Y坐标返回short；按真实接口逐项核对，不能把XYZ统一假定为int。
                    if (coverable.getMethod("getXCoord").getReturnType() != int.class
                        || coverable.getMethod("getYCoord").getReturnType() != short.class
                        || coverable.getMethod("getZCoord").getReturnType() != int.class) throw gap("玩家检测盖板坐标ABI不符");
                }
                required = interfaces.toArray(new Class<?>[0]);
            } catch (ReflectiveOperationException | LinkageError missing) { throw new IOException("检测盖板标准载体接口不可用", missing); }
        }
        private void requireInterfaces(Class<?> type) throws IOException {
            for (Class<?> capability : required)
                if (!capability.isAssignableFrom(type)) throw gap("检测盖板标准载体缺少接口：" + capability.getName());
        }
        @Override public void preflightPrototype(Object prototype) throws IOException {
            if (machine.isInstance(prototype)) requireInterfaces(machineBase);
            else if (pipe.isInstance(prototype)) requireInterfaces(pipeBase);
            else throw gap("检测盖板原型需要标准MetaTileEntity或MetaPipeEntity");
        }
        @Override public void preflightCarrier(Object host) throws IOException {
            if (!machineBase.isInstance(host) && !pipeBase.isInstance(host)) throw gap("检测盖板载体需要标准BaseMetaTileEntity或BaseMetaPipeEntity");
            requireInterfaces(host.getClass());
        }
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
