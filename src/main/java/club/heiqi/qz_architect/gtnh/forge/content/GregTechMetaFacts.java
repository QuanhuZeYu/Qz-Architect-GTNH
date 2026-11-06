package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 原生MTE共同事实：注册身份与载体；各族只保留自己的字段与GUI差异。 */
final class GregTechMetaFacts {
    static final String COMMON = "gregtech.api.metatileentity.CommonMetaTileEntity",
        META = "gregtech.api.metatileentity.MetaTileEntity", BASE = "gregtech.api.metatileentity.BaseMetaTileEntity",
        TILE = "gregtech.api.interfaces.tileentity.IGregTechTileEntity",
        MTE = "gregtech.api.interfaces.metatileentity.IMetaTileEntity", GT = "gregtech.api.GregTechAPI";
    private GregTechMetaFacts() {}

    /** 固定注册代次：原型在GregTechAPI表中的唯一位置与命名目录。 */
    static final class Registry {
        final Field field; final Object[] table; final Object prototype; final Method name; final int id; final String canonical;
        private Registry(Field field, Object[] table, Object prototype, Method name, int id, String canonical) {
            this.field = field; this.table = table; this.prototype = prototype; this.name = name; this.id = id; this.canonical = canonical;
        }
        void published(String label) throws IOException {
            if (read(field, null) != table || table[id] != prototype) throw gap(label + "固定注册代次变化");
            if (!canonical.equals(call(name, prototype))) throw gap(label + "命名目录变化");
        }
    }
    static Registry registry(Object prototype, String nativeType, int nativeId, String canonical, String label)
        throws ReflectiveOperationException, IOException {
        Class<?> type = prototype.getClass();
        if (type != nativeClass(nativeType)) throw gap(label + "来源classSpace不符");
        Method name = method(type, "getMetaName", COMMON, String.class);
        Field registry = nativeClass(GT).getField("METATILEENTITIES");
        int flags = registry.getModifiers();
        Object registered = read(registry, null);
        if (!GT.equals(registry.getDeclaringClass().getName()) || !java.lang.reflect.Modifier.isPublic(flags)
            || !java.lang.reflect.Modifier.isStatic(flags) || !java.lang.reflect.Modifier.isFinal(flags)
            || registry.getType() != nativeClass("[Lgregtech.api.interfaces.metatileentity.IMetaTileEntity;")
            || !(registered instanceof Object[])) throw gap(label + "注册表声明变化");
        Object[] table = (Object[]) registered; int found = -1;
        for (int index = 0; index < table.length; index++) if (table[index] == prototype) {
            if (found >= 0) throw gap(label + "注册原型不唯一"); found = index;
        }
        if (found != nativeId || !canonical.equals(call(name, prototype))) throw gap(label + "不属于已核注册成品");
        return new Registry(registry, table, prototype, name, nativeId, canonical);
    }

    /** MTE↔BaseMetaTileEntity 双向引用与mID；现场存活只在所属边界执行。 */
    static final class Carrier {
        final Class<?> tileType, carrierType; final Method base, meta, id;
        private Carrier(Class<?> tileType, Class<?> carrierType, Method base, Method meta, Method id) {
            this.tileType = tileType; this.carrierType = carrierType; this.base = base; this.meta = meta; this.id = id;
        }
        Object tile(Object value) throws IOException { return call(base, value); }
        boolean identity(Object value, Object linked, int nativeId) throws IOException {
            return linked != null && linked.getClass() == carrierType && linked instanceof TileEntity
                && call(meta, linked) == value && ((Number) call(id, linked)).intValue() == nativeId;
        }
        /** 现场或原型载体：world为空只允许原型；本地存活、座标与metadata由同一处核对。 */
        void live(Object value, int nativeId, int metadata, boolean detached, String label) throws IOException {
            Object linked = call(base, value);
            if (!identity(value, linked, nativeId)) throw gap(label + "载体身份变化");
            TileEntity tile = (TileEntity) linked; World world = tile.getWorldObj();
            if (world == null) { if (!detached) throw gap(label + "现场缺少世界"); }
            else if (world.isRemote || tile.isInvalid() || world.getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile
                || world.getBlockMetadata(tile.xCoord, tile.yCoord, tile.zCoord) != metadata) throw gap(label + "现场或metadata变化");
        }
    }
    static Carrier carrier(Class<?> type) throws ReflectiveOperationException, IOException {
        Class<?> tile = nativeClass(TILE), carrier = nativeClass(BASE), mte = nativeClass(MTE);
        Method base = method(type, "getBaseMetaTileEntity", META, tile);
        Method meta = method(carrier, "getMetaTileEntity", BASE, mte);
        Method id = method(carrier, "getMetaTileID", BASE, int.class);
        return new Carrier(tile, carrier, base, meta, id);
    }
    static ForgeBlockContent.HostEncodingGap gap(String detail) { return new ForgeBlockContent.HostEncodingGap(detail); }
}
