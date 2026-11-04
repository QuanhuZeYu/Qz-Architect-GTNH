package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagInt;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechCoverControlProfiles;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 四种命名通行策略不保存当前工作状态；管线派生锁恢复尚无统一回调时显式保留缺口。 */
public final class GregTechControlCoverBindings {
    private GregTechControlCoverBindings() {}

    public static GregTechCoverBindings.Binding shutter() {
        return GregTechCoverBindings.standard("gregtech.common.covers.CoverShutter", 0, true, new ShutterData(),
            new GregTechCoverBindings.Hooks() {
                @Override public void preflightPrototype(Object prototype) throws IOException {
                    if (inherits(prototype, "gregtech.api.metatileentity.MetaPipeEntity")) throw pipeGap();
                }
                @Override public void preflightCarrier(Object host) throws IOException {
                    if (inherits(host, "gregtech.api.metatileentity.BaseMetaPipeEntity")) throw pipeGap();
                }
            });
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

    private static boolean inherits(Object object, String name) {
        if (object == null) return false;
        for (Class<?> type = object.getClass(); type != null; type = type.getSuperclass()) if (type.getName().equals(name)) return true;
        return false;
    }
    private static ForgeBlockContent.HostEncodingGap pipeGap() { return gap("快门管线派生锁尚无完整恢复回调，保留现场"); }
    private static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
