package club.heiqi.qz_architect.gtnh.content.gregtech;

import club.heiqi.qz_architect.core.content.SemanticValue;

/** 包内按记录报价，与是否只有资源职责分离；配置与资源 owner 均可声明实际负载副本。 */
interface RecordWorkspaceProfile {
    /** 事前只读原语义形状，覆盖完整纯回调额外工作区及保留输出；-1保留未知能力回退。 */
    default long interpretationWorkspaceBytes(SemanticValue state) { return -1; }
}
