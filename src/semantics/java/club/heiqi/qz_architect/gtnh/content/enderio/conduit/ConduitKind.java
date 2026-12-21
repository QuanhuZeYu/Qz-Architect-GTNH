package club.heiqi.qz_architect.gtnh.content.enderio.conduit;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 材料和族分开命名：普通与末影能源导管占用同一管位，不能在一格重复安装。 */
public enum ConduitKind {
    ITEM("item", "itemItemConduit", 0),
    FLUID("fluid", "itemLiquidConduit", 10),
    POWER("power", "itemPowerConduit", 2),
    ENDERGY("power", "itemPowerConduitEndergy", 11),
    REDSTONE("redstone", "itemRedstoneConduit", 2),
    ME("me", "itemMEConduit", 1),
    OC("oc", "itemOCConduit", 0),
    GAS("gas", "itemGasConduit", 0);

    public final String family;
    public final String item;
    private final int lastDamage;

    ConduitKind(String family, String item, int lastDamage) {
        this.family = family;
        this.item = "EnderIO:" + item;
        this.lastDamage = lastDamage;
    }

    public static ConduitKind of(SemanticValue pipe) {
        String item = SemanticFields.text(pipe, "item");
        int damage = SemanticFields.integer(pipe, "damage", -1);
        for (ConduitKind kind : values()) {
            if (kind.item.equals(item) && damage >= 0 && damage <= kind.lastDamage) return kind;
        }
        return null;
    }

    public boolean power() {
        return this == POWER || this == ENDERGY;
    }

    public boolean extractor() {
        return this == ITEM || this == FLUID || this == GAS || power();
    }

    public boolean channels(int damage) {
        return this == ITEM || this == FLUID && damage >= 2;
    }

    public boolean insulated(int damage) {
        return this == REDSTONE && damage == 2;
    }
}
