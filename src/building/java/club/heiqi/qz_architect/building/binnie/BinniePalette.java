package club.heiqi.qz_architect.building.binnie;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.block.Block;

import club.heiqi.qz_architect.platform.forge.content.ForgeBlockContent.HostEncodingGap;

/** 注册结束后固定双向表。木料与图样由注册接口给出，不能直接使用枚举序号或本地化名称。 */
final class BinniePalette {
    private static final String API = "binnie.extratrees.api.";
    private static final String FLOWER = "binnie.botany.genetics.EnumFlowerColor";
    private final Map<Integer, String> materials = new HashMap<>();
    private final Map<Integer, String> designs = new HashMap<>();
    private final Map<String, Integer> materialIds = new HashMap<>();
    private final Map<String, Integer> designIds = new HashMap<>();
    private final boolean oriented;
    private final boolean brick;

    BinniePalette(String identity, Block block) throws ReflectiveOperationException {
        oriented = BinnieSemantics.designed(identity);
        brick = BinnieSemantics.BRICK.equals(identity);
        if (!oriented || BinnieSemantics.PATTERN.equals(identity)) {
            colors(FLOWER, "flower.", 0);
        } else if (BinnieSemantics.GLASS.equals(identity)) {
            colors("binnie.extratrees.carpentry.GlassType$StandardColor", "glass.", 0);
            colors(FLOWER, "flower.", 128);
        }
        if (brick) {
            for (Object type : Class.forName("binnie.botany.ceramic.BlockCeramicBrick$TileType").getEnumConstants()) {
                Enum<?> tile = (Enum<?>) type;
                designs.put(tile.ordinal(), tile.name());
            }
        }
        if (oriented) {
            loadDesigns(block);
        }
        materials.forEach((id, name) -> materialIds.put(name, id));
        designs.forEach((id, name) -> designIds.put(name, id));
    }

    private void colors(String type, String prefix, int offset) throws ClassNotFoundException {
        for (Object value : Class.forName(type).getEnumConstants()) {
            Enum<?> color = (Enum<?>) value;
            materials.put(offset + color.ordinal(), prefix + color.name());
        }
    }

    private void loadDesigns(Block block) throws ReflectiveOperationException {
        Object manager = Class.forName(API + "CarpentryManager").getField("carpentryInterface").get(null);
        if (manager == null) throw new ReflectiveOperationException("缺少拼花注册表");
        Method design = manager.getClass().getMethod("getDesign", int.class);
        Method index = manager.getClass().getMethod("getDesignIndex", Class.forName(API + "IDesign"));
        for (int id = 0; id < 1024; id++) {
            Object entry = design.invoke(manager, id);
            if (entry instanceof Enum && (int) index.invoke(manager, entry) == id) {
                Enum<?> pattern = (Enum<?>) entry;
                if (pattern.getDeclaringClass().getName().equals("binnie.extratrees.carpentry.EnumDesign")) {
                    designs.put(id, pattern.name());
                }
            }
        }
        Object system = block.getClass().getMethod("getDesignSystem").invoke(block);
        Class<?> api = Class.forName(API + "IDesignSystem");
        Method lookup = api.getMethod("getMaterial", int.class);
        Method reverse = api.getMethod("getMaterialIndex", Class.forName(API + "IDesignMaterial"));
        for (int id = 0; id < 256; id++) {
            Object value = lookup.invoke(system, id);
            if (value == null || (int) reverse.invoke(system, value) != id) {
                materials.remove(id);
            } else if (value instanceof Enum) {
                Enum<?> wood = (Enum<?>) value;
                Class<?> type = wood.getDeclaringClass();
                if (type.getName().startsWith("binnie.extratrees.block.PlankType$")) {
                    materials.put(id, type.getSimpleName() + "." + wood.name());
                }
            }
        }
    }

    BinnieState decode(int raw) throws HostEncodingGap {
        boolean pair = oriented || brick;
        String primary = materials.get(raw & 255);
        String secondary = pair ? materials.get((raw >>> 8) & 255) : "";
        String pattern = pair ? designs.get((raw >>> 16) & 1023) : "";
        int face = oriented ? raw >>> 28 : 1;
        int turn = oriented ? (raw >>> 26) & 3 : 0;
        if (primary == null || secondary == null || pattern == null || face > 5) {
            throw new HostEncodingGap("未知的 Binnie 材质、纹样或方向：" + raw);
        }
        BinnieState state = new BinnieState(primary, secondary, pattern, face, turn);
        if (encode(state, false) != raw) throw new HostEncodingGap("Binnie 存在未知状态位：" + raw);
        return state;
    }

    int encode(BinnieState state, boolean product) throws HostEncodingGap {
        if (state == null) throw new HostEncodingGap("Binnie 纹样字段不完整或无法镜像");
        int raw = id(materialIds, state.primary);
        if (oriented || brick) {
            raw |= id(materialIds, state.secondary) << 8;
            raw |= id(designIds, state.pattern) << 16;
        }
        // 拆下成品恒为朝上且未旋转，安装时才写回实际方向。
        if (oriented) raw |= product ? 1 << 28 : (state.face << 28) | (state.turn << 26);
        return raw;
    }

    private static int id(Map<String, Integer> table, String name) throws HostEncodingGap {
        Integer id = table.get(name);
        if (id == null) throw new HostEncodingGap("缺少 Binnie 材质或纹样：" + name);
        return id;
    }
}
