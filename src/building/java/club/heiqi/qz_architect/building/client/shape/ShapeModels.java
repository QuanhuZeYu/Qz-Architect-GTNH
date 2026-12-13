package club.heiqi.qz_architect.building.client.shape;

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.resources.IResourceManager;
import net.minecraft.util.ResourceLocation;

import club.heiqi.qz_architect.building.shape.ShapeBlocks;
import club.heiqi.qz_architect.building.shape.ShapeState;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance.Unavailable;

/** 只读取当前版本的形状到资源名映射。图集和预览均由宿主在资源重载后失效。 */
final class ShapeModels {
    static final ShapeModels EMPTY = new ShapeModels();

    private final Map<Integer, ShapeModel> models = new HashMap<>();
    private final Map<Integer, String> problems = new HashMap<>();
    private Throwable bindingFailure;

    private ShapeModels() {}

    static ShapeModels load(IResourceManager resources) {
        if (ShapeBlocks.block() == null) {
            return EMPTY;
        }
        ShapeModels snapshot = new ShapeModels();
        try {
            snapshot.bind(resources);
        } catch (ReflectiveOperationException | LinkageError failure) {
            snapshot.bindingFailure = failure;
        }
        return snapshot;
    }

    private void bind(IResourceManager resources) throws ReflectiveOperationException {
        Class<?> shape = Class.forName("gcewing.architecture.common.shape.Shape");
        Class<?> model = Class.forName("gcewing.architecture.common.shape.Model");
        Field id = shape.getField("id");
        Field kind = shape.getField("kind");
        Field name = model.getDeclaredField("modelName");
        name.setAccessible(true);
        Map<String, ShapeModel> loaded = new HashMap<>();
        for (Object entry : shape.getEnumConstants()) {
            int number = id.getInt(entry);
            Object type = kind.get(entry);
            // 60 是饰面板物品。窗和屋面由邻接与坡度生成，没有独立的静态模型。
            if (number == 60 || !model.isInstance(type)) {
                continue;
            }
            String path = (String) name.get(type);
            ResourceLocation location = new ResourceLocation("architecturecraft", "models/" + path);
            try {
                ShapeModel geometry = loaded.get(path);
                if (geometry == null) {
                    geometry = ShapeModel.read(resources, location);
                    loaded.put(path, geometry);
                }
                models.put(number, geometry);
            } catch (IOException invalid) {
                problems.put(number, "建筑模型缺失或损坏：" + location + "，" + invalid.getMessage());
            }
        }
    }

    AppearanceMesh compile(ShapeState state, int maximumFaces) {
        if (bindingFailure != null) {
            throw new Unavailable("无法读取建筑工艺形状表", bindingFailure);
        }
        ShapeModel model = models.get(state.shape);
        if (model == null) {
            throw new Unavailable(problems.getOrDefault(state.shape, "缺少建筑形状模型：" + state.shape));
        }
        return model.compile(state, maximumFaces);
    }
}
