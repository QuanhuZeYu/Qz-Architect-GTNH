package club.heiqi.qz_architect.gtnh.forge.content;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Set;

/** 固定用途的配置维度与原生重载职责；执行顺序仍归既有宿主入口。 */
public final class GregTechConfiguration {
    private GregTechConfiguration() {}
    public enum Role { EXISTING_LOAD, RESTORE_PLACEMENT, RESTORE_FINAL }

    public static final class Declaration {
        public final Set<String> profileIds, commonFields;
        public final boolean permitsEmptyCarrier;
        public final Set<Role> reloadRoles;
        public Declaration(Collection<String> profileIds, Collection<String> commonFields, boolean permitsEmptyCarrier, Collection<Role> reloadRoles) {
            this.profileIds = names(profileIds);
            this.commonFields = names(commonFields);
            for (String field : this.commonFields)
                if (!java.util.Arrays.asList("facing", "color", "work_allowed").contains(field))
                    throw new IllegalArgumentException("GT共同配置维度不受支持：" + field);
            this.permitsEmptyCarrier = permitsEmptyCarrier;
            EnumSet<Role> roles = EnumSet.noneOf(Role.class);
            roles.addAll(java.util.Objects.requireNonNull(reloadRoles));
            this.reloadRoles = Collections.unmodifiableSet(roles);
        }
        /** 替换能力覆盖必需维度和角色；空载体资格属于同一合同，保持精确相等。 */
        boolean satisfies(Declaration required) {
            return profileIds.containsAll(required.profileIds) && commonFields.containsAll(required.commonFields)
                && permitsEmptyCarrier == required.permitsEmptyCarrier && reloadRoles.containsAll(required.reloadRoles);
        }
        private static Set<String> names(Collection<String> values) {
            Set<String> result = new LinkedHashSet<>();
            for (String value : java.util.Objects.requireNonNull(values)) {
                if (value == null || value.isEmpty()) throw new IllegalArgumentException("GT配置声明名称为空");
                result.add(value);
            }
            return Collections.unmodifiableSet(result);
        }
    }
}
