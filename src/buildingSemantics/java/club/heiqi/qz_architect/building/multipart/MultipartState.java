package club.heiqi.qz_architect.building.multipart;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;

/** 部件顺序也是原生装配顺序；保留顺序以便逐件验证。 */
public final class MultipartState {
    static final int MAX_PARTS = 6 + 8 + 12 + 3;
    public final List<Part> parts;

    MultipartState(List<Part> parts) {
        this.parts = Collections.unmodifiableList(new ArrayList<>(parts));
    }

    public static final class Part {
        public final String kind, material;
        public final int slot, size;

        Part(String kind, String material, int slot, int size) {
            this.kind = kind;
            this.material = material;
            this.slot = slot;
            this.size = size;
        }

        private int slots() {
            if ("face".equals(kind) || "hollow".equals(kind)) return 6;
            if ("corner".equals(kind)) return 8;
            if ("edge".equals(kind)) return 12;
            return "post".equals(kind) ? 3 : 0;
        }

        boolean valid() {
            return slot >= 0 && slot < slots() && material != null && !material.trim().isEmpty()
                && material.length() <= 256 && size > 0 && size < 8 && (!"post".equals(kind) || size % 2 == 0);
        }

        /** 参数按 XYZ；原生角位从 Y、Z、X 起算，边位跳过延伸轴。 */
        public int direction(int axis) {
            return direction(axis, slot);
        }

        private int direction(int axis, int location) {
            int index = (axis + 2) % 3;
            if ("post".equals(kind)) return index == location ? 1 : 0;
            if ("corner".equals(kind)) return sign(location, index);
            if ("edge".equals(kind)) {
                int offset = (index + 3 - location / 4) % 3;
                return offset == 0 ? 0 : sign(location, offset - 1);
            }
            return index == location / 2 ? sign(location, 0) : 0;
        }

        private static int sign(int bits, int index) {
            return (bits & (1 << index)) == 0 ? -1 : 1;
        }

        Part transform(SpatialTransform transform) {
            double[] vector = transform.direction(direction(0), direction(1), direction(2));
            for (int candidate = 0; candidate < slots(); candidate++) {
                boolean match = true;
                for (int axis = 0; axis < 3; axis++) {
                    double component = "post".equals(kind) ? Math.abs(vector[axis]) : vector[axis];
                    if (direction(axis, candidate) != component) {
                        match = false;
                        break;
                    }
                }
                if (match) return new Part(kind, material, candidate, size);
            }
            throw new IllegalStateException("变换后找不到微方块槽位：" + kind);
        }

        SemanticValue value() {
            return SemanticValue.properties(
                SemanticValue.property("kind", SemanticValue.text(kind)),
                SemanticValue.property("material", SemanticValue.text(material)),
                SemanticValue.property("slot", SemanticValue.intValue(slot)),
                SemanticValue.property("size", SemanticValue.intValue(size)));
        }
    }

    SemanticValue value() {
        List<SemanticValue> values = new ArrayList<>(parts.size());
        for (Part part : parts) values.add(part.value());
        return SemanticValue.properties(
            SemanticValue.property("semantic_complete", SemanticValue.bool(true)),
            SemanticValue.property("parts", SemanticValue.list(values)));
    }

    public static MultipartState decode(SemanticValue value) {
        SemanticValue list = SemanticFields.get(value, "parts");
        if (list == null || list.type != SemanticValue.Type.LIST || list.list().isEmpty()
            || list.list().size() > MAX_PARTS) return null;
        List<Part> parts = new ArrayList<>(list.list().size());
        for (SemanticValue entry : list.list()) {
            Part part = new Part(SemanticFields.text(entry, "kind"), SemanticFields.text(entry, "material"),
                SemanticFields.integer(entry, "slot", -1), SemanticFields.integer(entry, "size", -1));
            if (!part.valid() || !entry.equals(part.value())) return null;
            for (Part prior : parts) {
                if (prior.slot == part.slot && (prior.kind.equals(part.kind)
                    || prior.slots() == 6 && part.slots() == 6)) return null;
            }
            parts.add(part);
        }
        MultipartState state = new MultipartState(parts);
        return state.value().equals(value) ? state : null;
    }
}
