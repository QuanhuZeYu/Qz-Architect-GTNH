package club.heiqi.qz_architect.gtnh.client.appearance;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.LongFunction;
import java.util.function.Supplier;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.gtnh.forge.content.ForgeGregTechMachines;

/** 公共资源闭包；键由真实依赖决定，弱 Definition 模型与跨族值键缓存共用同一守卫。 */
@SideOnly(Side.CLIENT)
final class GregTechResourceModels<M> {
    private final Cache<ForgeGregTechMachines.Definition, M> models;
    GregTechResourceModels(Function<String, VanillaBlockAppearance.Unavailable> gap) {
        models = new Cache<>(new WeakHashMap<>(), gap);
    }
    /** M 不得反向持有 Definition 弱键；factory 只在本次调用使用。 */
    M get(ForgeGregTechMachines.Definition definition, LongFunction<M> factory) {
        GregTechMachineResources.Token token = GregTechMachineResources.token();
        return models.get(definition, token, () -> factory.apply(token.revision));
    }

    static <K, V> Cache<K, V> keyed(Function<String, VanillaBlockAppearance.Unavailable> gap) {
        return new Cache<>(new HashMap<>(), gap);
    }
    static <K, V> Cache<K, V> weakKeys(Function<String, VanillaBlockAppearance.Unavailable> gap) {
        return new Cache<>(new WeakHashMap<>(), gap);
    }
    static final class Cache<K, V> {
        private final Map<K, V> values;
        private final Function<String, VanillaBlockAppearance.Unavailable> gap;
        private GregTechMachineResources.Token token;
        Cache(Map<K, V> values, Function<String, VanillaBlockAppearance.Unavailable> gap) {
            this.values = values; this.gap = gap;
        }
        synchronized V get(K key, GregTechMachineResources.Token current, Supplier<V> factory) {
            current.requireCurrent(gap);
            if (token != current) { values.clear(); token = current; }
            V value = values.get(key);
            if (value == null) {
                value = factory.get();
                current.requireCurrent(gap);
                values.put(key, value);
            }
            current.requireCurrent(gap);
            return value;
        }
    }

    /** 六面在一次准备内按需解层；成功结果才留存，所有消费者共用前后版本验证。 */
    static IntFunction<List<GregTechMachineTextures.Layer>> faces(long revision,
        Function<String, VanillaBlockAppearance.Unavailable> gap,
        IntFunction<List<GregTechMachineTextures.Layer>> factory) {
        GregTechMachineResources.Token token = GregTechMachineResources.token();
        if (token.revision != revision) throw gap.apply("材质准备期间资源版本变化");
        return new Faces(token, gap, factory);
    }
    private static final class Faces implements IntFunction<List<GregTechMachineTextures.Layer>> {
        private final GregTechMachineResources.Token token;
        private final Function<String, VanillaBlockAppearance.Unavailable> gap;
        private final IntFunction<List<GregTechMachineTextures.Layer>> factory;
        private final List<List<GregTechMachineTextures.Layer>> faces = new java.util.ArrayList<>(java.util.Collections.nCopies(6, null));
        Faces(GregTechMachineResources.Token token, Function<String, VanillaBlockAppearance.Unavailable> gap,
            IntFunction<List<GregTechMachineTextures.Layer>> factory) {
            this.token = token; this.gap = gap; this.factory = factory;
        }
        public synchronized List<GregTechMachineTextures.Layer> apply(int side) {
            token.requireCurrent(gap);
            if (side < 0 || side > 5) throw gap.apply("材质面超出六侧");
            List<GregTechMachineTextures.Layer> value = faces.get(side);
            if (value == null) {
                value = factory.apply(side);
                token.requireCurrent(gap);
                faces.set(side, value);
            }
            token.requireCurrent(gap);
            return value;
        }
    }
}
