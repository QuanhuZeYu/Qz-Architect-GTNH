package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent;

/** 冻结所属用途的命名配方事实；实时重绑校验由消费者按各自语义执行。 */
final class GregTechRecipeMapSnapshot {
    final Field nameField;
    final Map<?, ?> liveMaps;
    final Map<String, Object> fixedMap;

    GregTechRecipeMapSnapshot(Class<?> mapType, Field directory) throws ReflectiveOperationException, IOException {
        nameField = field(mapType, "unlocalizedName", mapType.getName(), String.class);
        Object raw = read(directory, null);
        if (!(raw instanceof Map)) throw gap("配方表命名目录不可用");
        liveMaps = (Map<?, ?>) raw;
        Map<String, Object> fixed = new HashMap<>();
        for (Map.Entry<?, ?> entry : liveMaps.entrySet()) {
            if (!(entry.getKey() instanceof String) || !mapType.isInstance(entry.getValue()))
                throw gap("配方表命名目录成员类型无效");
            String name = (String) entry.getKey();
            if (name.isEmpty() || !name.equals(read(nameField, entry.getValue())))
                throw gap("配方表名称与原对象不符");
            fixed.put(name, entry.getValue());
        }
        fixedMap = Collections.unmodifiableMap(fixed);
    }

    private static IOException gap(String message) { return new ForgeBlockContent.HostEncodingGap(message); }
}
