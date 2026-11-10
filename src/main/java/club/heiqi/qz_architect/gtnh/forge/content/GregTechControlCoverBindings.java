package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagInt;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverControlProfiles;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 命名通行与检测策略只保存配置；快门另沿原生入口刷新确切管道派生锁。 */
public final class GregTechControlCoverBindings {
    static final String ACTIVITY_TYPE = "gregtech.common.covers.CoverDoesWork";
    private GregTechControlCoverBindings() {}

    public static GregTechCoverBindings.Binding activityDetector() {
        GregTechCoverBindings.Binding delegate = GregTechCoverBindings.standard(ACTIVITY_TYPE, 5, true, new ActivityData(), new GregTechCoverBindings.Hooks() {
            @Override public void preflightPrototype(Object prototype) throws IOException { activityMachine(prototype, GregTechMetaFacts.META); }
            @Override public void preflightCarrier(Object host) throws IOException { activityMachine(host, GregTechMetaFacts.BASE); }
        });
        return new GregTechCoverBindings.Binding() {
            @Override public String implementation() { return ACTIVITY_TYPE; }
            @Override public GregTechCoverBindings.Prepared prepare(GregTechCoverBindings.RegistrationFacts facts) throws IOException {
                Class<?> type = facts.nativeType;
                try {
                    String cover = "gregtech.common.covers.Cover";
                    method(type, "getMinimumTickRate", ACTIVITY_TYPE, int.class);
                    method(type, "getVariable", "gregtech.common.covers.CoverLegacyData", int.class);
                    method(type, "onPlayerAttach", cover, void.class, net.minecraft.entity.player.EntityPlayer.class, net.minecraft.item.ItemStack.class);
                    method(type, "onCoverRemoval", cover, void.class);
                    method(type, "onCoverScrewdriverClick", ACTIVITY_TYPE, void.class, net.minecraft.entity.player.EntityPlayer.class, float.class, float.class, float.class);
                    method(type, "doCoverThings", ACTIVITY_TYPE, void.class, byte.class, long.class);
                    method(type, "manipulatesSidedRedstoneOutput", ACTIVITY_TYPE, boolean.class);
                    for (String name : new String[] {"letsEnergyIn", "letsEnergyOut"}) method(type, name, ACTIVITY_TYPE, boolean.class);
                } catch (ReflectiveOperationException | SecurityException failure) { throw new IOException("活动检测盖板正常操作ABI不可用", failure); }
                // 机器规范化已排除派生红石；只在正常tick更新，不在安装时主动推进tick或回放输出。
                return delegate.prepare(facts);
            }
        };
    }

    private static void activityMachine(Object value, String expectedBase) throws IOException {
        // 管道/框架仍把六面redstone_outputs作为正式目标；本族不扩展其派生输出归属，首写前明确拒绝。
        if (value != null) for (Class<?> type = value.getClass(); type != null; type = type.getSuperclass())
            if (expectedBase.equals(type.getName())) return;
        throw gap("活动检测盖板施工只支持标准GT机器，管道和框架的红石派生输出尚未准入");
    }

    private static final class ActivityData implements GregTechCoverBindings.Data {
        private static final GregTechCoverProfiles.Profile PROFILE = GregTechCoverControlProfiles.activityDetector();
        @Override public SemanticValue decode(NBTBase data) throws IOException {
            if (!(data instanceof NBTTagInt)) throw gap("活动检测盖板来源d需要INT");
            int value = ((NBTTagInt) data).func_150287_d();
            // 6/7同时置idle与enabled，原生getter和tick判断优先级不同；未知位保原资料并拒绝。
            if (value < 0 || value > 5) throw gap("活动检测盖板来源d含未知位或互斥检测位");
            return SemanticValue.properties(
                SemanticValue.property("detection", SemanticValue.text(GregTechCoverControlProfiles.DETECTIONS.get(value / 2))),
                SemanticValue.property("signal", SemanticValue.text(GregTechCoverControlProfiles.SIGNALS.get(value % 2))));
        }
        @Override public NBTBase encode(SemanticValue values) throws IOException {
            String problem = PROFILE.problem(values); if (!problem.isEmpty()) throw gap(problem);
            return new NBTTagInt(2 * GregTechCoverControlProfiles.DETECTIONS.indexOf(SemanticFields.text(values, "detection"))
                + GregTechCoverControlProfiles.SIGNALS.indexOf(SemanticFields.text(values, "signal")));
        }
    }

    public static GregTechCoverBindings.Binding shutter() {
        return new GregTechCoverBindings.Binding() {
            @Override public String implementation() { return "gregtech.common.covers.CoverShutter"; }
            @Override public GregTechCoverBindings.Prepared prepare(GregTechCoverBindings.RegistrationFacts facts) throws IOException {
                GregTechPipeCoverHandling pipes = new GregTechPipeCoverHandling(facts.nativeType.getClassLoader());
                GregTechCoverBindings.Prepared delegate = GregTechCoverBindings.standard(implementation(), 0, true, new ShutterData(), new GregTechCoverBindings.Hooks() {
                    @Override public void preflightPrototype(Object prototype) throws IOException { pipes.prototype(prototype); }
                    @Override public void preflightCarrier(Object host) throws IOException { pipes.preflightCarrier(host); }
                    @Override public void afterApply(Object host) throws IOException { pipes.afterApply(host); }
                }).prepare(facts);
                return delegate == null ? null : new ShutterPrepared(delegate, pipes);
            }
        };
    }

    /** 与当前Prepared一同固定ABI；恢复不另建能力表或保留旧MTE。 */
    static GregTechPipeCoverHandling pipes(GregTechCoverBindings.Prepared prepared) throws IOException {
        if (!(prepared instanceof ShutterPrepared)) throw gap("当前快门绑定未声明已核管道恢复能力");
        return ((ShutterPrepared) prepared).pipes;
    }
    private static final class ShutterPrepared implements GregTechCoverBindings.Prepared {
        final GregTechCoverBindings.Prepared delegate;
        final GregTechPipeCoverHandling pipes;
        ShutterPrepared(GregTechCoverBindings.Prepared delegate, GregTechPipeCoverHandling pipes) { this.delegate = delegate; this.pipes = pipes; }
        @Override public String implementation() { return delegate.implementation(); }
        @Override public int minimumTickRate() { return delegate.minimumTickRate(); }
        @Override public SemanticValue decode(NBTBase data) throws IOException { return delegate.decode(data); }
        @Override public NBTBase encode(SemanticValue configuration) throws IOException { return delegate.encode(configuration); }
        @Override public Object create(net.minecraft.item.ItemStack item, net.minecraftforge.common.util.ForgeDirection side, Object host) throws IOException { return delegate.create(item, side, host); }
        @Override public void preflightPrototype(Object prototype) throws IOException { delegate.preflightPrototype(prototype); }
        @Override public void preflightCarrier(Object host) throws IOException { delegate.preflightCarrier(host); }
        @Override public void afterApply(Object host) throws IOException { delegate.afterApply(host); }
    }

    private static final class ShutterData implements GregTechCoverBindings.Data {
        @Override public SemanticValue decode(NBTBase data) throws IOException {
            if (!(data instanceof NBTTagInt)) throw gap("快门盖板来源d需要INT");
            int ordinal = ((NBTTagInt) data).func_150287_d();
            if (ordinal < 0 || ordinal >= GregTechCoverControlProfiles.SHUTTER_MODES.size()) throw gap("快门来源含未知模式，保留原资料");
            return SemanticValue.properties(SemanticValue.property("mode", SemanticValue.text(GregTechCoverControlProfiles.SHUTTER_MODES.get(ordinal))));
        }
        @Override public NBTBase encode(SemanticValue values) throws IOException {
            String problem = GregTechCoverControlProfiles.shutter().problem(values);
            if (!problem.isEmpty()) throw gap(problem);
            return new NBTTagInt(GregTechCoverControlProfiles.SHUTTER_MODES.indexOf(SemanticFields.text(values, "mode")));
        }
    }

    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
