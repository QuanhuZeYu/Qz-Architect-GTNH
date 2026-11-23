package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.ChunkCoordIntPair;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechDrillerProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 十二叶的来源与正常操作分别冻结；预检仅观察，不加工、不检查管柱或结构。 */
final class GregTechDrillerFacts {
    private static final String PREFIX = "gregtech.common.tileentities.machines.multi.";
    static final String BASE = PREFIX + "MTEDrillerBase";
    static final class Descriptor {
        final int id, maximum, minimumTier; final String type, owner, canonical, family;
        Descriptor(int id, String leaf, String parent, String name, String family, int maximum) { this(id, leaf, parent, name, family, maximum, -1); }
        Descriptor(int id, String leaf, String parent, String name, String family, int maximum, int minimumTier) {
            this.id = id; type = PREFIX + leaf; owner = PREFIX + parent; canonical = "multimachine." + name;
            this.family = family; this.maximum = maximum; this.minimumTier = minimumTier;
        }
        String rangeKey() { return "oil".equals(family) ? "chunkRangeConfig" : "chunkRadiusConfig"; }
        String rangeName() { return "oil".equals(family) ? "range" : "radius"; }
        SemanticValue defaults() { return GregTechDrillerProfile.values(family, true, maximum, false, true); }
    }
    private static final Descriptor[] TYPES = {
        new Descriptor(1157, "MTEOilDrill1", "MTEOilDrillBase", "oildrill1", "oil", 1),
        new Descriptor(141, "MTEOilDrill2", "MTEOilDrillBase", "oildrill2", "oil", 2),
        new Descriptor(142, "MTEOilDrill3", "MTEOilDrillBase", "oildrill3", "oil", 4),
        new Descriptor(149, "MTEOilDrill4", "MTEOilDrillBase", "oildrill4", "oil", 8),
        new Descriptor(148, "MTEOilDrillInfiniteLegacy", "MTEOilDrillBase", "oildrillinfinite", "oil", 8),
        new Descriptor(15567, "MTEOilDrillInfinite", "MTEOilDrillBase", "oildrillinfinite", "oil", 8, 9),
        new Descriptor(1158, "MTEOreDrillingPlant1", "MTEOreDrillingPlantBase", "oredrill1", "ore", 3),
        new Descriptor(1177, "MTEOreDrillingPlant2", "MTEOreDrillingPlantBase", "oredrill2", "ore", 4),
        new Descriptor(1178, "MTEOreDrillingPlant3", "MTEOreDrillingPlantBase", "oredrill3", "ore", 6),
        new Descriptor(1179, "MTEOreDrillingPlant4", "MTEOreDrillingPlantBase", "oredrill4", "ore", 9),
        new Descriptor(143, "MTEConcreteBackfiller1", "MTEConcreteBackfillerBase", "concretebackfiller1", "backfill", 0),
        new Descriptor(144, "MTEConcreteBackfiller2", "MTEConcreteBackfillerBase", "concretebackfiller3", "backfill", 0)
    };
    private GregTechDrillerFacts() {}
    static Descriptor descriptor(Object prototype) {
        if (prototype != null) for (Descriptor type : TYPES) if (type.type.equals(prototype.getClass().getName())) return type;
        return null;
    }
    static ForgeBlockContent.HostEncodingGap gap(String message) { return new ForgeBlockContent.HostEncodingGap("GT钻井配置：" + message); }
    static final class SourceFacts {
        final Descriptor descriptor; final Class<?> type;
        final GregTechMetaFacts.Registry registry; final GregTechMetaFacts.Carrier carrier;
        final Method save, slots, loading, range, show, extra, minimumTier, pipes, batch, parallel;
        SourceFacts(Object prototype) throws ReflectiveOperationException, IOException {
            descriptor = descriptor(prototype);
            if (descriptor == null) throw gap("未声明的精确叶");
            type = prototype.getClass();
            if (!descriptor.owner.equals(type.getSuperclass().getName()) || !BASE.equals(type.getSuperclass().getSuperclass().getName())) throw gap("精确父链变化");
            registry = GregTechMetaFacts.registry(prototype, descriptor.type, descriptor.id, descriptor.canonical, "钻井配置");
            carrier = GregTechMetaFacts.carrier(type);
            save = method(type, "saveNBTData", descriptor.owner, void.class, NBTTagCompound.class);
            method(type, "loadNBTData", descriptor.owner, void.class, NBTTagCompound.class);
            slots = GregTechInventoryAbi.size(type, GregTechMetaFacts.COMMON);
            loading = method(type, "isChunkLoadingEnabled", BASE, boolean.class);
            boolean backfill = "backfill".equals(descriptor.family);
            range = backfill ? null : method(type, "oil".equals(descriptor.family) ? "getChunkRangeConfig" : "getChunkRadiusConfig", descriptor.owner, int.class);
            show = backfill ? null : method(type, "isShowWorkArea", descriptor.owner, boolean.class);
            extra = "oil".equals(descriptor.family) ? null : method(type, backfill ? "isLiquidEnabled" : "isReplaceWithCobblestone", descriptor.owner, boolean.class);
            if (!backfill && !Integer.valueOf(descriptor.maximum).equals(call(protectedRead(type, "oil".equals(descriptor.family) ? "getRangeInChunks" : "getRadiusInChunks", descriptor.type), prototype))) throw gap("原型范围最大值变化");
            boolean infinite = descriptor.minimumTier >= 0;
            minimumTier = infinite ? protectedRead(type, "getMinTier", descriptor.type) : null;
            pipes = infinite ? protectedRead(type, "requiresMiningPipes", descriptor.type, boolean.class) : null;
            batch = infinite ? method(type, "supportsBatchMode", descriptor.type, boolean.class) : null;
            parallel = infinite ? method(type, "getMaxParallelRecipes", "gregtech.api.metatileentity.implementations.MTEMultiBlockBase", int.class) : null;
            // getParallelCount是实际抽油量倍率；不作为机器maxParallel，也不在只读配置中执行。
            if (!descriptor.defaults().equals(configuration(prototype))) throw gap("原型配置缺省变化");
        }
        void require(ForgeGregTechMachines.Definition definition, Object meta) throws IOException {
            registry.published("钻井配置");
            if (definition == null || definition.prototype() != registry.prototype || definition.id != registry.id) throw gap("固定Definition身份变化");
            Object actual = meta == null ? registry.prototype : meta;
            shape(actual);
            if (!registry.canonical.equals(call(registry.name, actual))) throw gap("运行canonical变化");
            carrier.present(actual, registry.id, definition.baseType, true, "钻井配置");
        }
        void shape(Object meta) throws IOException {
            if (meta == null || meta.getClass() != type || !Integer.valueOf(2).equals(call(slots, meta))) throw gap("精确运行类或两槽布局变化");
            if (minimumTier != null && (!Integer.valueOf(descriptor.minimumTier).equals(call(minimumTier, meta))
                || !Boolean.FALSE.equals(call(pipes, meta)) || !Boolean.TRUE.equals(call(batch, meta))
                || !Integer.valueOf(1).equals(call(parallel, meta)))) throw gap("无限油钻最低电压、免采矿管、批量或共同并行合同变化");
        }
        SemanticValue checked(SemanticValue value) throws IOException {
            String problem = GregTechDrillerProfile.INSTANCE.validate(value);
            if (!problem.isEmpty()) throw gap(problem);
            if (!descriptor.family.equals(GregTechDrillerProfile.family(value))) throw gap("配置族与固定型号不符");
            if (range != null) {
                long number = SemanticFields.get(local(value), descriptor.rangeName()).bits();
                if (number < 1 || number > descriptor.maximum) throw gap("范围超出本型号正常UI域1.." + descriptor.maximum + "，历史超界来源尚无配置能力");
            }
            return value;
        }
        SemanticValue local(SemanticValue value) { return SemanticFields.get(value, descriptor.family); }
        int range(SemanticValue value) { return range == null ? 0 : (int) SemanticFields.get(local(value), descriptor.rangeName()).bits(); }
        SemanticValue source(NBTTagCompound raw) throws IOException {
            boolean loading = numericBoolean(raw, "chunkLoadingEnabled", true);
            boolean show = this.show != null && numericBoolean(raw, "showWorkArea", false);
            boolean extra = this.extra == null || numericBoolean(raw, "backfill".equals(descriptor.family) ? "liquidenabled" : "replaceWithCobblestone", true);
            int range = descriptor.maximum;
            if (this.range != null && raw.hasKey(descriptor.rangeKey())) {
                // 原生load接受全部数值类型：先getInteger窄化，再核UI域，不以原始long宽度误拒合法来源。
                if (!raw.hasKey(descriptor.rangeKey(), 99)) throw gap("范围来源不是原生数值类型");
                range = raw.getInteger(descriptor.rangeKey());
            }
            return checked(GregTechDrillerProfile.values(descriptor.family, loading, range, show, extra));
        }
        SemanticValue configuration(Object meta) throws IOException {
            shape(meta);
            SemanticValue value = checked(GregTechDrillerProfile.values(descriptor.family, (Boolean) call(loading, meta),
                range == null ? 0 : (Integer) call(range, meta), show != null && (Boolean) call(show, meta), extra == null || (Boolean) call(extra, meta)));
            NBTTagCompound raw = new NBTTagCompound(); call(save, meta, raw);
            if (!value.equals(source(raw))) throw gap("公开getter与原生保存不符");
            return value;
        }
    }
    static final class OperationFacts {
        final SourceFacts source;
        final Method loading, range, adjust, show, extra, sync, active, activeChunk, x, z;
        OperationFacts(SourceFacts source) throws ReflectiveOperationException, IOException {
            this.source = source; Class<?> type = source.type; Descriptor d = source.descriptor;
            loading = method(type, "setChunkLoadingEnabled", BASE, void.class, boolean.class);
            active = method(source.carrier.carrierType, "isActive", GregTechMetaFacts.BASE, boolean.class);
            activeChunk = method(type, "getActiveChunk", BASE, ChunkCoordIntPair.class);
            boolean backfill = "backfill".equals(d.family), oil = "oil".equals(d.family);
            range = backfill ? null : method(type, oil ? "setChunkRangeConfig" : "setChunkRadiusConfig", d.owner, void.class, int.class);
            adjust = backfill ? null : method(type, oil ? "adjustChunkRange" : "adjustChunkRadius", d.owner, void.class, boolean.class);
            show = backfill ? null : method(type, "setShowWorkArea", d.owner, void.class, boolean.class);
            sync = backfill ? null : method(type, "syncWorkAreaData", d.owner, void.class);
            extra = oil ? null : method(type, backfill ? "setLiquidEnabled" : "setReplaceWithCobblestone", d.owner, void.class, boolean.class);
            x = "ore".equals(d.family) ? protectedRead(type, "getXDrill", BASE) : null;
            z = x == null ? null : protectedRead(type, "getZDrill", BASE);
        }
        void initializeInstalled(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue wanted) throws IOException {
            source.checked(wanted); source.require(definition, meta);
            TileEntity tile = source.carrier.live(meta, source.registry.id, definition.baseType, false, "钻井新装初值");
            // 这里只验证安装候选没有活动工作区；新装角色由上层持有，不以这些值推断新旧。
            if ((Boolean) call(active, tile) || call(activeChunk, meta) != null) throw gap("新装候选已有活动工作区");
            if (range != null) {
                int target = source.range(wanted);
                if (!Integer.valueOf(target).equals(call(source.range, meta))) call(range, meta, target);
                if (!Integer.valueOf(target).equals(call(source.range, meta))) throw gap("新装范围初值回证不符");
            }
        }
        void preflight(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue wanted) throws IOException {
            source.checked(wanted);
            if (meta == null) return;
            source.require(definition, meta);
            TileEntity tile = source.carrier.live(meta, source.registry.id, definition.baseType, true, "钻井正常配置");
            SemanticValue current = source.configuration(meta);
            // GUI允许运行时切换show，其余配置只允许inactive；同值保留不触发正常setter。
            SemanticValue a = SemanticFields.without(source.local(current), "show"), b = SemanticFields.without(source.local(wanted), "show");
            boolean gated = SemanticFields.flag(current, "chunk_loading") != SemanticFields.flag(wanted, "chunk_loading") || !a.equals(b);
            if (gated && (Boolean) call(active, tile)) throw gap("原生GUI要求钻井停机后调整配置");
            if (tile.getWorldObj() != null && x != null && source.range(current) != source.range(wanted)) {
                if (!Integer.valueOf(tile.xCoord).equals(call(x, meta)) || !Integer.valueOf(tile.zCoord).equals(call(z, meta)))
                    throw gap("矿钻现场坐标缓存尚未由正常生命周期建立，不能重建工作区");
                // loading=false不表示没有旧票据；adjust也只在loading=true时释放旧chunk。
                removal(meta);
            }
        }
        void removal(Object meta) throws IOException {
            if (!(Boolean) call(source.loading, meta) && call(activeChunk, meta) != null)
                throw gap("区块加载已关闭但仍保留activeChunk，原生移除不能保证释放旧票据");
        }
        void apply(ForgeGregTechMachines.Definition definition, Object meta, SemanticValue wanted) throws IOException {
            preflight(definition, meta, wanted);
            SemanticValue current = source.configuration(meta);
            TileEntity tile = (TileEntity) source.carrier.tile(meta);
            if (range != null && source.range(current) != source.range(wanted)) {
                if (tile.getWorldObj() == null) call(range, meta, source.range(wanted));
                else {
                    // 有界单步沿正常GUI回调失效旧缓存；不写私字段，也不迁移来源坐标。
                    int target = source.range(wanted), before = source.range(current);
                    boolean increase = target > before;
                    for (int step = 0; step < Math.abs(target - before); step++) {
                        int expected = before + (increase ? step + 1 : -step - 1);
                        call(adjust, meta, increase);
                        if (!Integer.valueOf(expected).equals(call(source.range, meta))) throw gap("正常范围调整回证不符");
                    }
                }
            }
            if (extra != null) {
                String key = "backfill".equals(source.descriptor.family) ? "liquid" : "replace";
                boolean target = SemanticFields.flag(source.local(wanted), key);
                if (target != (Boolean) call(source.extra, meta)) call(extra, meta, target);
            }
            boolean targetLoading = SemanticFields.flag(wanted, "chunk_loading");
            // 范围回调先使用原loading释放/申请旧现场，最后再沿正常开关入口改配置。
            if (targetLoading != (Boolean) call(source.loading, meta)) call(loading, meta, targetLoading);
            if (show != null) {
                // 安装load仅赋show字段，仍须正常setter登记WorkAreaProvider；不直连原生renderer。
                call(show, meta, SemanticFields.flag(source.local(wanted), "show"));
                if (tile.getWorldObj() != null) call(sync, meta);
            }
            if (!wanted.equals(source.configuration(meta))) throw gap("正常配置回证不符");
        }
    }
    static boolean numericBoolean(NBTTagCompound raw, String key, boolean fallback) throws IOException {
        if (!raw.hasKey(key)) return fallback;
        if (!raw.hasKey(key, 99)) throw gap(key + "不是原生数值类型");
        return raw.getBoolean(key);
    }
    private static Method protectedRead(Class<?> type, String name, String owner) throws ReflectiveOperationException, IOException { return protectedRead(type, name, owner, int.class); }
    private static Method protectedRead(Class<?> type, String name, String owner, Class<?> result) throws ReflectiveOperationException, IOException {
        Class<?> declaring = type;
        Method found = null;
        while (declaring != null) {
            try { found = declaring.getDeclaredMethod(name); break; }
            catch (NoSuchMethodException absent) { declaring = declaring.getSuperclass(); }
        }
        if (found == null || !owner.equals(found.getDeclaringClass().getName())) throw gap("只读方法最近owner变化：" + name);
        if (found.getReturnType() != result || !Modifier.isProtected(found.getModifiers()) || Modifier.isStatic(found.getModifiers())) throw gap("只读方法形状变化：" + name);
        // 仅调用已核的protected只读getter；没有私字段写入或非公开生命周期操作。
        found.setAccessible(true); return found;
    }
}
