package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 只写中心本机正式配置。原生 load、配对列表与统计生命周期由 GT 自己维护。 */
final class GregTechDroneLocalConfiguration {
    private static final String CENTRE = GregTechDroneBinding.CENTRE;
    private final Field groups, connectionGroups, production, render;
    private final Method connections, getKey, setKey, getSort, setSort, getActiveGroup, setActiveGroup,
        getUpdate, setUpdate, getRecord, setRecord, issueUpdate;
    private final Class<?> productionType;
    private final Map<String, Object> sortModes;

    GregTechDroneLocalConfiguration(Class<?> type) throws ReflectiveOperationException, IOException {
        ClassLoader loader = type.getClassLoader();
        Class<?> sortType = nativeClass("gregtech.common.gui.modularui.multiblock.dronecentre.DroneCentreGuiUtil$SortMode", loader);
        productionType = nativeClass("gregtech.common.tileentities.machines.multi.drone.production.ProductionRecord", loader);
        groups = field(type, "group", CENTRE, List.class);
        connectionGroups = privateField(type, "connectionGroups", HashMap.class, true);
        production = field(type, "productionDataRecorder", CENTRE, productionType);
        render = privateField(type, "useRender", boolean.class, false);
        Method update = type.getDeclaredMethod("issueTileUpdate");
        if (!Modifier.isPrivate(update.getModifiers()) || Modifier.isStatic(update.getModifiers()) || update.getReturnType() != void.class)
            throw gap("GT中心原生渲染同步ABI变化");
        update.setAccessible(true);
        issueUpdate = update;
        connections = method(type, "getConnectionList", CENTRE, List.class);
        getKey = method(type, "getKey", CENTRE, String.class);
        setKey = method(type, "setKey", CENTRE, void.class, String.class);
        getSort = method(type, "getSortMode", CENTRE, sortType);
        setSort = method(type, "setSortMode", CENTRE, void.class, sortType);
        getActiveGroup = method(type, "getActiveGroup", CENTRE, int.class);
        setActiveGroup = method(type, "setActiveGroup", CENTRE, void.class, int.class);
        getUpdate = method(type, "shouldUpdate", CENTRE, boolean.class);
        setUpdate = method(type, "setUpdate", CENTRE, void.class, boolean.class);
        getRecord = method(productionType, "isActive", productionType.getName(), boolean.class);
        setRecord = method(productionType, "setActive", productionType.getName(), void.class, boolean.class);
        Map<String, Object> modes = new HashMap<>();
        for (Object constant : sortType.getEnumConstants())
            modes.put(((Enum<?>) constant).name().toLowerCase(Locale.ROOT), constant);
        if (!modes.keySet().equals(new java.util.HashSet<>(java.util.Arrays.asList("name", "distance", "status"))))
            throw gap("GT中心排序枚举变化");
        sortModes = Collections.unmodifiableMap(modes);
    }

    void preflight(Object meta, SemanticValue target) throws IOException {
        List<String> names = groupNames(meta);
        List<?> linked = connectionList(meta);
        // GT 删除组时会重写运行列表与持久化掩码。缩组仅接收两者均为空的现场。
        if (SemanticFields.get(target, "groups").list().size() < names.size()
            && (!linked.isEmpty() || !((Map<?, ?>) read(connectionGroups, meta)).isEmpty()))
            throw gap("GT中心原生配对或组掩码尚在使用，不能缩减组数");
        recorder(meta);
    }

    void apply(Object meta, SemanticValue target) throws IOException {
        List<String> names = groupNames(meta);
        List<String> desired = new ArrayList<>();
        for (SemanticValue name : SemanticFields.get(target, "groups").list()) desired.add(name.text());
        Object recorder = recorder(meta);
        List<?> linked = connectionList(meta);
        // 保持原列表及记录器实例。正式组名仅按既有下标修改，不调用会挪动原生配对的 deleteGroup。
        if (!names.equals(desired)) {
            names.clear();
            names.addAll(desired);
        }
        update(setKey, meta, call(getKey, meta), SemanticFields.text(target, "key"));
        update(setSort, meta, call(getSort, meta), sortModes.get(SemanticFields.text(target, "sort")));
        update(setActiveGroup, meta, call(getActiveGroup, meta), SemanticFields.integer(target, "active_group", -1));
        update(setUpdate, meta, call(getUpdate, meta), SemanticFields.flag(target, "auto_update"));
        update(setRecord, recorder, call(getRecord, recorder), SemanticFields.flag(target, "record_enabled"));
        boolean desiredRender = SemanticFields.flag(target, "render");
        if (!Boolean.valueOf(desiredRender).equals(read(render, meta))) {
            try { render.setBoolean(meta, desiredRender); }
            catch (IllegalAccessException unavailable) { throw new IOException("GT中心正式渲染标志不可写", unavailable); }
            call(issueUpdate, meta);
        }
        if (connectionList(meta) != linked || recorder(meta) != recorder)
            throw gap("GT中心原生配对列表或统计记录器被替换");
    }

    SemanticValue observe(Object meta, SemanticValue standard) throws IOException {
        List<SemanticValue> names = new ArrayList<>();
        for (String name : groupNames(meta)) names.add(SemanticValue.text(name));
        Object sort = call(getSort, meta);
        String mode = sort instanceof Enum ? ((Enum<?>) sort).name().toLowerCase(Locale.ROOT) : null;
        Object key = call(getKey, meta);
        if (key == null || mode == null || sortModes.get(mode) != sort) throw gap("GT中心现场正式 key 或排序无效");
        return SemanticValue.properties(SemanticValue.property("standard", standard),
            SemanticValue.property("key", SemanticValue.text((String) key)),
            SemanticValue.property("render", SemanticValue.bool((Boolean) read(render, meta))),
            SemanticValue.property("sort", SemanticValue.text(mode)), SemanticValue.property("groups", SemanticValue.list(names)),
            SemanticValue.property("active_group", SemanticValue.intValue((Integer) call(getActiveGroup, meta))),
            SemanticValue.property("auto_update", SemanticValue.bool((Boolean) call(getUpdate, meta))),
            SemanticValue.property("record_enabled", SemanticValue.bool((Boolean) call(getRecord, recorder(meta)))));
    }

    @SuppressWarnings("unchecked")
    private List<String> groupNames(Object meta) throws IOException {
        Object value = read(groups, meta);
        if (value == null || value.getClass() != ArrayList.class) throw gap("GT中心现场组名列表类型变化");
        List<?> names = (List<?>) value;
        if (names.isEmpty() || names.size() > 64) throw gap("GT中心现场组数需要1..64");
        for (Object name : names)
            if (!(name instanceof String) || ((String) name).isEmpty()) throw gap("GT中心现场组名需要非空文本");
        return (List<String>) names;
    }

    private List<?> connectionList(Object meta) throws IOException {
        Object value = call(connections, meta);
        if (!(value instanceof List)) throw gap("GT中心现场缺少原生配对列表");
        return (List<?>) value;
    }

    private Object recorder(Object meta) throws IOException {
        Object value = read(production, meta);
        if (value == null || value.getClass() != productionType) throw gap("GT中心现场统计记录器类型变化");
        return value;
    }

    private static Field privateField(Class<?> owner, String name, Class<?> type, boolean immutable)
        throws ReflectiveOperationException, IOException {
        Field field = owner.getDeclaredField(name);
        int modifiers = field.getModifiers();
        if (!Modifier.isPrivate(modifiers) || Modifier.isStatic(modifiers) || Modifier.isFinal(modifiers) != immutable || field.getType() != type)
            throw gap("GT中心字段声明变化：" + name);
        field.setAccessible(true);
        return field;
    }

    private static void update(Method setter, Object owner, Object previous, Object desired) throws IOException {
        if (!java.util.Objects.equals(previous, desired)) call(setter, owner, desired);
    }

    private static ForgeBlockContent.HostEncodingGap gap(String reason) { return new ForgeBlockContent.HostEncodingGap(reason); }
}
