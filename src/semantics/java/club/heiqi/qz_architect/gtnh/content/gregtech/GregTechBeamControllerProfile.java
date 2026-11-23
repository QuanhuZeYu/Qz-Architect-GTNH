package club.heiqi.qz_architect.gtnh.content.gregtech;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;

/** 束流控制器的公开GUI输入；工作模式由既有MachineMode独占。 */
public final class GregTechBeamControllerProfile implements GregTechInvariantProfile {
    public static final String ID="gregtech:beam_controller";
    public static final GregTechBeamControllerProfile INSTANCE=new GregTechBeamControllerProfile();
    public static final Set<String> COLLIDER=keys("boostMode","playerBeamEnergy","playerAccelCycles","calcInputBeamEnergyeV","calcInputBeamRate","calcTargetBeamEnergyeV","calcNumCycles","calcBoostMode","probTableCollisionEnergyeV");
    public static final Set<String> STABILIZER=keys("playerTargetBeamRate");
    private static final Set<String> ROOTS;
    static { Set<String> all=new LinkedHashSet<>(COLLIDER); all.addAll(STABILIZER); ROOTS=Collections.unmodifiableSet(all); }
    private GregTechBeamControllerProfile() {}
    private static Set<String> keys(String... keys) { return Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(keys))); }
    @Override public long maximumInterpretationBytes() { return 0; }
    @Override public Set<String> sourceFields() { return ROOTS; }
    @Override public String validate(SemanticValue value) {
        if(value==null||value.type!=SemanticValue.Type.PROPERTIES) return "束流配置需要compound";
        Set<String> roots=value.propertyValues().keySet();
        if(!roots.equals(COLLIDER)&&!roots.equals(STABILIZER)) return "束流配置须完整持有所属型号的全部GUI输入";
        for(String root:roots) {
            SemanticValue field=SemanticFields.get(value,root);
            boolean decimal=root.contains("Energy")||root.contains("EnergyeV");
            if(decimal) {
                if(field.type!=SemanticValue.Type.DOUBLE) return root+"需要DOUBLE";
                double n=Double.longBitsToDouble(field.bits());
                // numbersLong的上界转double后为2^63；0覆盖未编辑构造/旧缺键load默认。
                if(!Double.isFinite(n)||n<0||n>(double)Long.MAX_VALUE) return root+"超出有限GUI能量域";
            } else {
                if(field.type!=SemanticValue.Type.INT||field.bits()<Integer.MIN_VALUE||field.bits()>Integer.MAX_VALUE) return root+"需要signed INT";
                int n=(int)field.bits();
                if((root.equals("boostMode")||root.equals("calcBoostMode"))&&(n<0||n>2)) return "束流boost模式需要0..2";
                if(root.equals("playerTargetBeamRate")&&n<1) return "稳定器目标速率需要1..MAX_INT";
                // cycles与计算器rate仅formatAsInteger，生产GUI没有额外正值边界。
            }
        }
        return "";
    }
    @Override public String validate(SemanticValue value,SemanticValue state) {
        String problem=validate(value); if(!problem.isEmpty()) return problem;
        String machine=SemanticFields.text(state,"machine");
        return value.propertyValues().keySet().equals(COLLIDER)?("multimachine.large-hadron-collider".equals(machine)?"":"碰撞机配置型号不符"):("multimachine.beam-stabilizer".equals(machine)?"":"稳定器配置型号不符");
    }
}
