# F2 R1.1 需求 → 生产代码追踪矩阵

**任务:** `FISH_MASK_F2_R1_1_DEFECT_CLOSURE_AND_FINAL_VISUAL`
**开发基线:** `2c625a572cfc1b60c7908691c04de3dfb2240d57`（本地 ahead 1）
**远端 Main:** `130cac48e6f5b1097a0102ac1d26365bd87012dc`
**前置 Actions:** `47789741773` = `failure`（head `130cac4`）

## 一、追踪原则

本矩阵把交接书（Stage 04–05 Waterlight × Orb Energy Release × Fish Seeking × Contour Integration）
的冻结视觉需求映射到**唯一生产 Renderer**（`Tab2WaterWorldSceneRenderer`）的真实代码路径。
状态只认三类事实：生产源码存在 + 运行时回执可观测 + 测试/契约断言。类名或资源声明不算证据。

## 二、事件因果链 → 代码

| 事件 | 生产代码 | 状态 |
|---|---|---|
| `ORB_RELEASE` | `TaskEnergyGeometry.orbSurfacePointPx` / `evaluateEmissionBlendedPx`；`TaskEnergyRibbonRenderer` 粒子同源 | 源码存在；**P0-3 方向缺陷待修** |
| `PHOTO_CONTACT` | `OrbFluidVolumeRenderer` → `PhotoTextureRenderer` 折射快照 | R1 已实现 |
| `PERIMETER_ACTIVATION` | `PerimeterIndependentMeshBuilder.build()` → `PerimeterWaterLightRenderer.rebuildStripsIfNeeded()` | R1 已实现；EBO 拓扑在 2c625a5 修复 |
| `PERIMETER_COMPLETE` | `EnergyFlowReceipts.PerimeterFlowSequenceReceipt` | 已实现，131 测试通过 |
| `FISH_SEEK` | `FishEnergyBranchGeometry.cubic` → `FishEnergyBranchRenderer.draw` 三层 | 源码存在；**P1-2 Glow 门禁漏检待修** |
| `FISH_ARRIVAL` | `isValidFishEnergyBranchArrivalReceipt`，anchor ≤0.5px | 已实现 |
| `CONTOUR_GROWTH` / `CONTOUR_STABLE` | `ContourClosureTest` / `ContourStabilityTracker` | 已实现 |

## 三、视觉层次 → 代码

| 需求 | 生产资产/层 | 生产代码 | 状态 |
|---|---|---|---|
| L1 冰蓝透明主水体 + 真实横截面 | B02 | `PerimeterIndependentMeshBuilder`（5 采样点 / 22 floats）+ `TaskWaterLightShaders.PERIMETER_RIBBON_FRAG` | 2c625a5 修 EBO + B14 光学 |
| L2 翡翠绿薄纱 | B04/B06 | 同上 stripe layerKind=1 | 已接线 |
| L3 香槟金能量丝 | B05/B07 | 同上 layerKind=2 | 已接线 |
| L4 水滴/晶体高光 | B11/B12 | `TaskWaterLightShaders.TASK_SPARKLE_FRAG` | 已接线 |
| 左右独立次级水带贴边 | B03/B04 | `PerimeterIndependentMeshBuilder` edge-hug | 2c625a5 修复 |
| Flow Map / Normal Map / Coverage / LUT | B13/B14/B15/B17 | `PerimeterWaterLightRenderer` uniform 门禁 | 已接线；B15 零覆盖硬约束 |
| 寻鱼光丝三层（水体→辉光→金核） | — | `FishEnergyBranchRenderer` layer 0/2/1 | 三层已 Draw；**P1-2 缺强制门禁** |

## 四、验收序列 → 证据

| KF | 视觉语义 | 截图 key | 验证脚本断言 |
|---|---|---|---|
| KF01 | Orb 苏醒与释放 | `KF01_ORB_CONTACT` | layout / background match |
| KF02 | 照片接触与水体扩散 | `KF02_PERIMETER_COMPLETE` | perimeter coverage / local contrast |
| KF03 | 外围完整传播与循环 | `KF03_A_FLOW_1..3` | perimeter motion |
| KF04 | 外围分流与寻鱼 | `KF03_B_BRANCH_ACTIVE` / `KF04_BRANCH_ARRIVAL` | branch geometry / layerDrawCalls |
| KF05 | 鱼体定位与轮廓生长 | `C25/C50/C75/C100_DRAW_PROGRESS` | contour progress pixels |
| KF06 | 完成稳定态 | `S01_STABILITY_1000MS` / `R01` / `R02` | species reveal / result handoff |

## 五、本轮 R1.1 修复清单（交接书第十一节）

| 编号 | 缺陷 | 生产代码位置 | 修复动作 | 状态 |
|---|---|---|---|---|
| P0-1 | Mesh 单一 Triangle Strip | `PerimeterIndependentMeshBuilder` | 已在 2c625a5 修 EBO + GL_TRIANGLES | 已完成（基线内） |
| P0-2 | B03/B04 未贴边 | `PerimeterIndependentMeshBuilder` edge-hug | 已在 2c625a5 修 | 已完成（基线内） |
| P0-3 | Orb 释放方向相反 | `TaskEnergyGeometry.orbSurfacePointPx:242` | `poleAngleDeg` 由 `(1-s)` 改为 `s`，顶部向外侧释放 | **本轮修复** |
| P1-1 | 光学 Shader 未参与片段色 | `TaskWaterLightShaders` | 已在 2c625a5 修真实 B14 光学 | 已完成（基线内） |
| P1-2 | Energy Glow 门禁漏检 | 三处 `REQUIRED_*_LAYERS` + 验证脚本 | 三处加入 `energy_glow` 强制校验 | **本轮修复** |
| P1-3 | 旧参考图依赖 | `verify_api36_visual_evidence.py` | 接入两张冻结参考图 + SHA256 + Overlay | **本轮修复** |

## 六、诚实边界

- 本轮不改动画总时长、不改事件顺序、不改资源路径职责、不改识鱼/分类/Result 链路。
- 沙箱无真机 GPU：所有像素级验收数据来自既有 API36 llvmpipe 证据，真机项标注待验，不以 Draw Call / 单测 PASS 冒充视觉 PASS。
