package club.heiqi.qz_architect.building.carpenter;

import static club.heiqi.qz_architect.core.content.SemanticValue.property;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 木匠载体的姿态由形状编号完整表达。六个世界面之外，第七槽属于主体，发光物单独占一槽。 */
public final class CarpenterState {
    public static final int BODY = 6;
    private static final Pattern DESIGN = Pattern.compile("[a-zA-Z0-9_-]{0,128}");
    public final String contract;
    public final int shape;
    public final Part illuminator;
    private final Part[] covers;
    private final Part[] dyes;
    private final Part[] overlays;
    private final String[] designs;

    /** 保留原生物品而不是仅存颜色或发光标志，以便施工时按实际品种取料。 */
    public static final class Part {
        public final String item;
        public final int meta;

        public Part(String item, int meta) {
            this.item = item;
            this.meta = meta;
        }

        private boolean valid() {
            if (item == null || item.length() > 512 || meta < 0 || meta >= Short.MAX_VALUE) {
                return false;
            }
            int separator = item.indexOf(':');
            return separator > 0 && separator < item.length() - 1 && item.indexOf('\0') < 0
                && !"minecraft:air".equals(item);
        }
    }

    public CarpenterState(String contract, int shape, Part[] covers, Part[] dyes, Part[] overlays, Part illuminator) {
        this(contract, shape, covers, dyes, overlays, illuminator, new String[7]);
    }

    public CarpenterState(String contract, int shape, Part[] covers, Part[] dyes, Part[] overlays, Part illuminator,
        String[] designs) {
        if (covers.length != 7 || dyes.length != 7 || overlays.length != 7 || designs.length != 7) {
            throw new IllegalArgumentException("木匠装饰需要六个面槽和一个主体槽");
        }
        this.contract = contract;
        this.shape = shape;
        this.covers = covers.clone();
        this.dyes = dyes.clone();
        this.overlays = overlays.clone();
        this.illuminator = illuminator;
        this.designs = designs.clone();
        for (int side = 0; side <= BODY; side++) {
            if (this.designs[side] == null) {
                this.designs[side] = "";
            }
        }
    }

    public String design(int side) {
        return designs[side];
    }

    /** 返回原生形状的朝向集合，不代表该面完全封闭。 */
    public boolean faces(int side) {
        return side >= 0 && side < BODY && CarpenterOrientation.faces(this, side);
    }

    public Part cover(int side) {
        return covers[side];
    }

    public Part dye(int side) {
        return dyes[side];
    }

    public Part overlay(int side) {
        return overlays[side];
    }

    /** 物品只区分楔形、内斜、外斜、棱锥、棱锥楔五类，转角与朝向不改变需求。 */
    public int mainMeta() {
        if (!CarpenterSemantics.SLOPE.equals(contract) || shape < 28) {
            return 0;
        }
        if (shape < 36) {
            return 1;
        }
        if (shape < 44) {
            return 2;
        }
        return shape < 61 ? 3 : 4;
    }

    public String problem() {
        if (!CarpenterOrientation.supports(contract, shape)) {
            return "木匠载体不支持此形状编号：" + shape;
        }
        for (int side = 0; side <= BODY; side++) {
            if (covers[side] != null && (!covers[side].valid() || covers[side].meta > 15)) {
                return "木匠覆盖物无效，槽位：" + side;
            }
            if (covers[side] != null && !CarpenterCover.valid(covers[side])) {
                return "木匠覆盖物的方块朝向或品种无效，槽位：" + side;
            }
            if (side != BODY && covers[side] != null && CarpenterSemantics.SLOPE.equals(contract)
                && (!CarpenterOrientation.fullSlopeFace(this, side) || CarpenterCover.transparent(covers[BODY]))) {
                return "木匠坡侧盖需要实心主体和完整面，槽位：" + side;
            }
            if (dyes[side] != null && !dyes[side].valid()) {
                return "木匠染料无效，槽位：" + side;
            }
            if (overlays[side] != null && !overlays[side].valid()) {
                return "木匠表层装饰无效，槽位：" + side;
            }
            if (!DESIGN.matcher(designs[side]).matches()) {
                return "木匠雕刻图案名无效，槽位：" + side;
            }
        }
        return illuminator != null && !illuminator.valid() ? "木匠发光物无效" : "";
    }

    public SemanticValue value() {
        List<SemanticValue> patterns = new ArrayList<>(designs.length);
        for (String design : designs) {
            patterns.add(SemanticValue.text(design));
        }
        return SemanticValue.properties(
            property("semantic_complete", SemanticValue.bool(true)),
            property("shape", SemanticValue.intValue(shape)),
            property("covers", encode(covers)),
            property("dyes", encode(dyes)),
            property("overlays", encode(overlays)),
            property("designs", SemanticValue.list(patterns)),
            property("illuminator", encode(illuminator)));
    }

    private static SemanticValue encode(Part[] slots) {
        List<SemanticValue> values = new ArrayList<>(slots.length);
        for (Part part : slots) {
            values.add(encode(part));
        }
        return SemanticValue.list(values);
    }

    private static SemanticValue encode(Part part) {
        if (part == null) {
            return SemanticValue.nullValue();
        }
        return SemanticValue.properties(property("item", SemanticValue.text(part.item)),
            property("meta", SemanticValue.intValue(part.meta)));
    }

    /** 严格检查结构；不能把未表达的 local_basis 或错误的材料槽静默丢弃。 */
    public static CarpenterState decode(String contract, SemanticValue value) {
        SemanticValue shape = SemanticFields.get(value, "shape");
        int count = SemanticFields.flag(value, "semantic_complete") ? 7 : 6;
        if (shape == null || shape.type != SemanticValue.Type.INT || value.propertyValues().size() != count) {
            return null;
        }
        Part[] covers = new Part[7];
        Part[] dyes = new Part[7];
        Part[] overlays = new Part[7];
        Part[] light = new Part[1];
        if (!readSlots(SemanticFields.get(value, "covers"), covers)
            || !readSlots(SemanticFields.get(value, "dyes"), dyes)
            || !readSlots(SemanticFields.get(value, "overlays"), overlays)
            || !readPart(SemanticFields.get(value, "illuminator"), light, 0)) {
            return null;
        }
        SemanticValue patterns = SemanticFields.get(value, "designs");
        if (patterns == null || patterns.type != SemanticValue.Type.LIST || patterns.list().size() != 7) {
            return null;
        }
        String[] designs = new String[7];
        for (int side = 0; side <= BODY; side++) {
            SemanticValue pattern = patterns.list().get(side);
            if (pattern.type != SemanticValue.Type.TEXT) {
                return null;
            }
            designs[side] = pattern.text();
        }
        return new CarpenterState(contract, (int) shape.bits(), covers, dyes, overlays, light[0], designs);
    }

    private static boolean readSlots(SemanticValue value, Part[] slots) {
        if (value == null || value.type != SemanticValue.Type.LIST || value.list().size() != slots.length) {
            return false;
        }
        for (int side = 0; side < slots.length; side++) {
            if (!readPart(value.list().get(side), slots, side)) {
                return false;
            }
        }
        return true;
    }

    private static boolean readPart(SemanticValue value, Part[] slots, int side) {
        if (value == null) {
            return false;
        }
        if (value.type == SemanticValue.Type.NULL) {
            return true;
        }
        String item = SemanticFields.text(value, "item");
        SemanticValue meta = SemanticFields.get(value, "meta");
        if (item == null || meta == null || meta.type != SemanticValue.Type.INT || value.propertyValues().size() != 2) {
            return false;
        }
        slots[side] = new Part(item, (int) meta.bits());
        return true;
    }
}
