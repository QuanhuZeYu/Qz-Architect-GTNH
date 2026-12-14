package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.NBTTagCompound;

/** loadComplete 闭合的命名映射；数字仅作 Host 反向键，正式身份使用原生名与枚举名。 */
final class GregTechMachineNames {
    static final GregTechMachineNames EMPTY = new GregTechMachineNames(Collections.emptyMap(), Collections.emptyMap(), Collections.emptyMap(), Collections.emptySet(), Collections.emptyMap());
    private final Map<Integer, String> canonicalNames, runtimeNames;
    private final Map<Integer, String> semanticNames;
    private final Set<String> ambiguous;
    private final Map<Integer, String> problems;

    private GregTechMachineNames(Map<Integer, String> canonicalNames, Map<Integer, String> runtimeNames, Map<Integer, String> semanticNames,
        Set<String> ambiguous, Map<Integer, String> problems) {
        this.canonicalNames = Collections.unmodifiableMap(new HashMap<>(canonicalNames));
        this.runtimeNames = Collections.unmodifiableMap(new HashMap<>(runtimeNames));
        this.semanticNames = Collections.unmodifiableMap(new HashMap<>(semanticNames));
        this.ambiguous = Collections.unmodifiableSet(new HashSet<>(ambiguous));
        this.problems = Collections.unmodifiableMap(new HashMap<>(problems));
    }

    static GregTechMachineNames create(Object[] prototypes) throws ReflectiveOperationException {
        Map<Integer, String> canonical = new HashMap<>(), runtime = new HashMap<>();
        Set<String> originals = new HashSet<>(), duplicate = new HashSet<>();
        for (int id = 0; id < prototypes.length; id++) {
            Object prototype = prototypes[id];
            if (prototype == null) continue;
            // 叶类可能声明仅客户端可解析的贴图参数。只调用公共元机器接口，不枚举叶类方法表。
            String name = ((gregtech.api.interfaces.metatileentity.IMetaTileEntity) prototype).getMetaName();
            if (name == null || name.isEmpty()) continue;
            canonical.put(id, name);
            runtime.put(id, GregTechNativeMachineIdentity.runtimeCanonical(id, prototype, name));
            if (!originals.add(name)) duplicate.add(name);
        }
        EnumNames variants = duplicate.isEmpty() ? new EnumNames(null) : enumNames();
        Map<Integer, String> semantic = new HashMap<>(), problems = new HashMap<>();
        Map<String, Integer> owners = new HashMap<>();
        for (Map.Entry<Integer, String> entry : canonical.entrySet()) {
            int id = entry.getKey();
            String name = entry.getValue();
            if (duplicate.contains(name)) {
                String problem = variants.problem(id);
                if (problem != null) {
                    problems.put(id, problem + "：" + name);
                    continue;
                }
                name += "@" + variants.values.get(id);
                if (originals.contains(name)) {
                    problems.put(id, "GT枚举别名与原生机器名冲突：" + name);
                    continue;
                }
            }
            Integer previous = owners.putIfAbsent(name, id);
            if (previous != null) {
                // 别名碰撞的所有成员都缺少唯一身份，不能让遍历顺序决定胜者。
                String problem = "GT正式机器命名冲突：" + name;
                problems.put(previous, problem);
                problems.put(id, problem);
                semantic.remove(previous);
            } else semantic.put(id, name);
        }
        return new GregTechMachineNames(canonical, runtime, semantic, duplicate, problems);
    }

    private static final class EnumNames {
        final Map<Integer, String> values = new HashMap<>();
        final Set<Integer> ambiguous = new HashSet<>();
        final String unavailable;
        EnumNames(String unavailable) { this.unavailable = unavailable; }
        String problem(int id) {
            if (unavailable != null) return unavailable;
            if (ambiguous.contains(id)) return "GT重名原型的公开枚举名不唯一";
            return values.containsKey(id) ? null : "GT重名原型缺少公开枚举名";
        }
    }

    private static EnumNames enumNames() {
        try {
            Class<?> type = Class.forName("gregtech.api.enums.MetaTileEntityIDs");
            Object[] constants = type.getEnumConstants();
            if (constants == null) return new EnumNames("GT机器命名表缺少可读取的公开枚举常量");
            Field idField = type.getField("ID");
            if (idField.getType() != int.class) return new EnumNames("GT机器命名枚举的公开ID类型不是int");
            EnumNames result = new EnumNames(null);
            for (Object value : constants) {
                int id = idField.getInt(value);
                String name = ((Enum<?>) value).name().toLowerCase(Locale.ROOT);
                if (result.values.put(id, name) != null) result.ambiguous.add(id);
            }
            for (Integer id : result.ambiguous) result.values.remove(id);
            return result;
        } catch (ReflectiveOperationException | LinkageError unavailable) {
            // 枚举只是重名原型的扩展命名能力；原型迭代与其他内部异常继续由原路径报告。
            return new EnumNames("GT公开机器命名枚举ABI不可用：" + unavailable.getClass().getSimpleName());
        }
    }

    String canonical(int id) { return canonicalNames.get(id); }
    String semantic(int id) { return semanticNames.get(id); }
    boolean ambiguous(String name) { return ambiguous.contains(name); }

    /** 来源 canonical 和已准入 NBT 必须指向同一原型；旧重名正式文本不会经此入口自动升级。 */
    String resolve(String canonical, NBTTagCompound data) {
        return matches(canonical, data) ? semanticNames.get(data.getInteger("mID")) : null;
    }

    String sourceProblem(String canonical, NBTTagCompound data) {
        return matches(canonical, data) ? problems.get(data.getInteger("mID")) : null;
    }

    private boolean matches(String canonical, NBTTagCompound data) {
        return canonical != null && data != null && data.hasKey("mID", 3)
            && (canonical.equals(canonicalNames.get(data.getInteger("mID")))
                || canonical.equals(runtimeNames.get(data.getInteger("mID"))));
    }
}
