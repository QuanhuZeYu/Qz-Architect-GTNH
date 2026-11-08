package club.heiqi.qz_architect.gtnh.client.appearance;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;
import java.util.function.LongFunction;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;

/** 包内资源代次模型缓存；族负责资格与模型内容，缓存只负责弱身份和资源生命周期。 */
@SideOnly(Side.CLIENT)
final class GregTechResourceModels<M> {
    private final Map<ForgeGregTechMachines.Definition, M> models = new WeakHashMap<>();
    private final Function<String, VanillaBlockAppearance.Unavailable> gap;
    private long resourceRevision = Long.MIN_VALUE;

    GregTechResourceModels(Function<String, VanillaBlockAppearance.Unavailable> gap) { this.gap = gap; }

    /** factory只在本次调用内使用；M须为独立资源数据，不能反向持有Definition弱键。 */
    synchronized M get(ForgeGregTechMachines.Definition definition, LongFunction<M> factory) {
        long revision = GregTechMachineResources.revision();
        if (resourceRevision != revision) { models.clear(); resourceRevision = revision; }
        M model = models.get(definition);
        if (model == null) {
            model = factory.apply(revision);
            if (revision != GregTechMachineResources.revision()) throw gap.apply("模型准备期间资源代次变化，等待重编译");
            models.put(definition, model);
        }
        if (revision != GregTechMachineResources.revision()) {
            models.clear();
            throw gap.apply("资源代次变化，等待重编译");
        }
        return model;
    }
}
