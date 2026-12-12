package club.heiqi.qz_architect.building.littletiles;

import static club.heiqi.qz_architect.core.content.SemanticValue.property;

import club.heiqi.qz_architect.building.littletiles.LittleTilesState.Box;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 两格固定结构的单侧声明。角点是来源分件的查找键，不是变换后可直接写回的坐标。 */
public final class FixedLink {
    public final boolean main;
    public final int axis;
    private final int sourceX, sourceY, sourceZ;

    private FixedLink(boolean main, int axis, int x, int y, int z) {
        this.main = main;
        this.axis = axis;
        sourceX = x;
        sourceY = y;
        sourceZ = z;
    }

    static FixedLink checked(boolean main, int axis, int x, int y, int z) {
        if (axis == 0 || axis < -3 || axis > 3 || x < 0 || x >= 16 || y < 0 || y >= 16 || z < 0 || z >= 16) {
            return null;
        }
        return new FixedLink(main, axis, x, y, z);
    }

    public int offset(int dimension) {
        return Math.abs(axis) == dimension ? Integer.signum(axis) : 0;
    }

    public boolean pointsTo(LittleTilesState peer) {
        if (peer == null || peer.link == null || peer.link.main == main || peer.link.axis != -axis) return false;
        Box box = peer.boxes.get(0);
        return sourceX == box.minX && sourceY == box.minY && sourceZ == box.minZ;
    }

    FixedLink transform(int[] basis) {
        for (int i = 0; i < basis.length; i++) {
            if (Math.abs(basis[i]) == Math.abs(axis)) {
                int direction = (i + 1) * Integer.signum(axis) * Integer.signum(basis[i]);
                return new FixedLink(main, direction, sourceX, sourceY, sourceZ);
            }
        }
        throw new IllegalArgumentException("姿态基底不包含固定结构指向轴");
    }

    SemanticValue value() {
        return SemanticValue.properties(property("main", SemanticValue.bool(main)),
            property("axis", SemanticValue.intValue(axis)), property("source_x", SemanticValue.intValue(sourceX)),
            property("source_y", SemanticValue.intValue(sourceY)), property("source_z", SemanticValue.intValue(sourceZ)));
    }

    static FixedLink decode(SemanticValue value) {
        if (value == null || value.type != SemanticValue.Type.PROPERTIES || value.propertyValues().size() != 5) {
            return null;
        }
        FixedLink link = checked(SemanticFields.flag(value, "main"), SemanticFields.integer(value, "axis", 0),
            SemanticFields.integer(value, "source_x", -1), SemanticFields.integer(value, "source_y", -1),
            SemanticFields.integer(value, "source_z", -1));
        return link != null && value.equals(link.value()) ? link : null;
    }
}
