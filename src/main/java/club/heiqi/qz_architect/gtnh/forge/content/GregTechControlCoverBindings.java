package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagInt;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverControlProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 四种命名通行策略只保存配置；确切电缆和框架沿原生入口刷新派生锁。 */
public final class GregTechControlCoverBindings {
    private GregTechControlCoverBindings() {}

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
