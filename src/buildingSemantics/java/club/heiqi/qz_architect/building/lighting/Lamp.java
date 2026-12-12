package club.heiqi.qz_architect.building.lighting;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import club.heiqi.qz_architect.core.construction.ConstructionData.Material;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 朝向统一指向出光面；长条灯另存世界长轴，避免转角后仍沿原轴安装。 */
public enum Lamp {
    PANEL("ProjRed|Illumination:projectred.illumination.lamp"),
    CHANDELIER("ExtraUtilities:chandelier"),
    TORCH("ExtraUtilities:magnumTorch"),
    DISC("EnderIO:blockElectricLight"),
    STRIP("FloodLights:smallElectricFloodlightMetaBlock"),
    ELECTRIC("FloodLights:electricFloodlight"),
    CARBON("FloodLights:carbonFloodlight");

    private static final List<String> SIDES = Arrays.asList("down", "up", "north", "south", "west", "east");
    public final String identity;

    Lamp(String identity) {
        this.identity = identity;
    }

    public boolean flood() {
        return this == STRIP || this == ELECTRIC || this == CARBON;
    }

    public static String axis(int face, boolean turned) {
        if (turned) return face < 2 ? "x" : "y";
        return face == 2 || face == 3 ? "x" : "z";
    }

    public State state(int meta, int face, int color, boolean inverted, boolean poweredModel, boolean turned) {
        if (meta < 0 || meta > (this == PANEL ? 15 : this == STRIP ? 1 : 0)) return null;
        if (face < 0 || face >= SIDES.size() || color < 0 || color > 16) return null;
        if (!flood() && color != 16 || poweredModel && this != DISC) return null;
        if (turned && (this != STRIP || meta != 0)) return null;
        if ((this == CHANDELIER || this == TORCH) && inverted) return null;
        return new State(meta, face, color, inverted, poweredModel, turned);
    }

    public State decode(SemanticValue value) {
        int face = this == PANEL ? 0 : SIDES.indexOf(SemanticFields.text(value, "facing"));
        if (this == TORCH) face = 1;
        if (this == CHANDELIER) face = 0;
        State result = state(SemanticFields.integer(value, "variant", -1), face,
            SemanticFields.integer(value, "dye", 16), SemanticFields.flag(value, "inverted"),
            SemanticFields.flag(value, "electric"), axis(face, true).equals(SemanticFields.text(value, "axis")));
        return result != null && result.value.equals(value) ? result : null;
    }

    public final class State {
        public final int metadata, facing, dye, damage;
        public final boolean inverted, electric, turned;
        public final SemanticValue value;

        private State(int meta, int face, int color, boolean inverse, boolean poweredModel, boolean rotated) {
            metadata = meta;
            facing = face;
            dye = color;
            inverted = inverse;
            electric = poweredModel;
            turned = rotated;
            int base = Lamp.this == DISC && !electric ? 2 : meta;
            damage = base + (inverted && Lamp.this == PANEL ? 16 : inverted && Lamp.this == DISC ? 1 : 0);
            SemanticValue fields = SemanticValue.properties(
                SemanticValue.property("semantic_complete", SemanticValue.bool(true)),
                SemanticValue.property("block_entity", SemanticValue.bool(true)),
                SemanticValue.property("variant", SemanticValue.intValue(meta)),
                SemanticValue.property("inverted", SemanticValue.bool(inverse)));
            if (Lamp.this == TORCH || Lamp.this == CHANDELIER) {
                fields = SemanticFields.with(fields, "up", SemanticValue.text("up"));
            } else if (Lamp.this != PANEL) {
                fields = SemanticFields.with(fields, "facing", SemanticValue.text(SIDES.get(face)));
            }
            if (Lamp.this == DISC) fields = SemanticFields.with(fields, "electric", SemanticValue.bool(electric));
            if (flood()) fields = SemanticFields.with(fields, "dye", SemanticValue.intValue(color));
            if (Lamp.this == STRIP && meta == 0) {
                fields = SemanticFields.with(fields, "axis", SemanticValue.text(axis(face, rotated)));
            }
            value = fields;
        }

        public List<Material> products() {
            // 原生染色交互仅读取染料，不消耗染料。
            return Collections.singletonList(new Material(identity, damage, 1));
        }
    }
}
