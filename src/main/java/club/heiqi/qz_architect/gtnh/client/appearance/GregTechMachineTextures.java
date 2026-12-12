package club.heiqi.qz_architect.gtnh.client.appearance;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Function;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.IIcon;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IIconContainer;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.client.appearance.VanillaGhostGeometry;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechAlignmentProfile;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechMetaState;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechActiveCasingSemantics;
import club.heiqi.qz_architect.gtnh.forge.content.GregTechActiveCasingContent;

/** MIT；把265的确切纹理数据类解为不可变面层，不调用任何ITexture绘制回调。 */
@SideOnly(Side.CLIENT)
final class GregTechMachineTextures {
    private static final String ROOT = "gregtech.common.render.";
    // 仅复用确切实现类上已成功打开的固定字段。图标、染色与子纹理仍从本次实例读取。
    private static final ClassValue<Map<String, Field>> FIELDS = new ClassValue<Map<String, Field>>() {
        @Override
        protected Map<String, Field> computeValue(Class<?> type) {
            return new ConcurrentHashMap<>();
        }
    };
    private GregTechMachineTextures() {}

    static List<Layer> layers(Object[] textures, int side) { return layers(textures, side, null); }

    /** 只有明确正式pose的调用者可以解释useExtFacing；旧入口继续拒绝缺上下文纹理。 */
    static List<Layer> layers(Object[] textures, int side, Pose pose) {
        if (side < 0 || side > 5) throw gap("材质面超出六侧");
        if (textures == null) throw gap("mTextures所选行为空");
        List<Layer> result = new ArrayList<>();
        Map<Object, Boolean> visiting = new IdentityHashMap<>();
        for (Object texture : textures) append(texture, side, result, visiting, pose);
        return Collections.unmodifiableList(result);
    }

    private static void append(Object texture, int side, List<Layer> output, Map<Object, Boolean> visiting, Pose pose) {
        if (texture == null) return;
        if (visiting.put(texture, Boolean.TRUE) != null) throw gap("纹理层引用形成循环");
        try {
            String type = texture.getClass().getName();
            if (type.equals(ROOT + "GTMultiTextureRender")) {
                for (Object child : array(texture, "mTextures")) append(child, side, output, visiting, pose);
            } else if (type.equals(ROOT + "GTSidedTextureRender")) {
                Object[] faces = array(texture, "mTextures");
                if (faces.length != 6) throw gap("GTSidedTextureRender缺少六侧材质");
                // 原生Sided先检查全部子材质有效性；外层mRGBa已写入各子材质，不再二次调制。
                // valid 在 finally 中退出当前路径；兄弟面可以共用同一张空路径表。
                Map<Object, Boolean> checking = new IdentityHashMap<>();
                for (Object face : faces) {
                    if (!valid(face, checking)) return;
                }
                append(faces[side], side, output, visiting, pose);
            } else if (type.equals(ROOT + "GTRenderedTexture")) {
                rendered(texture, side, output, pose);
            } else if (type.equals(ROOT + "GTCopiedBlockTextureRender")) {
                copied(texture, side, output);
            } else if (type.equals(ROOT + "GTCopiedCTMBlockTexture")) {
                if (field(texture, "mBlock") == null) return;
                throw gap("GTCopiedCTMBlockTexture需要邻接方块与覆盖metadata上下文，当前自有backend尚未表达");
            } else {
                throw gap("未知ITexture确切实现：" + type);
            }
        } finally { visiting.remove(texture); }
    }

    private static boolean valid(Object texture, Map<Object, Boolean> visiting) {
        if (texture == null) throw gap("GTSidedTextureRender子材质为空");
        if (visiting.put(texture, Boolean.TRUE) != null) throw gap("材质有效性引用形成循环");
        try {
            String type = texture.getClass().getName();
            if (type.equals(ROOT + "GTMultiTextureRender")) return true;
            if (type.equals(ROOT + "GTRenderedTexture")) return field(texture, "mIconContainer") != null;
            if (type.equals(ROOT + "GTCopiedBlockTextureRender") || type.equals(ROOT + "GTCopiedCTMBlockTexture"))
                return field(texture, "mBlock") != null;
            if (type.equals(ROOT + "GTSidedTextureRender")) {
                Object[] children = array(texture, "mTextures");
                if (children.length != 6) throw gap("GTSidedTextureRender缺少六侧材质");
                for (Object child : children) if (!valid(child, visiting)) return false;
                return true;
            }
            throw gap("未知材质有效性声明：" + type);
        } finally { visiting.remove(texture); }
    }

    private static void rendered(Object texture, int side, List<Layer> output, Pose pose) {
        Object rawContainer = field(texture, "mIconContainer");
        if (rawContainer == null) return; // 265的isValidTexture在此返回false。
        if (!(rawContainer instanceof IIconContainer)) throw gap("GTRenderedTexture图标容器ABI无效");
        IIconContainer container = (IIconContainer) rawContainer;
        Object rgba = field(texture, "mRGBa");
        if (!(rgba instanceof short[]) || ((short[]) rgba).length != 4) throw gap("GTRenderedTexture.mRGBa不是四通道");
        int rgb = rgb((short[]) rgba);
        rendered(container, side, output, rgb, Boolean.TRUE.equals(field(texture, "glow")), Boolean.TRUE.equals(field(texture, "useExtFacing")), pose);
    }

    /** GT材质仅以RGB调制基底；alpha继续由图集提供。 */
    static int rgb(short[] rgba) {
        if (rgba == null || rgba.length != 4) throw gap("图标颜色不是四通道");
        return (rgba[0] & 255) << 16 | (rgba[1] & 255) << 8 | rgba[2] & 255;
    }

    /** 普通图标共用原Rendered资料解释，不构造纹理或把世界面强行转成extFacing。 */
    static List<Layer> iconLayers(IIconContainer container, int side, int rgb, boolean emissive) {
        if (container == null || side < 0 || side > 5) throw gap("普通图标缺少容器或合法六侧");
        List<Layer> layers = new ArrayList<>();
        rendered(container, side, layers, rgb, emissive, false, null);
        return Collections.unmodifiableList(layers);
    }

    /** 原Downlink两种active层均为白色、非glow、extFacing；仅读原容器数据，不构造ITexture或调用材质工厂。 */
    static List<Layer> extendedIcon(IIconContainer container, int side, Pose pose) {
        if (container == null || pose == null || side < 0 || side > 5) throw gap("扩展口层缺少图标、六侧或正式pose");
        List<Layer> layers = new ArrayList<>();
        rendered(container, side, layers, 0xFFFFFF, false, true, pose);
        return Collections.unmodifiableList(layers);
    }

    private static void rendered(IIconContainer container, int side, List<Layer> output, int rgb, boolean emissive, boolean extended, Pose pose) {
        IIcon base = container.getIcon(), overlay = container.getOverlayIcon();
        // 可选资源用INVISIBLE_ICON声明不存在；不可见层无需生成面。
        if (base == Textures.InvisibleIcon.INVISIBLE_ICON && (overlay == null || overlay == Textures.InvisibleIcon.INVISIBLE_ICON)) return;
        if (emissive && !GregTechMachineResources.glowEnabled()) return;
        if (extended && pose == null) throw gap("GTRenderedTexture.useExtFacing需要明确正式pose上下文");
        Uv uv = extended ? pose.uv(side) : null;
        if (!TextureMap.locationBlocksTexture.equals(container.getTextureFile()))
            throw gap("IIconContainer使用方块图集以外的纹理：" + container.getTextureFile());
        if (container.getIconPasses() != 1 || container.getRenderIconPass() != 0
            || !container.canRenderInPass(0) || container.canRenderInPass(1))
            throw gap("IIconContainer要求多pass或透明pass：" + container.getClass().getName());
        // 265 setupColor只消费RGB，alpha来自图集；容器overlay固定白色，两层共享同一extFacing四角映射。
        add(output, base, side == 0, rgb, emissive, "GTRenderedTexture基底", uv);
        if (overlay != null) add(output, overlay, side == 0, 0xFFFFFF, emissive, "GTRenderedTexture白色overlay", uv);
    }

    private static void copied(Object texture, int side, List<Layer> output) {
        Object rawBlock = field(texture, "mBlock");
        if (rawBlock == null) return;
        if (!(rawBlock instanceof Block)) throw gap("GTCopiedBlockTextureRender.mBlock ABI无效");
        Block block = (Block) rawBlock;
        int sourceSide = ((Number) field(texture, "mSide")).intValue();
        int metadata = ((Number) field(texture, "mMeta")).intValue();
        if (sourceSide < 0 || sourceSide > 6) throw gap("复制材质面索引无效：" + sourceSide);
        if (!block.canRenderInPass(0) || block.canRenderInPass(1))
            throw gap("复制方块材质要求多pass或透明pass：" + Block.blockRegistry.getNameForObject(block));
        int iconSide = sourceSide == 6 ? side : sourceSide;
        String identity = (String) Block.blockRegistry.getNameForObject(block);
        boolean casing1 = GregTechActiveCasingSemantics.CASING.equals(identity)
            || GregTechActiveCasingContent.expectedClass(GregTechActiveCasingSemantics.CASING).equals(block.getClass().getName());
        if (casing1 && (!GregTechActiveCasingSemantics.CASING.equals(identity)
            || !GregTechActiveCasingContent.expectedClass(identity).equals(block.getClass().getName()))) throw gap("Casings1复制背景的精确原生身份不符");
        // 265复制材质忽略构造参数aRGBa并固定白色，无Rendered底面补偿；Casings1不调用原块getIcon。
        add(output, casing1 ? casing1Icon(metadata, iconSide) : block.getIcon(iconSide, metadata),
            side == 0 && GregTechMachineResources.fixedBottom(), 0xFFFFFF, "GTCopiedBlockTextureRender");
    }

    /** 仅Casings1复制背景的静态getIcon规格；standalone的染色、姿态和活跃层归原独立owner。 */
    private static IIcon casing1Icon(int metadata, int side) {
        if (metadata < 0 || metadata > 15 || side < 0 || side > 5) throw gap("Casings1背景metadata或六面超界");
        IIconContainer container;
        if (metadata < 10) {
            IIconContainer[] table = side == 0 ? Textures.BlockIcons.MACHINECASINGS_BOTTOM
                : side == 1 ? Textures.BlockIcons.MACHINECASINGS_TOP : Textures.BlockIcons.MACHINECASINGS_SIDE;
            if (table == null || metadata >= table.length) throw gap("Casings1等级背景图标表缺失");
            container = table[metadata];
        } else {
            switch (metadata) {
                case 10: container = Textures.BlockIcons.MACHINE_BRONZEPLATEDBRICKS; break;
                case 11: container = Textures.BlockIcons.MACHINE_HEATPROOFCASING; break;
                case 12: container = Textures.BlockIcons.MACHINE_DIM_TRANS_CASING; break;
                case 13: container = Textures.BlockIcons.MACHINE_DIM_INJECTOR; break;
                case 14: container = Textures.BlockIcons.MACHINE_DIM_BRIDGE; break;
                case 15: container = Textures.BlockIcons.MACHINE_COIL_SUPERCONDUCTOR; break;
                default: throw gap("Casings1未知背景metadata");
            }
        }
        if (container == null) throw gap("Casings1原背景图标容器缺失");
        return container.getIcon();
    }

    private static void add(List<Layer> output, IIcon icon, boolean flipU, int rgb, String source) {
        add(output, icon, flipU, rgb, false, source);
    }

    private static void add(List<Layer> output, IIcon icon, boolean flipU, int rgb, boolean emissive, String source) {
        add(output, icon, flipU, rgb, emissive, source, null);
    }
    private static void add(List<Layer> output, IIcon icon, boolean flipU, int rgb, boolean emissive, String source, Uv uv) {
        if (icon == Textures.InvisibleIcon.INVISIBLE_ICON) return;
        IIcon current = GregTechMachineResources.icon(icon, source);
        output.add(new Layer(uv == null && flipU ? new MirroredIcon(current) : current, rgb, emissive, uv));
    }

    private static Object[] array(Object owner, String name) {
        Object value = field(owner, name);
        if (!(value instanceof Object[])) throw gap(owner.getClass().getName() + "." + name + "不是纹理数组");
        return ((Object[]) value).clone();
    }

    /** 仅读确切数据类自身声明的字段；子类在上面的分发处给出独立gap。 */
    private static Object field(Object owner, String name) {
        try {
            Class<?> type = owner.getClass();
            Map<String, Field> fields = FIELDS.get(type);
            Field field = fields.get(name);
            if (field == null) {
                field = type.getDeclaredField(name);
                field.setAccessible(true);
                fields.put(name, field);
            }
            return field.get(owner);
        } catch (ReflectiveOperationException | SecurityException error) {
            throw gap(owner.getClass().getName() + "." + name + "字段ABI不可用：" + error.getClass().getSimpleName());
        }
    }

    private static VanillaBlockAppearance.Unavailable gap(String message) {
        return new VanillaBlockAppearance.Unavailable("GT机器材质：" + message);
    }

    /** 族校验并复制矩阵；此处统一守住构建、读取及成功解层入缓存的资源代次。 */
    static final class LayerMatrix {
        private final Object[][][] textures;
        private final GregTechResourceModels.Cache<Integer, List<Layer>> layers;
        private final GregTechMachineResources.Token token;
        private final Function<String, VanillaBlockAppearance.Unavailable> gap;
        private final Consumer<List<Layer>> beforeCache;
        LayerMatrix(Object[][][] textures, long resourceRevision, Function<String, VanillaBlockAppearance.Unavailable> gap) {
            this(textures, resourceRevision, gap, null);
        }
        LayerMatrix(Object[][][] textures, long resourceRevision, Function<String, VanillaBlockAppearance.Unavailable> gap,
            Consumer<List<Layer>> beforeCache) {
            this.textures = textures; this.token = GregTechMachineResources.token(); this.gap = gap; this.beforeCache = beforeCache;
            if (token.revision != resourceRevision) throw gap.apply("矩阵准备期间资源版本变化");
            this.layers = GregTechResourceModels.keyed(gap);
            requireCurrent();
        }
        synchronized List<Layer> layers(int row, int color, int side) {
            requireCurrent();
            int key = (row * 17 + color) * 6 + side;
            return layers.get(key, token, () -> {
                List<Layer> result = GregTechMachineTextures.layers(textures[row][color], side);
                if (beforeCache != null) beforeCache.accept(result);
                return result;
            });
        }
        private void requireCurrent() {
            token.requireCurrent(gap);
        }
    }

    static final class Layer {
        private final IIcon icon;
        private final int rgb;
        private final boolean emissive;
        private final Uv uv;
        Layer(IIcon icon, int rgb) { this(icon, rgb, false); }
        Layer(IIcon icon, int rgb, boolean emissive) { this(icon, rgb, emissive, null); }
        Layer(IIcon icon, int rgb, boolean emissive, Uv uv) { this.icon = icon; this.rgb = rgb; this.emissive = emissive; this.uv = uv; }
        IIcon icon() { return icon; }
        int rgb() { return rgb; }
        /** GT发光层使用明度1与最高亮度；宿主关闭固定光照及lightmap，直接回放此顶点颜色。 */
        float shade(int actualNormal) { return emissive ? 1F : VanillaGhostGeometry.shade(actualNormal); }
        void append(AppearanceMesh.Builder output, int side) { append(output, side, icon); }
        void appendMirroredU(AppearanceMesh.Builder output, int side) { append(output, side, new MirroredIcon(icon)); }
        private void append(AppearanceMesh.Builder output, int side, IIcon icon) {
            float[] color = VanillaGhostGeometry.color(rgb);
            float shade = shade(side);
            if (uv != null) {
                // 自有完整cube的有向四角，绕序独立于UV镜像；不调用RenderBlocks或改变图集sprite。
                int normal = side / 2, plane = side % 2;
                boolean sFirst = side == 0 || side == 3 || side == 4;
                for (int corner = 0; corner < 4; corner++) {
                    int first = corner == 1 || corner == 2 ? 1 : 0, second = corner >= 2 ? 1 : 0;
                    int s = sFirst ? first : second, t = sFirst ? second : first;
                    // XZ、XY、ZY分别是Y、Z、X法向平面；只置换轴，不改变角点和UV顺序。
                    int x = s, y = t, z = plane;
                    switch (normal) {
                        case 0: y = plane; z = t; break;
                        case 1: break;
                        default: x = plane; z = s; break;
                    }
                    output.vertex(x, y, z, icon.getInterpolatedU(16 * uv.u(s, t)),
                        icon.getInterpolatedV(16 * uv.v(s, t)), color[0] * shade, color[1] * shade, color[2] * shade, 1);
                }
                return;
            }
            VanillaGhostGeometry.boundedFace(output, side, icon, 0, 0, 0, 0, 0, 0, 1, 1, 1,
                color[0] * shade, color[1] * shade, color[2] * shade);
        }
    }

    /** 已解释的物理frame；仅在useExtFacing层使用，不影响背景的世界面取样。 */
    static final class Pose {
        final SemanticValue value;
        final int rotation;
        final boolean horizontal;
        Pose(SemanticValue value) {
            String problem = new GregTechAlignmentProfile().validate(value);
            if (!problem.isEmpty()) throw gap(problem);
            this.value = value; horizontal = SemanticFields.flag(value, "mirrored");
            rotation = GregTechVacuumTextures.rotation(GregTechMetaState.SIDES.indexOf(SemanticFields.text(value, "forward")),
                GregTechMetaState.SIDES.indexOf(SemanticFields.text(value, "up")), horizontal);
        }
        Uv uv(int side) { return Uv.extended(side, rotation, horizontal, GregTechMachineResources.fixedBottom()); }
    }

    /** MIT；归一化四角的六系数仿射映射。表是UV数学事实，不复制第三方渲染实现。 */
    static final class Uv {
        // 私有数学基表只读；每次仅取所选行的六个值，翻转只作用于局部系数。
        private static final int[][] BOTTOM = {{1,0,0,0,1,0}, {0,-1,1,1,0,0}, {-1,0,1,0,-1,1}, {0,1,0,-1,0,1}};
        private static final int[][] TOP = {{1,0,0,0,1,0}, {0,1,0,-1,0,1}, {-1,0,1,0,-1,1}, {0,-1,1,1,0,0}};
        private static final int[][] REVERSED_SIDES = {{-1,0,1,0,-1,1}, {0,1,0,1,0,0}, {1,0,0,0,1,0}, {0,-1,1,-1,0,1}};
        private static final int[][] SIDES = {{1,0,0,0,-1,1}, {0,-1,1,-1,0,1}, {-1,0,1,0,1,0}, {0,1,0,1,0,0}};
        private final int a, b, c, d, e, f;
        private Uv(int a, int b, int c, int d, int e, int f) { this.a = a; this.b = b; this.c = c; this.d = d; this.e = e; this.f = f; }
        double u(double s, double t) { return a * s + b * t + c; }
        double v(double s, double t) { return d * s + e * t + f; }
        static Uv extended(int side, int rotation, boolean horizontal, boolean fixedBottom) {
            if (side < 0 || side > 5 || rotation < 0 || rotation > 3) throw gap("扩展UV的面或旋转无效");
            // 顺序为NORMAL/CW/UD/CCW；原生uvRotate的数值是0/1/3/2，不能直接当作此索引。
            int[][] table;
            if (side == 0) table = BOTTOM;
            else if (side == 1) table = TOP;
            else if (side == 2 || side == 5) table = REVERSED_SIDES;
            else table = SIDES;
            int[] m = table[rotation];
            int a = m[0], b = m[1], c = m[2], d = m[3], e = m[4], f = m[5];
            boolean flipU = rotation % 2 == 0 ? horizontal : side == 2 || side == 5;
            boolean flipV = rotation % 2 != 0 && horizontal;
            // 已装Hodgepodge2.7.221 FaceYNegUV字节码：全部旋转的底面U补为1-U。
            // GT fixedBottom=false时由GTIconFlipped补同一反转；两种运行组合的最终UV相同。
            if (side == 0) { if (fixedBottom) { a = -a; b = -b; c = 1 - c; } else flipU = !flipU; }
            if (flipU) { a = -a; b = -b; c = 1 - c; }
            if (flipV) { d = -d; e = -e; f = 1 - f; }
            return new Uv(a, b, c, d, e, f);
        }
    }

    /** 在自有几何的采样入口映射U；原生sprite与图集始终保持只读。 */
    private static final class MirroredIcon implements IIcon {
        private final IIcon source;
        MirroredIcon(IIcon source) { this.source = source; }
        public int getIconWidth() { return source.getIconWidth(); }
        public int getIconHeight() { return source.getIconHeight(); }
        public float getMinU() { return source.getMaxU(); }
        public float getMaxU() { return source.getMinU(); }
        public float getMinV() { return source.getMinV(); }
        public float getMaxV() { return source.getMaxV(); }
        public float getInterpolatedU(double value) { return source.getInterpolatedU(16 - value); }
        public float getInterpolatedV(double value) { return source.getInterpolatedV(value); }
        public String getIconName() { return source.getIconName(); }
    }
}
