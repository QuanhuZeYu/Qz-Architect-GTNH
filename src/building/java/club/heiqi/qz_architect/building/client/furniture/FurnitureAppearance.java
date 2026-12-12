package club.heiqi.qz_architect.building.client.furniture;

import net.minecraft.block.Block;
import net.minecraft.util.IIcon;

import club.heiqi.qz_architect.building.furniture.FurnitureSemantics;
import club.heiqi.qz_architect.building.furniture.FurnitureSemantics.Kind;
import club.heiqi.qz_architect.client.PreviewPart;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance.Unavailable;
import club.heiqi.qz_architect.client.appearance.VanillaGhostGeometry;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.content.SemanticFields;

/** 木纹取自对应木板图集，架体按正面在北的局部坐标绘制。 */
public final class FurnitureAppearance implements VanillaBlockAppearance.Renderer {
    // BiblioWoods 1.7 按木名分两组，Forestry 4 的木板图标则共用 EnumWoodType 序号。
    private static final int[] FORESTRY_FIRST = { 2, 11, 6, 15, 4, 23, 9, 14, 8, 0, 3, 16, 10, 22, 18, 19 };
    private static final int[] FORESTRY_SECOND = { 20, 21, 17, 7, 1, 13, 5, 12 };

    private final FurnitureSemantics type;

    private FurnitureAppearance(FurnitureSemantics type) {
        this.type = type;
    }

    public static void install(VanillaBlockAppearance models) {
        for (FurnitureSemantics type : FurnitureSemantics.types().values()) {
            if (models.registry().provider(type.identity) == null) {
                models.registry().register(type.identity, FurnitureSemantics.PROVIDER, null,
                    new FurnitureAppearance(type));
            }
        }
    }

    @Override
    public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain) {
        return compile(part, cell, terrain, Integer.MAX_VALUE);
    }

    @Override
    public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain, int maximumFaces) {
        Interpretation value = part.contentStates.get(new PreviewPart.Key(cell.x, cell.y, cell.z));
        if (value == null || !value.semanticComplete || !type.identity.equals(value.identity)) {
            throw new Unavailable("缺少完整的家具语义");
        }
        int wood = type.wood(value.state);
        Block planks = (Block) Block.blockRegistry.getObject(type.planks);
        if (wood < 0 || planks == null || !type.planks.equals(Block.blockRegistry.getNameForObject(planks))) {
            throw new Unavailable("缺少家具木板：" + type.planks);
        }
        int iconIndex = wood;
        if ("Forestry:planks".equals(type.planks)) {
            int[] group = type.identity.endsWith("2") ? FORESTRY_SECOND : FORESTRY_FIRST;
            iconIndex = group[wood];
        }
        IIcon icon = planks.getIcon(2, iconIndex);
        if (icon == null) throw new Unavailable("缺少家具木纹");
        Mesh mesh = new Mesh(icon, type.angle(value.state), maximumFaces);
        if (type.kind == Kind.SEAT) {
            mesh.box(0, 6, 0, 16, 8, 16);
            for (int x = 1; x <= 13; x += 12) {
                for (int z = 1; z <= 13; z += 12) {
                    mesh.box(x, 0, z, x + 2, 6, z + 2);
                }
            }
        } else {
            int front = type.kind == Kind.POTION ? 11 : 8;
            mesh.box(0, 0, 15, 16, 16, 16);
            mesh.box(0, 0, front, 1, 16, 15);
            mesh.box(15, 0, front, 16, 16, 15);
            mesh.box(1, 0, front, 15, 1, 15);
            if (type.kind != Kind.SHELF || SemanticFields.flag(value.state, "top")) {
                mesh.box(1, 15, front, 15, 16, 15);
            }
            if (type.kind == Kind.POTION) {
                mesh.box(1, 5, front, 15, 6, 15);
                mesh.box(1, 10, front, 15, 11, 15);
            } else {
                mesh.box(1, 7, front, 15, 8, 15);
            }
        }
        return mesh.output.build();
    }

    private static final class Mesh {
        private final AppearanceMesh.Builder output;
        private final IIcon icon;
        private final int angle;

        Mesh(IIcon icon, int angle, int maximumFaces) {
            this.icon = icon;
            this.angle = angle;
            output = AppearanceMesh.builder().limitQuads(maximumFaces);
        }

        void box(double x, double y, double z, double xx, double yy, double zz) {
            int turns = (angle + 3) % 4;
            for (int i = 0; i < turns; i++) {
                double left = x;
                double right = xx;
                x = 16 - zz;
                xx = 16 - z;
                z = left;
                zz = right;
            }
            for (int side = 0; side < 6; side++) {
                float shade = VanillaGhostGeometry.shade(side);
                VanillaGhostGeometry.boundedFace(output, side, icon, 0, 0, 0, x / 16, y / 16, z / 16,
                    xx / 16, yy / 16, zz / 16, shade, shade, shade);
            }
        }
    }
}
