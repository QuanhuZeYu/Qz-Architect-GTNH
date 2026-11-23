package club.heiqi.qz_architect.gtnh.forge.content;

import static club.heiqi.qz_architect.gtnh.forge.content.GregTechAbi.*;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.NBTTagCompound;
import club.heiqi.qz_architect.core.content.SemanticFields;
import club.heiqi.qz_architect.core.content.SemanticValue;
import club.heiqi.qz_architect.gtnh.content.gregtech.GregTechBeamResourceProfile;
import club.heiqi.qz_architect.platform.forge.content.ForgeSemanticNbt;

/** 束流资产只读事实；所有原始typed证据先交付，冷态资格另判。 */
final class GregTechBeamResourceFacts {
    private static final String[] PARTICLE={"energy","rate","particleId","focus","iniParticleEnergy","iniParticleRate","iniParticleId","iniParticleFocus"};
    private static final String[] RECIPE={"currentRecipeCurrentAmountA","currentRecipeCurrentAmountB","currentRecipeMaxAmountA","currentRecipeMaxAmountB","currentRecipeParticleIDA","currentRecipeParticleIDB"};
    final GregTechBeamControllerFacts.Source source;
    final Field cached,initial,buffer; final Method getBuffer;
    final Field values; final Object[] particleTable; final Method particleId; final Set<String> valueRoots=new LinkedHashSet<>();
    GregTechBeamResourceFacts(GregTechBeamControllerFacts.Source source) throws ReflectiveOperationException,IOException {
        this.source=source; Class<?> type=source.type;
        method(type,"loadNBTData",source.kind.type,void.class,NBTTagCompound.class);
        field(type,"mMaxProgresstime",GregTechBeamControllerFacts.MULTI,int.class); field(type,"mProgresstime",GregTechBeamControllerFacts.MULTI,int.class);
        if(source.kind==GregTechBeamControllerFacts.Kind.COLLIDER) {
            Class<?> beam=nativeClass("gtnhlanth.common.beamline.BeamInformation");
            cached=GregTechBeamControllerFacts.publicField(type,"cachedOutputParticle",beam); initial=GregTechBeamControllerFacts.publicField(type,"initialParticleInfo",beam);
            GregTechBeamControllerFacts.publicField(type,"boostActive",int.class); GregTechBeamControllerFacts.publicField(type,"accelerationCycleCounter",int.class);
        } else { cached=initial=null; }
        if(source.kind==GregTechBeamControllerFacts.Kind.CRAFTER) {
            Class<?> map=nativeClass("it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap"); buffer=GregTechBeamControllerFacts.publicField(type,"bufferMap",map);
            getBuffer=method(type,"getBufferMap",source.kind.type,map);
            privateField(type,"bufferMapInitialized",boolean.class); for(String root:RECIPE) privateField(type,root,int.class);
            String particle="gtnhlanth.common.beamline.Particle"; Class<?> p=nativeClass(particle);
            values=staticField(p,"VALUES",particle,nativeClass("[L"+particle+";")); particleId=method(p,"getId",particle,int.class);
            if(!Modifier.isFinal(values.getModifiers())) throw gap("Particle.VALUES不再final");
            Object[] table=(Object[])read(values,null); if(table==null||table.length==0) throw gap("粒子表缺席"); particleTable=table.clone();
            for(Object item:table) if(item==null||!valueRoots.add("VALUE"+call(particleId,item))) throw gap("粒子ID表含空或重复");
        } else { buffer=null; getBuffer=null; values=null; particleTable=null; particleId=null; }
        if(source.kind==GregTechBeamControllerFacts.Kind.STABILIZER) {
            privateField(type,"storedParticleID",int.class); privateField(type,"storedBeamEnergy",float.class);
            privateField(type,"cumulativeBeamRate",int.class); privateField(type,"storedBeamFocus",float.class);
        }
    }
    private static Field privateField(Class<?> type,String name,Class<?> expected) throws ReflectiveOperationException,IOException {
        Field f=type.getDeclaredField(name); int flags=f.getModifiers();
        if(f.getType()!=expected||!Modifier.isPrivate(flags)||Modifier.isStatic(flags)||Modifier.isFinal(flags)) throw gap("只读资产字段变化："+name);
        f.setAccessible(true); return f;
    }
    static boolean root(String name) { return GregTechBeamResourceProfile.ROOTS.contains(name)||name.startsWith("VALUE")||name.startsWith("mOutputItem")||name.startsWith("mOutputFluid"); }
    static NBTTagCompound evidence(NBTTagCompound raw) {
        NBTTagCompound copy=new NBTTagCompound(); for(Object key:raw.func_150296_c()) if(root((String)key)) copy.setTag((String)key,raw.getTag((String)key).copy()); return copy;
    }
    static SemanticValue resource(NBTTagCompound raw) throws IOException { if(raw==null) throw gap("来源缺席"); return GregTechBeamResourceProfile.resources(ForgeSemanticNbt.project(evidence(raw))); }
    SemanticValue project(NBTTagCompound raw) throws IOException {
        if(raw==null) throw gap("来源缺席"); NBTTagCompound projected=evidence(raw);
        if(source.kind==GregTechBeamControllerFacts.Kind.CRAFTER) {
            try { requireCold(raw); }
            catch(IOException notCold) { return resource(raw); } // 有权益、坏类型及未知粒子ID仍交完整typed证据。
            // 原生构造是空Map/false；首次tick只按固定Particle.VALUES填INT0并置true。
            // 两者没有粒子权益，仅消去副本中的初始化布局，原BYTE与各VALUE仍由properties保留。
            projected.removeTag("bufferMapInitialized");
            for(String key:valueRoots) projected.removeTag(key);
        }
        return GregTechBeamResourceProfile.resources(ForgeSemanticNbt.project(projected));
    }
    private void particles() throws IOException {
        if(values==null) return; Object[] current=(Object[])read(values,null);
        if(current==null||current.length!=particleTable.length) throw gap("固定粒子表变化");
        Set<String> actual=new LinkedHashSet<>(); for(int i=0;i<current.length;i++) { if(current[i]!=particleTable[i]) throw gap("固定粒子成员变化"); actual.add("VALUE"+call(particleId,current[i])); }
        if(!actual.equals(valueRoots)) throw gap("固定粒子ID变化");
    }
    NBTTagCompound snapshot(Object meta) throws IOException {
        return evidence(source.resourceSnapshot(meta));
    }
    void requireColdLive(Object meta) throws IOException {
        requireCold(snapshot(meta));
        if(cached!=null&&(read(cached,meta)!=null||read(initial,meta)!=null)) throw gap("现场仍持有已付粒子对象");
        if(buffer!=null) {
            Object map=read(buffer,meta); if(!(map instanceof Map)||call(getBuffer,meta)!=map) throw gap("现场bufferMap布局或引用变化");
            for(Map.Entry<?,?> entry:((Map<?,?>)map).entrySet()) if(!(entry.getKey() instanceof Integer)||!valueRoots.contains("VALUE"+entry.getKey())||!(entry.getValue() instanceof Integer)||((Integer)entry.getValue())!=0) throw gap("现场完整粒子缓冲非零或含未知ID");
        }
    }
    void requireCold(NBTTagCompound raw) throws IOException {
        particles(); zeroInt(raw,"mMaxProgresstime"); zeroInt(raw,"mProgresstime");
        if(raw.hasKey("mActive")&&(!raw.hasKey("mActive",1)||raw.getBoolean("mActive"))) throw gap("活动运行状态不能重装");
        if(source.kind==GregTechBeamControllerFacts.Kind.COLLIDER) {
            // 任一粒子根存在即保留；不把四个零根伪装成null对象，也不吞掉不完整坏档。
            for(String key:PARTICLE) if(raw.hasKey(key)) throw gap("完整/部分已付粒子证据需要原机保留");
            zeroInt(raw,"boostActive"); zeroInt(raw,"accelerationCycleCounter");
        } else if(source.kind==GregTechBeamControllerFacts.Kind.CRAFTER) {
            for(String key:RECIPE) zeroInt(raw,key);
            if(raw.hasKey("bufferMapInitialized")&&!raw.hasKey("bufferMapInitialized",1)) throw gap("缓冲初始化标识需要BYTE");
            // fresh空Map与首次tick按Particle.VALUES补齐的全0Map都没有粒子权益。
            for(Object key:raw.func_150296_c()) if(((String)key).startsWith("VALUE")) { if(!valueRoots.contains(key)) throw gap("未知粒子ID原根已保留"); zeroInt(raw,(String)key); }
        } else {
            zeroInt(raw,"cumulativeBeamRate"); zeroInt(raw,"storedParticleID"); zeroFloat(raw,"storedBeamEnergy"); zeroFloat(raw,"storedBeamFocus");
            // 输出会把rate减0但保留元数据。本版只恢复构造空态；已排空的历史元数据仍保原段并gap。
        }
        for(Object key:raw.func_150296_c()) {
            String name=(String)key;
            if(name.equals("mOutputItemsLength")||name.equals("mOutputFluidsLength")) zeroInt(raw,name);
            else if(name.startsWith("mOutputItem")||name.startsWith("mOutputFluid")) throw gap("待产物完整原根已保留");
        }
    }
    void requireTarget(SemanticValue state) throws IOException {
        SemanticValue resource=SemanticFields.get(SemanticFields.get(state,"resources"),GregTechBeamResourceProfile.KEY);
        if(resource==null) throw gap("目标缺少完整束流typed资源"); NBTTagCompound raw=ForgeSemanticNbt.compound(resource);
        if(!resource.equals(ForgeSemanticNbt.project(raw))) throw gap("目标束流资源不能无损往返");
        for(Object key:raw.func_150296_c()) if(!root((String)key)) throw gap("束流资源段存在未知根"); requireCold(raw);
        SemanticValue properties=SemanticFields.get(state,"properties"); if(properties!=null) requireCold(evidence(ForgeSemanticNbt.compound(properties)));
    }
    private static void zeroInt(NBTTagCompound raw,String root) throws IOException { if(raw.hasKey(root)&&(!raw.hasKey(root,3)||raw.getInteger(root)!=0)) throw gap("非零/负值或坏类型资产已保留："+root); }
    private static void zeroFloat(NBTTagCompound raw,String root) throws IOException { if(raw.hasKey(root)&&(!raw.hasKey(root,5)||Float.floatToRawIntBits(raw.getFloat(root))!=0)) throw gap("非默认或NaN浮点资产已保留："+root); }
    private static IOException gap(String message) { return GregTechBeamControllerFacts.gap(message); }
}
