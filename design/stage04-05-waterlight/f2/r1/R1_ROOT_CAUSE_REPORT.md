# F2 R1 根因分析报告

**Task ID:** `FISH_MASK_F2_R1_HIGH_FIDELITY_PRODUCTION_RENDERING_CLOSURE`
**基线 SHA:** `05916587539fda9ea02d83d717193a94e094bb69`

## 一、审计方法

只通过生产源码确认调用关系，未依据类名或资源声明推断：

- `Tab2WaterWorldSceneRenderer` 为唯一 GLES3 场景宿主，逐帧绘制顺序为 背景 → Orb 体积 → TaskEnergy → 照片 → 折射快照 → 边框水光 L1~L4 → 鱼体分支 → 轮廓。
- `PerimeterWaterLightRenderer.rebuildStripsIfNeeded()` 是全仓唯一调用 `PerimeterIndependentMeshBuilder.build()` 的位置。
- `TaskWaterLightShaders.PERIMETER_RIBBON_VERT/FRAG` 是水光 Mesh 唯一消费方。
- `F2_MESH_GEOMETRY_CONTRACT.json` 提供 `paths[9]` 与 `baseWidthPhotoW`，运行时确实读取。

## 二、已确认根因

### RC-01（P0）横截面退化为单线

`PerimeterIndependentMeshBuilder` 在每个中心线采样点只写出 **2 个顶点**（inner / outer），
对应顶点数组 `samples.size * 2 * FLOATS_PER_VERTEX`。

后果：片段着色器中 `u` 只能在 0 与 1 之间线性插值，`bodyEnv`、`crossSectionFresnel`、
`liquidEdge`、`darkMeniscusRim` 全部塌陷为一条过渡带，无法形成厚度、无法形成内部折射，
最终表现为"规则均匀的浅青色描边"。这是 G11 反复失败的直接几何原因。

**判定依据：** 顶点输出循环仅调用 `putVertex` 两次；`FLOATS_PER_VERTEX = 15`，无厚度/法线/U 之外的横截面字段。

### RC-02（P0）B03/B04 次级水带脱离可见区域

`F2_CROSS_SECTION_CALIBRATION_V2.2.json` 自身记录：

| 资源 | 映射后 X 范围 | 照片边界 | 结论 |
|---|---|---|---|
| B03 | 25.4 – 58.4 px | left = 102.6 px | 完全在照片左侧之外 |
| B04 | 1051.3 – 1070.5 px | right = 1020.6 px | 完全在照片右侧之外 |

次级水带几何存在、Draw 也提交，但落在远离照片的屏幕边缘，视觉贡献被稀释。
这与任务书"不能仅通过继续提高 B03/B04 Alpha 解决"完全吻合。

**判定依据：** 上表由仓库内既有标定文件与 `F2_SIDE_GAP` 测试输出共同确认。

### RC-03（P1）Orb 释放缺少表面脱离

`TaskEnergyGeometry.evaluateCenterlinePx()` 把流线起点固定在 `layout.orbAnchorTopPx`，
粒子也使用同一函数。渲染层因此无法表达"球体表面聚集 → 边缘脱离 → 沿弧线运动"的因果顺序，
只能看到一条从固定点突然出现的能量带。

**判定依据：** 起点为常量 `orbAnchorTopPx`，与球体半径、表面法线无关。

### RC-04（P2）寻鱼光丝缺少中间辉光层

`FishEnergyBranchRenderer` 只有 `water_trace`（layer 0）与 `gold_filament`（layer 1）两层，
第三分支在片段着色器中是未使用的 fallback。任务书要求的三层连续光路（水体 → 辉光 → 金色核心）缺失中间层，
导致光丝细、方向感弱。

## 三、R1 修复方案

| 根因 | 修改对象 | 处理 |
|---|---|---|
| RC-01 | `PerimeterIndependentMeshBuilder` | 每采样点升级为 5 个横截面顶点，u = 0/0.25/0.5/0.75/1，携带 `aCrossSectionU`、`aThicknessPx`、`aSurfaceNormal`、`aOutwardNormal`；`FLOATS_PER_VERTEX` 15 → 22 |
| RC-01 | `PerimeterWaterLightRenderer` | VAO 增加 attribute 7–11 的 `glVertexAttribPointer`，stride 同步为 22 floats |
| RC-01 | `TaskWaterLightShaders` | 顶点着色器读取新 attribute；片段着色器以 `effectiveThickness` 驱动 Beer-Lambert `exp(-sigmaT * d)` 衰减 |
| RC-02 | `PerimeterIndependentMeshBuilder` | `SECONDARY_LEFT/RIGHT` 增加 edge-hug 偏移，把中心线拉回照片边缘侧 |
| RC-03 | `TaskEnergyGeometry` | 新增 `orbSurfacePointPx()` 与 `evaluateEmissionBlendedPx()`，前 16% 路程沿真实球面弧线，smoothstep 混合到 authored 路径 |
| RC-03 | `TaskEnergyRibbonRenderer` | 粒子发射改用 `evaluateEmissionBlendedPx`，与流线共用同一条时钟与几何 |
| RC-04 | `FishEnergyBranchRenderer` | 新增 `energy_glow` 中间层（half width 0.0205 × photoScale，opacity 0.42），三层共享同一 Bezier 与同一 progress |

## 四、未破坏的合同

- **B15 零 Coverage：** `bodyAlpha = uF2BaseAlpha * bodyCoverage * bodyCrossSection * ...`，
  本轮的厚度衰减只乘在 `bodyCrossSection` 上，`bodyCoverage == 0` 时结果恒为 0。
- **唯一 Renderer：** 未新增任何场景宿主或第二套边框渲染器。
- **模型与推理：** YOLOX / SlimSAM / TFLite 及预处理参数零改动。
- **动画时间轴：** `TaskEnergyController` 的 9 个阶段时长未改。
- **身份与回执：** session / task / photoGenerationId / layoutRevision 校验逻辑未改。

## 五、残余风险（诚实记录）

1. `TaskEnergyGeometry` 中 `resolve sideSign` 依据控制点 x 符号推断左右，极端 authored 路径可能判断偏差。
2. edge-hug 半径按 `baseWidth * 0.70` 与 `photoW * 0.018` 取小值，未对极端宽高比照片做二次校准。
3. 新增 attribute 7–11 后单顶点 88 字节，B02（最长路径）顶点数约 5×采样数，显存与带宽增量未在所有机型实测。
