package club.heiqi.qz_architect.building.littletiles;

import static club.heiqi.qz_architect.core.content.SemanticValue.property;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 箱体使用格内半开区间。保留分件和顺序，不把同材相邻成品合成一个。 */
public final class LittleTilesState {
    public static final int MAX_BOXES = 128;
    public final List<Box> boxes;
    public final FixedLink link;

    private LittleTilesState(List<Box> boxes, FixedLink link) {
        this.boxes = Collections.unmodifiableList(new ArrayList<>(boxes));
        this.link = link;
    }

    public static final class Box {
        public final String block;
        public final int meta;
        public final Integer color;
        public final int minX, minY, minZ, maxX, maxY, maxZ;

        Box(String block, int meta, Integer color, int[] bounds) {
            this.block = block;
            this.meta = meta;
            this.color = color;
            minX = bounds[0];
            minY = bounds[1];
            minZ = bounds[2];
            maxX = bounds[3];
            maxY = bounds[4];
            maxZ = bounds[5];
        }

        private boolean valid() {
            if (block == null || block.length() > 128 || meta < 0 || meta > 15) {
                return false;
            }
            int split = block.indexOf(':');
            return split > 0 && split < block.length() - 1 && block.indexOf('\0') < 0
                && !block.startsWith("littletiles:") && !block.equals("minecraft:air")
                && minX >= 0 && minX < maxX && maxX <= 16
                && minY >= 0 && minY < maxY && maxY <= 16
                && minZ >= 0 && minZ < maxZ && maxZ <= 16;
        }

        private Box transform(int[] basis) {
            int[] low = { minX, minY, minZ };
            int[] high = { maxX, maxY, maxZ };
            int[] bounds = new int[6];
            for (int i = 0; i < 3; i++) {
                int axis = Math.abs(basis[i]) - 1;
                bounds[i] = basis[i] > 0 ? low[axis] : 16 - high[axis];
                bounds[i + 3] = basis[i] > 0 ? high[axis] : 16 - low[axis];
            }
            return new Box(block, meta, color, bounds);
        }

        private SemanticValue value() {
            return SemanticValue.properties(
                property("block", SemanticValue.text(block)),
                property("meta", SemanticValue.intValue(meta)),
                property("color", color == null ? SemanticValue.nullValue() : SemanticValue.intValue(color)),
                property("bounds", SemanticValue.list(Arrays.asList(SemanticValue.intValue(minX),
                    SemanticValue.intValue(minY), SemanticValue.intValue(minZ), SemanticValue.intValue(maxX),
                    SemanticValue.intValue(maxY), SemanticValue.intValue(maxZ)))));
        }

        private static Box decode(SemanticValue value) {
            if (value.type != SemanticValue.Type.PROPERTIES || value.propertyValues().size() != 4) {
                return null;
            }
            SemanticValue meta = SemanticFields.get(value, "meta");
            SemanticValue color = SemanticFields.get(value, "color");
            SemanticValue bounds = SemanticFields.get(value, "bounds");
            if (meta == null || meta.type != SemanticValue.Type.INT || color == null
                || color.type != SemanticValue.Type.NULL && color.type != SemanticValue.Type.INT
                || bounds == null || bounds.type != SemanticValue.Type.LIST || bounds.list().size() != 6) {
                return null;
            }
            int[] coordinates = new int[6];
            for (int i = 0; i < coordinates.length; i++) {
                SemanticValue number = bounds.list().get(i);
                if (number.type != SemanticValue.Type.INT) {
                    return null;
                }
                coordinates[i] = (int) number.bits();
            }
            return new Box(SemanticFields.text(value, "block"), (int) meta.bits(),
                color.type == SemanticValue.Type.NULL ? null : (int) color.bits(), coordinates);
        }
    }

    static LittleTilesState checked(List<Box> boxes) {
        return checked(boxes, null);
    }

    static LittleTilesState checked(List<Box> boxes, FixedLink link) {
        if (boxes.isEmpty() || boxes.size() > MAX_BOXES || link != null && boxes.size() != 1) {
            return null;
        }
        // 每个格内体素至多访问一次，超出合法体积立即停止。
        int[] rows = new int[16 * 16];
        for (Box box : boxes) {
            if (box == null || !box.valid()) {
                return null;
            }
            int mask = (1 << box.maxX) - (1 << box.minX);
            for (int y = box.minY; y < box.maxY; y++) {
                for (int z = box.minZ; z < box.maxZ; z++) {
                    int index = y * 16 + z;
                    if ((rows[index] & mask) != 0) {
                        return null;
                    }
                    rows[index] |= mask;
                }
            }
        }
        return new LittleTilesState(boxes, link);
    }

    SemanticValue value() {
        List<SemanticValue> values = new ArrayList<>(boxes.size());
        for (Box box : boxes) {
            values.add(box.value());
        }
        SemanticValue state = SemanticValue.properties(property("semantic_complete", SemanticValue.bool(true)),
            property("boxes", SemanticValue.list(values)));
        return link == null ? state : SemanticFields.with(state, "fixed", link.value());
    }

    LittleTilesState transform(int[] basis) {
        List<Box> result = new ArrayList<>(boxes.size());
        for (Box box : boxes) {
            result.add(box.transform(basis));
        }
        return new LittleTilesState(result, link == null ? null : link.transform(basis));
    }

    public static LittleTilesState decode(SemanticValue value) {
        if (!SemanticFields.flag(value, "semantic_complete")) return null;
        SemanticValue fixed = SemanticFields.get(value, "fixed");
        FixedLink link = FixedLink.decode(fixed);
        if (fixed != null && link == null || value.propertyValues().size() != (link == null ? 2 : 3)) {
            return null;
        }
        SemanticValue items = SemanticFields.get(value, "boxes");
        if (items == null || items.type != SemanticValue.Type.LIST || items.list().size() > MAX_BOXES) {
            return null;
        }
        List<Box> result = new ArrayList<>(items.list().size());
        for (SemanticValue item : items.list()) {
            result.add(Box.decode(item));
        }
        return checked(result, link);
    }
}
