package club.heiqi.qz_architect.building.client.shape;

import net.minecraftforge.common.util.ForgeDirection;

import club.heiqi.qz_architect.building.shape.ShapeBlocks;
import club.heiqi.qz_architect.building.shape.ShapeSemantics;
import club.heiqi.qz_architect.building.shape.ShapeState;
import club.heiqi.qz_architect.client.PreviewPart;
import club.heiqi.qz_architect.client.appearance.AppearanceMesh;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance;
import club.heiqi.qz_architect.client.appearance.VanillaBlockAppearance.Unavailable;
import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;

/** 当前格与接缝只使用同一轮已变换的解释快照。 */
public final class ShapeAppearance implements VanillaBlockAppearance.Renderer {

    private ShapeAppearance() {}

    public static void install(VanillaBlockAppearance models) {
        ShapeAppearance renderer = new ShapeAppearance();
        models.registry().register(ShapeSemantics.CONTRACT, ShapeSemantics.PROVIDER, null, renderer);
        models.registry().register(ShapeSemantics.CONTRACT_SE, ShapeSemantics.PROVIDER, null, renderer);
    }

    @Override
    public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain) {
        return compile(part, cell, terrain, Integer.MAX_VALUE);
    }

    @Override
    public AppearanceMesh compile(PreviewPart part, PreviewPart.Cell cell, boolean terrain, int maximumFaces) {
        Interpretation value = part.contentStates.get(new PreviewPart.Key(cell.x, cell.y, cell.z));
        ShapeState state = decode(value);
        if (state == null) {
            throw new Unavailable("缺少完整的建筑形状解释");
        }
        if (ShapeBlocks.block(value.identity) == null) {
            throw new Unavailable("缺少建筑方块：" + value.identity);
        }
        ShapeMesh mesh = new ShapeMesh(state, maximumFaces);
        if (state.window()) {
            ShapeWindows.draw(mesh, state, part, cell);
        } else if (state.shape <= 6 || state.shape == 112) {
            ShapeProfiles.junction(mesh, state, part, cell);
        } else if (state.shape >= 61 && state.shape <= 68) {
            ShapeProfiles.arch(mesh, state.shape);
        } else if (state.shape == 10 || state.shape >= 15 && state.shape <= 17) {
            ShapeProfiles.column(mesh, state.shape);
        } else {
            ShapeProfiles.roof(mesh, state.shape);
        }
        return mesh.build();
    }

    private static ShapeState decode(Interpretation value) {
        if (value == null || !value.semanticComplete || !value.problem.isEmpty()
            || !(ShapeSemantics.CONTRACT.equals(value.identity) || ShapeSemantics.CONTRACT_SE.equals(value.identity))) {
            return null;
        }
        return ShapeState.decode(value.state);
    }

    static ShapeState neighbor(PreviewPart part, PreviewPart.Cell cell, ShapeState state, int localFace) {
        int face = state.globalFace(localFace);
        if ((state.disabledConnections & (1 << face)) != 0) {
            return null;
        }
        ForgeDirection step = ForgeDirection.getOrientation(face);
        PreviewPart.Key key = new PreviewPart.Key(cell.x + step.offsetX, cell.y + step.offsetY, cell.z + step.offsetZ);
        ShapeState other = decode(part.contentStates.get(key));
        if (other == null || (other.disabledConnections & (1 << (face ^ 1))) != 0) {
            return null;
        }
        return other;
    }
}
