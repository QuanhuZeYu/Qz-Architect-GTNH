package club.heiqi.qz_architect.gtnh.forge.content;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 化工厂管壳等级来自原生扫描缓存；合法未成型0保留零容量，不提升为玩家配置。 */
final class GregTechChemicalPlantCapacityFacts {
    private final Class<?> type;
    private final Field pipeTier;
    GregTechChemicalPlantCapacityFacts(Class<?> type) throws ReflectiveOperationException, IOException {
        this.type = type;
        if (!GregTechStandardControllerType.GTPP_CHEMICAL_PLANT.type.equals(type.getName())) throw gap("精确类型变化");
        pipeTier = type.getDeclaredField("mPipeCasingTier");
        int flags = pipeTier.getModifiers();
        if (pipeTier.getType() != int.class || !Modifier.isPrivate(flags) || Modifier.isStatic(flags) || Modifier.isFinal(flags))
            throw gap("管壳等级字段声明变化");
        pipeTier.setAccessible(true);
    }
    int expected(Object meta) throws IOException {
        if (meta == null || meta.getClass() != type) throw gap("现场精确类变化");
        int tier = (Integer) GregTechAbi.read(pipeTier, meta);
        if (tier < 0 || tier > 4) throw gap("管壳等级超出0..4：" + tier);
        return 2 * tier;
    }
    private static ForgeBlockContent.HostEncodingGap gap(String reason) {
        return new ForgeBlockContent.HostEncodingGap("GT化工厂容量：" + reason);
    }
}
