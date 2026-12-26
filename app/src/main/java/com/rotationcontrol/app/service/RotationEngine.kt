package com.rotationcontrol.app.service

import com.rotationcontrol.app.core.RotationMode

/**
 * 服务与无障碍回调之间的轻量共享状态（同进程内使用）。
 */
object RotationEngine {
    /** 最近一次无障碍事件中的前台应用包名。 */
    @Volatile
    var foregroundPackage: String? = null

    /** 正在运行的 [RotationService] 实例，无障碍回调可直接调用。 */
    @Volatile
    var service: RotationService? = null

    /** 供通知与界面查询的当前生效策略。 */
    @Volatile
    var activeMode: RotationMode? = null

    /**
     * 用户在通知栏手动点选的方向：优先于全局 / 按应用 / 电源 / 耳机策略立即生效，
     * 直到前台应用切换、回到本应用，或在 App 内重新选择方向时清除。
     */
    @Volatile
    var manualMode: RotationMode? = null
}
