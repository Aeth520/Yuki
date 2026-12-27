# 检查一览

本页列出全部 248 项检查，按域和子域分组。表里的名字就是 `@CheckData(name=...)`，也是配置文件里的键名和 `punishments` 中 `checks:` 的匹配名。除了 `PacketOrder`（对应类 `PacketPostOrder`），其余都和类名一致。

**装上不等于全在跑。** 这 248 项里有 100 项标记了 `experimental = true`；其余 148 项里又有 20 项没有被 `punishments.yml` 的任何惩罚组引用。两项条件互相独立：未被惩罚组引用的检查（共 32 项，其中 12 项同时也是实验性检查）需要先被惩罚组引用；实验性检查还要求 `function.experimental: true`，或者更推荐地，把检查名单独写进 `function.experimental-checks: ["RotationModelInference"]`（精确匹配、不区分大小写，仍须被惩罚组引用）。两项都满足才会真正参与判定，所以默认配置下实际启用的是 **128 项**。完整名单和逐项触发方式见 [云服务器实测清单](../云服务器实测清单.md)；首轮按优先级排列的实测步骤与反馈格式见 [首轮实测清单](../首轮实测清单.md)。

26.12 新加入的移动预测检查 `Phase` 还没有经过真实客户端与服务端版本的实测，已标为 experimental、默认关闭；验证时用 `function.experimental-checks: ["Phase"]` 单项放行。

> 检查的运行机制、`@CheckData` 注解和注册流程见 [检查系统](04-check-system.md)；告警与惩罚配置见 [惩罚与告警](09-punishment-alerts.md)。

26.12 新加入的移动预测检查 `Phase` 还没有经过真实客户端与服务端版本的实测，已标为 experimental、默认关闭；验证时用 `function.experimental-checks: ["Phase"]` 单项放行。

### 移动 31 项

| 分组 | 数量 | 检查 |
|------|------|------|
| 鞘翅 | 11 | `ElytraFlying`、`ElytraFrequency`、`ElytraGlideState`、`ElytraGround`、`ElytraLevitation`、`ElytraMotionChange`、`ElytraNoItem`、`ElytraNoJump`、`ElytraPitchDown`、`ElytraVehicle`、`ElytraWater` |
| 无减速 | 7 | `NoSlowBlindness`、`NoSlowBlocking`、`NoSlowExploit`、`NoSlowSneak`、`NoSlowSneakWalk`、`NoSlowUseItem`、`NoSlowWeb` |
| 疾跑 | 4 | `SprintBlindness`、`SprintGliding`、`SprintWall`、`SprintWater` |
| 载具 | 4 | `VehicleFlyDrift`、`VehicleFlyMotion`、`VehicleNoSaddle`、`VehicleSaddleState` |
| 地面 | 3 | `GroundMath`、`GroundNoFall`、`GroundStats` |
| 移动验证 | 2 | `MovementValidation`、`Phase` |

### 战斗 84 项

| 分组 | 数量 | 检查 |
|------|------|------|
| 旋转/瞄准 | 31 | `RotationAngleStall`、`RotationAxisDeviation`、`RotationConsistencyScore`、`RotationDerivativeFlow`、`RotationDivisorRows`、`RotationDualDeviation`、`RotationEntropyDrift`、`RotationEntropySpike`、`RotationFarSnap`、`RotationGcdCollapse`、`RotationGcdRatio`、`RotationGcdShift`、`RotationIntegerRepeat`、`RotationJerkProfile`、`RotationModelInference`、`RotationModuleFusion`、`RotationModuloResidue`、`RotationMouseDelta`、`RotationOutlierDensity`、`RotationOutlierRank`、`RotationPathDeviation`、`RotationPitchAccel`、`RotationPitchFlat`、`RotationSensitivityGrid`、`RotationSnapLock`、`RotationStrategyChain`、`RotationThresholdRatio`、`RotationVariancePolarity`、`RotationYawAccel`、`RotationYawOnly`、`RotationYawPitchRatio` |
| 自动点击 | 19 | `ClickerAverageInterval`、`ClickerAverageSpread`、`ClickerBadRandom`、`ClickerConsistency`、`ClickerCpsLimit`、`ClickerDeviation`、`ClickerDuplicateInterval`、`ClickerFlyingSample`、`ClickerKurtosis`、`ClickerLowDeviation`、`ClickerNegativeInterval`、`ClickerNoRandom`、`ClickerOscillation`、`ClickerPoorRandom`、`ClickerRatioConsistency`、`ClickerRepeatPattern`、`ClickerSqrtFlow`、`ClickerStdConsistency`、`ClickerTickMismatch` |
| 杀戮光环 | 13 | `AttackAcceleration`、`AttackClickDelay`、`AttackEntityAction`、`AttackFrequency`、`AttackLatencyPattern`、`AttackNoSwing`、`AttackPacketLoss`、`AttackPingSkew`、`AttackProtocolOrder`、`HitAccuracy`、`MultiTargetAttack`、`SprintAttackState`、`TargetLockAngle` |
| 自动格挡 | 10 | `AttackOrderConflict`、`AutoblockTickChange`、`BlockActionOrder`、`BlockInteractWhileUse`、`BlockPlacementOrder`、`DiggingAttack`、`DiggingWhileEntity`、`InteractOrder`、`UseItemAttack`、`UseItemMultiAction` |
| 攻击距离 | 5 | `ReachDistance`、`ReachEntity`、`ReachEntityRange`、`ReachMiss`、`ReachRaytrace` |
| 击退 | 6 | `VelocityExplosion`、`VelocityHorizontal`、`VelocityIgnore`、`VelocityJumpReset`、`VelocityMotionDrift`、`VelocitySpoof` |

### 玩家 127 项

| 分组 | 数量 | 检查 |
|------|------|------|
| 异常数据包 | 26 | `PacketActionConflict`、`PacketActionFlood`、`PacketEmptyUseItem`、`PacketEntityExistence`、`PacketEntityTarget`、`PacketInteractSkip`、`PacketInteractSpoof`、`PacketInventoryOrder`、`PacketJumpBoost`、`PacketKeepAliveEcho`、`PacketOffhandSkip`、`PacketOrder`、`PacketRotationRatio`、`PacketSelfInteract`、`PacketSneakState`、`PacketSprintAction`、`PacketTabComplete`、`PacketTransactionBlink`、`PacketTransactionOrder`、`PacketUseItemRotation`、`PacketVerticalDrift`、`PacketWindowOrder`、`SlotChangePacket`、`SlotDuplicate`、`SlotFastSwitch`、`SlotRangeSwitch` |
| 交互/多动作 | 13 | `AirPlacement`、`InteractDigAction`、`InteractRate`、`MultiActionAttackDrop`、`MultiActionAttackInteract`、`MultiActionAttackSwitch`、`MultiActionAttackUse`、`MultiActionMultiAttack`、`MultiActionUsePlace`、`PlaceSpeed`、`TotemSwapLimit`、`TotemSwapOrder`、`TotemSwapPattern` |
| 破坏/放置 | 12 | `BreakAbort`、`BreakActionOrder`、`BreakDelay`、`BreakFaceOrder`、`BreakFluid`、`BreakInstant`、`BreakMulti`、`BreakNoSwing`、`BreakNuker`、`BreakReach`、`BreakSpeed`、`BreakTarget` |
| 背包 | 14 | `InventoryAttack`、`InventoryChestSteal`、`InventoryClickAction`、`InventoryClickButton`、`InventoryClickRate`、`InventoryDig`、`InventoryHeadMove`、`InventoryHeldSlot`、`InventoryJump`、`InventoryMove`、`InventoryMoveClick`、`InventoryPlace`、`InventorySlotAction`、`InventoryUnopened` |
| 崩溃 | 13 | `CrashBook`、`CrashBundle`、`CrashClientSettings`、`CrashCreative`、`CrashLocation`、`CrashNaN`、`CrashPacketSize`、`CrashPayload`、`CrashSequence`、`CrashSign`、`CrashSlot`、`CrashTabComplete`、`CrashWindowClick` |
| 自动搭桥 | 12 | `AnchorCharge`、`ScaffoldAnalysis`、`ScaffoldCursor`、`ScaffoldDirection`、`ScaffoldExpand`、`ScaffoldHitVector`、`ScaffoldMultiPlace`、`ScaffoldPitch`、`ScaffoldPlacement`、`ScaffoldRaytrace`、`ScaffoldReach`、`ScaffoldRotation` |
| 不可能行为 | 12 | `ImpossibleAbilities`、`ImpossibleDigFace`、`ImpossibleGcd`、`ImpossibleInteract`、`ImpossibleMotion`、`ImpossibleMoveId`、`ImpossiblePitch`、`ImpossibleSlot`、`ImpossibleSpectate`、`ImpossibleText`、`ImpossibleUseItem`、`ImpossibleVehicle` |
| 漏洞利用 | 7 | `ExploitAnvilName`、`ExploitBookEdit`、`ExploitChatBypass`、`ExploitDupeReset`、`ExploitLog4j`、`ExploitPaperDupe`、`ExploitTabComplete` |
| 计时器 | 6 | `TimerAverage`、`TimerBalance`、`TimerExploit`、`TimerNegative`、`TimerSlowdown`、`TimerVehicle` |
| 延迟欺骗 | 6 | `PingDelta`、`PingDiff`、`PingKeepAliveDuplicate`、`PingKeepAliveId`、`PingKeepAliveMagic`、`PingMagicValue` |
| 路径寻找 | 4 | `BaritonePitchPredict`、`BaritoneRotationDelta`、`BaritoneRotationDivisor`、`BaritoneSmallRotation` |
| 瞬移同步 | 1 | `BlinkSync` |
| 透视 | 1 | `XRayHeuristic` |

### 杂项 6 项

| 分组 | 数量 | 检查 |
|------|------|------|
| 聊天 | 3 | `ChatFrequency`、`ChatLength`、`CommandFrequency` |
| 刷屏 | 2 | `ClientMessageSpam`、`MessageRepetition` |
| 客户端 | 1 | `ClientPayload` |

