# 1.21.1 弹匣容量兼容修复（TAA 1.4.9 工作树）

本轮只修改 NeoForge 1.21.1 TAA 工程，目标是让 TAA 自身的服务端装填、HUD、属性面板共用同一容量口径，并把外部模组对 TaCZ 容量 getter 的修正只消费一次。

## 依赖与目标字节码（实际 JAR 核实）

- TaCZ：`curse.maven:timeless-and-classics-zero-1028108:9454361`（1.2.0 发布版）。
  - `AttachmentDataUtils.getAmmoCountWithAttachment(ItemStack, GunData)I` 内有两个 `GunData.getAmmoAmount()I` 调用点（`ordinal = 0/1`）和一个 `GunData.getExtendedMagAmmoAmount()[I` 调用点。
  - `ModernKineticGunScriptAPI` 的 `shootOnce`、`handleShootHeat`、`getHeatMax`、`getOverheatTime`、`getCoolingDelay`、`calcHeatReduction`、`getNeededAmmoAmount`、`getMaxAmmoCount`、`putAmmoInMagazine` 均为可 `@WrapMethod` 的实例方法。
  - `ModernKineticGunItem` 的 `startReload`、`tickReload`、`tickHeat`、`inventoryTick`、`melee`；`AbstractGunItem` 的 `canReload`、`dropAllAmmo`；`GunData.getShootInterval` 均存在且签名与原注入器一致。
  - `GunHudOverlay` 1.2.0 的缓存方法是四参 `handleCacheCount(LocalPlayer, ItemStack, GunData, IGun)V`；`render` 内只有一个 `DecimalFormat.format(D)` 调用（百分比分支），普通模式是 `format(J)`。
- GunsmithLib：`curse.maven:gunsmith-lib-1264058:8633626`（compileOnly）。
  - `mod/chloeprime/gunsmithlib/common/internal/MagicReloadImpl.class` 中存在 `magicReload(LivingEntity, ItemStack, int, boolean)I`。
  - 普通分支（`allowOverflow == false`）先调用 `AttachmentDataUtils.getAmmoCountWithAttachment` 截断需求，再调用 `extractAmmo`；overflow 分支直接使用传入数量，不读容量 getter。
  - 该 JAR 的 `MixinAttachmentDataUtils` 用 `@ModifyReturnValue` 修正容量 getter 返回值。实际 JAR 的 HUD mixin 仍引用旧版五参 `handleCacheCount`，因此本项目不假设它在官方 1.2.0 上生效，也不对它写入。

## 新口径与公共 API

`AmmoCapacityHelper` 新增：

- `getEffectiveCapacity(ItemStack gunItem, GunData gunData, LivingEntity shooter)` / `getEffectiveCapacity(ItemStack, LivingEntity)`：显式 shooter + gunStack 的唯一有效容量入口。压入显式 shooter 后调用真实 TaCZ 容量 getter 一次，得到 `EXTERNAL(TAA(native))`。
- `resolveExternalCapacity(ItemStack, GunData)`：穿透 TAA 自身修正，读取原生容量 + 外部模组返回值修正，不含 TAA 属性。
- `applyNativeCapacity` / `applyNativeCapacityTable`：仅供 Mixin 在 TaCZ 原生取值点使用；扩容表返回克隆数组，逐项施加同一倍率，不原地改写 `GunData` 共享数组，重复查询不会累乘。

顺序不依赖 Mixin priority：TAA 用 `@WrapOperation` 位于 `getAmmoCountWithAttachment` 方法体内部的原生取数点，外部 GunsmithLib / 附魔扩容等 `@ModifyReturnValue` 只包裹该方法的最终返回值；无论外部注入先应用还是后应用，结果结构上都是外部修正包在 TAA 属性结果之外。不保证与替换同一原生 `INVOKE` 的第三方 `@Redirect`（例如另一加载器上的 Arcana 类实现）自动兼容；本轮 NeoForge 实际依赖只核对了上述 GunsmithLib。

KubeJS `PROPERTY_DISPLAY` 的 CLIENT 事件不再被新容量链调用；`KubeJSEventHelper.postAndGetDisplayValue` 也改为只在逻辑客户端线程投递，服务端线程直接返回原值。

旧公共 API 保留且行为不变，并标记 `@Deprecated` 供迁移：

- `resolveBaseCapacity`：旧的原生公式手算。
- `applyCapacity(original, gunItem, shooter)`：旧的属性 + GunsmithLib + KubeJS 兼容链。
- `computeFinalAmmoCapacity(...)`：旧的 GunsmithLib + KubeJS 兼容链。

TAA 自身的容量 Mixin、HUD、面板不再调用旧三方法；TCCLib / TaczCurios 等自有项目后续应迁到 `getEffectiveCapacity`。

## GunsmithLib 普通 magicReload

新增独立可选配置 `taa.gunsmithlib.mixins.json`（`required: false`），由 `GunsmithLibMixinPlugin` 在 Mixin 配置阶段用 `LoadingModList` 判断 `gunsmithlib` 是否存在，不加载目标类或客户端类。存在时 `MagicReloadMixin` 对已核实签名的 boolean overload 使用 `@WrapMethod + try/finally` 压入显式 shooter，使普通分支读取到 TAA 有效容量并在扣备弹前截断；`require = 0` 让未来签名变化退化为不施加该适配而非硬崩。显式 `ALLOW_OVERFLOW`、varargs overflow 计算、dummy/能力供弹与闭膛逻辑均未重写。

## HUD 与 Z 面板

- HUD `handleCacheCount` 用 `@WrapMethod + try/finally` 提供本地玩家上下文；`render` 开头仅在原版会显示 HUD 时（`GUN_HUD_ENABLE`、`IClientPlayerGunOperator`、非旁观、有效枪数据与显示）按 TaCZ 原生 50ms 节流提前调用 `handleCacheCount`，并每帧单独更新有效容量上限；**不调用 `resetTimestamp()`，不每帧清空 TaCZ 备弹缓存**。之后原方法格式化文字时使用本帧上限；备弹缓存仍按 TaCZ 自己的节流更新。
- 百分比统一为总弹数/总容量：分子仍是 TaCZ 原有的 `当前弹匣 + 膛内弹`，分母改为 `有效弹匣容量 + 膛内弹`（仅闭膛/手动枪且膛内有弹时 +1），与 tooltip 的“当前+膛内 / 最大+膛内”一致。纯弹匣百分比会出现满弹匣 10 + 膛内 1 显示 11/10=110% 的口径冲突；新口径显示 11/(10+1)=100%，真实超装（例如弹匣实际 11）仍会超过 100%。背包直读（`INVENTORY`）百分比不属于该语义，原样沿用 TaCZ 的 `originalRatio`。
- Z 面板（`GunPropertyDiagrams.draw`）用 `@WrapMethod + try/finally` 同时维护本地玩家上下文与主数字展示缓存；弹匣上限改由面板内真实容量 getter 返回（走统一链），只有主数字 `GunData.getAmmoAmount()` 仍用展示值，并通过 raw-base 作用域防止它混入原生容量计算。

## 可靠的上下文作用域

所有原 `HEAD/RETURN @Inject` 的 ShooterContext 压栈/弹栈改为 MixinExtras `@WrapMethod + try/finally`：`AbstractGunItem`、`ModernKineticGunItem`（reload/tickHeat/inventoryTick/melee）、`AttachmentPropertyManager.postChangeEvent`、`ModernKineticGunScriptAPI` 的九个入口、`GunData.getShootInterval`、客户端 HUD 缓存、tooltip `getText`、动画 `getMaxAmmoCount`、面板 `draw`。其他模组取消、提前返回或抛异常不会再导致实体上下文泄漏。未对 `setCurrentAmmoCount` 做无条件上限钳制。

## 验证与未覆盖

已执行：

- `mc_gradle build`：`BUILD SUCCESSFUL`，产物 `build/libs/taa-1.4.9-1.21.1.jar`。
- 实际依赖 JAR 的 `javap -p -c -l` 核对上述方法、调用点、描述符与 GunsmithLib Mixin 目标。
- 编译后 JAR 的 `javap -p -v` 核对 `WrapOperation` 目标 `getAmmoAmount()I` ordinal 0/1、`getExtendedMagAmmoAmount()[I`、HUD `format(D)` 及可选配置内容。
- `text-check.mjs` 校验全部 19 个源码/资源改动文件及本说明：无 BOM、UTF-8、LF，0 处不合规。

未执行（需下一轮实机/专用服务端验证）：

- 未启动游戏，因此尚未在运行时观察 Mixin 实际应用日志与游戏内 UI；编译成功不等于已完成 Mixin 运行时织入验证。
- 未实测 GunsmithLib 存在/缺席两条启动路径、显式 overflow、极端属性与真实超装的实机行为。
- 其他直属 `getAmmoCountWithAttachment` 但不带 shooter 上下文且未接入 TAA/适配器的第三方补弹仍可能绕过上限；本轮只覆盖 TAA 正常路径与 GunsmithLib 普通 magicReload。
- 未改 CK、TaczCurios、TCCLib 或其他工程。
