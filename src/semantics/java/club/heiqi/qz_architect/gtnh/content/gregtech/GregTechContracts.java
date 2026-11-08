package club.heiqi.qz_architect.gtnh.content.gregtech;

/**
 * GT 单方块机器契约以注册构造名表达身份。
 * machine TEXT 在 getMetaName 唯一时保持原注册构造名；重名时使用 canonicalName@MetaTileEntityIDs 枚举常量名的小写（Locale.ROOT）。
 * facing/main_facing TEXT 使用 down/up/north/south/west/east。
 * work_allowed、auto_output_items、auto_output_fluids、input_from_output_side BOOLEAN 都只在来源明确存在时保存。
 * 两种朝向和工作许可来自 BaseMetaTileEntity/MTEBasicMachine 的实际持久化定义。
 * inventory 记录完整整数槽位，resources 持有正式流体与能源，properties 保留来源。
 * 清除、保留与安装由所属用途固定的能力负责。
 */
public final class GregTechContracts {

    public static final String BASIC_MACHINE = "gregtech:basic_machine";
    public static final String META_TILE = "gregtech:meta_tile";
    public static final String META_PIPE = "gregtech:meta_pipe";

    private GregTechContracts() {}
}
