package club.heiqi.qz_architect.gtnh.forge.content;

import net.minecraft.nbt.NBTTagCompound;

import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 生存安装与创造复原共用正式门配置投影；字段缺省保留调用方准备的宿主值，false 和 0 仍覆盖来源。 */
public final class ForgeDoorConfiguration {

    private ForgeDoorConfiguration() {}

    /** 字段身份与类型共用一份声明，来源准入和实体承载仍由各消费者裁决。 */
    enum Field {
        CENTERED("door_centered", "centered", SemanticValue.Type.BOOLEAN, 0),
        MOVEMENT("door_movement", "movement", SemanticValue.Type.TEXT, 0),
        OPENING_TIME("door_opening_time", "openingTime", SemanticValue.Type.INT, 6),
        SOUND("door_sound", "sound", SemanticValue.Type.TEXT, 0),
        REDSTONE("door_redstone", "redstone", SemanticValue.Type.BOOLEAN, 0),
        DOUBLE_DOOR("door_double_door", "doubleDoor", SemanticValue.Type.BOOLEAN, 0),
        AUTO_CLOSE_TIME("door_auto_close_time", "autoCloseTime", SemanticValue.Type.INT, 0);

        final String formal, nativeKey;
        final SemanticValue.Type type;
        final int intFallback;

        Field(String formal, String nativeKey, SemanticValue.Type type, int intFallback) {
            this.formal = formal;
            this.nativeKey = nativeKey;
            this.type = type;
            this.intFallback = intFallback;
        }

        static Field byFormal(String key) {
            for (Field field : values()) if (field.formal.equals(key)) return field;
            return null;
        }

        static Field byNative(String key) {
            for (Field field : values()) if (field.nativeKey.equals(key)) return field;
            return null;
        }

        SemanticValue readNative(NBTTagCompound tag) {
            switch (type) {
                case BOOLEAN: return SemanticValue.bool(tag.getBoolean(nativeKey));
                case TEXT: return SemanticValue.text(tag.getString(nativeKey));
                case INT: return SemanticValue.intValue(tag.getInteger(nativeKey));
                default: throw new AssertionError(type);
            }
        }

        void writeNative(NBTTagCompound tag, SemanticValue state) {
            switch (type) {
                case BOOLEAN:
                    if (SemanticFields.get(state, formal) != null)
                        tag.setBoolean(nativeKey, SemanticFields.flag(state, formal));
                    break;
                case TEXT:
                    String value = SemanticFields.text(state, formal);
                    if (value != null) tag.setString(nativeKey, value);
                    break;
                case INT:
                    if (SemanticFields.get(state, formal) != null)
                        tag.setInteger(nativeKey, SemanticFields.integer(state, formal, intFallback));
                    break;
                default: throw new AssertionError(type);
            }
        }
    }

    public static void write(NBTTagCompound tag, SemanticValue state) {
        for (Field field : Field.values()) field.writeNative(tag, state);
    }
}
