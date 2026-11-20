package club.heiqi.qz_architect.gtnh.content.gregtech;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 标准多方块 recipe_lock 字段的值协议。正式锁只保存配方身份。 */
public final class GregTechRecipeLockProfile {
    public static final String FIELD = "recipe_lock";
    public static final String SOURCE_CHECK = "mSingleRecipeCheck";
    public static final long MAXIMUM_INTERPRETATION_BYTES = 64L * 1024;
    public static final SemanticValue DISABLED = SemanticValue.text("disabled");
    public static final SemanticValue NEXT_RECIPE = SemanticValue.text("next_recipe");
    private static final int DIGEST_BYTES = 32;

    private GregTechRecipeLockProfile() {}

    public static boolean isExact(SemanticValue value) {
        return value != null && value.type == SemanticValue.Type.PROPERTIES;
    }

    public static boolean isEnabled(SemanticValue value) {
        return NEXT_RECIPE.equals(value) || isExact(value);
    }

    public static SemanticValue exact(String recipeMap, int eut, int duration, int special, byte[] digest) {
        return SemanticValue.properties(
            SemanticValue.property("map", SemanticValue.text(recipeMap)),
            SemanticValue.property("eut", SemanticValue.intValue(eut)),
            SemanticValue.property("duration", SemanticValue.intValue(duration)),
            SemanticValue.property("special_value", SemanticValue.intValue(special)),
            SemanticValue.property("signature_v1", SemanticValue.bytes(digest)));
    }

    public static String validate(SemanticValue value) {
        if (DISABLED.equals(value) || NEXT_RECIPE.equals(value)) return "";
        if (!isExact(value) || value.propertyValues().size() != 5) return "GT配方锁需要未锁定、等待下一配方或正式配方签名";
        String map = SemanticFields.text(value, "map");
        SemanticValue signature = SemanticFields.get(value, "signature_v1");
        if (map == null || map.isEmpty() || map.length() > 128 || !map.matches("[A-Za-z0-9_.:/-]+")
            || !isInt(value, "eut") || !isInt(value, "duration") || SemanticFields.integer(value, "duration", 0) <= 0
            || !isInt(value, "special_value") || signature == null || signature.type != SemanticValue.Type.BYTES
            || signature.bytes().length != DIGEST_BYTES) return "GT正式配方锁的配方表或签名不完整";
        return "";
    }

    private static boolean isInt(SemanticValue value, String key) {
        SemanticValue field = SemanticFields.get(value, key);
        return field != null && field.type == SemanticValue.Type.INT;
    }
}
