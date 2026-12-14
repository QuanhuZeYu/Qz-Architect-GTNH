package club.heiqi.qz_architect.building.furniture;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import club.heiqi.qz_architect.core.construction.ConstructionData.Interpretation;
import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.ContentRecord;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.core.space.SpatialTransform;
import club.heiqi.qz_architect.core.content.ContentSemantics;
import club.heiqi.qz_architect.core.space.SpatialState;

/** 同一木种在不同扩展内的编号可重复，成品身份与组内木种必须同时保留。 */
public final class FurnitureSemantics implements ContentSemantics.Capability {
    public static final String PROVIDER = "qz:bibliocraft-furniture";
    private static final List<String> FACES = Arrays.asList("west", "north", "east", "south");
    private static final Map<String, FurnitureSemantics> TYPES = new LinkedHashMap<>();

    public enum Kind { BOOKCASE, SHELF, POTION, SEAT }

    static {
        group("BiblioCraft:", "", 5, "minecraft:planks");
        group("BiblioWoodsBoP:BiblioWood", "", 13, "BiomesOPlenty:planks");
        group("BiblioWoodsNatura:BiblioWood", "", 12, "Natura:planks");
        group("BiblioWoodsForestry:BiblioWoodFst", "", 15, "Forestry:planks");
        group("BiblioWoodsForestry:BiblioWoodFst", "2", 7, "Forestry:planks");
    }

    private static void group(String prefix, String suffix, int last, String planks) {
        boolean vanilla = prefix.equals("BiblioCraft:");
        bind(prefix + (vanilla ? "Bibliotheca" : "Bookcase") + suffix, Kind.BOOKCASE, last, planks);
        bind(prefix + (vanilla ? "BiblioShelf" : "shelf") + suffix, Kind.SHELF, last, planks);
        bind(prefix + (vanilla ? "BiblioPotionShelf" : "potshelf") + suffix, Kind.POTION, last, planks);
        bind(prefix.replace("WoodFst", "Wood") + (vanilla ? "BiblioSeats" : "Seat") + suffix,
            Kind.SEAT, last, planks);
    }

    private static void bind(String id, Kind kind, int last, String planks) {
        TYPES.put(id, new FurnitureSemantics(id, kind, last, planks));
    }

    public final String identity;
    public final Kind kind;
    public final String planks;
    private final int last;

    private FurnitureSemantics(String identity, Kind kind, int last, String planks) {
        this.identity = identity;
        this.kind = kind;
        this.last = last;
        this.planks = planks;
    }

    public static Map<String, FurnitureSemantics> types() {
        return Collections.unmodifiableMap(TYPES);
    }

    public static void install() {
        for (FurnitureSemantics type : TYPES.values()) {
            ContentSemantics.register(type.identity, PROVIDER, null, type);
        }
    }

    static SemanticValue gap(String reason) {
        return SemanticValue.properties(
            SemanticValue.property("semantic_gap", SemanticValue.text(reason)),
            SemanticValue.property("semantic_complete", SemanticValue.bool(true)));
    }

    SemanticValue value(int wood, int angle, boolean top) {
        if (wood < 0 || wood > last || angle < 0 || angle >= FACES.size() || top && kind != Kind.SHELF) {
            return gap("家具木种、框架贴面或朝向不受支持");
        }
        return SemanticValue.properties(
            SemanticValue.property("wood", SemanticValue.intValue(wood)),
            SemanticValue.property("up", SemanticValue.text("up")),
            SemanticValue.property("facing", SemanticValue.text(FACES.get(angle))),
            SemanticValue.property("top", SemanticValue.bool(top)),
            SemanticValue.property("block_entity", SemanticValue.bool(true)),
            SemanticValue.property("semantic_complete", SemanticValue.bool(true)));
    }

    public int angle(SemanticValue value) {
        return FACES.indexOf(SemanticFields.text(value, "facing"));
    }

    public int wood(SemanticValue value) {
        SemanticValue wood = SemanticFields.get(value, "wood");
        if (wood == null || wood.type != SemanticValue.Type.INT) return -1;
        int index = (int) wood.bits();
        return value(index, angle(value), SemanticFields.flag(value, "top")).equals(value) ? index : -1;
    }

    @Override
    public long interpretationWorkspaceBytes(ContentSemantics context, ContentRecord record) {
        return maximumInterpretationBytes();
    }

    @Override
    public Interpretation interpret(ContentRecord record) {
        int wood = wood(record.value);
        String reason = SemanticFields.text(record.value, "semantic_gap");
        if (reason == null || reason.isEmpty()) reason = "家具缺少直立朝向、木种或完整空载状态";
        List<Material> products = wood < 0 ? Collections.emptyList()
            : Collections.singletonList(new Material(identity, wood, 1));
        return new Interpretation(identity, record.value, true, products, Collections.emptyList(), "",
            null, false, wood < 0 ? reason : "", record.value, new int[] { 1, 2, 3 }, Collections.emptyList(),
            SemanticValue.properties(), wood >= 0);
    }

    @Override
    public SemanticValue fitOrientation(ContentSemantics context, String identity, SemanticValue source,
        SpatialTransform transform, SemanticValue exact) {
        if (exact != null || wood(source) < 0) return null;
        return transform(identity, source, transform.uprightOrientation());
    }

    @Override
    public SemanticValue transform(String contract, SemanticValue value, SpatialTransform transform) {
        if (transform.isTranslation() || wood(value) < 0) return value;
        SemanticValue moved = SpatialState.transform(value, transform);
        return moved == null || wood(moved) < 0 ? null : moved;
    }
}
