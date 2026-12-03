# Work｜Fish-Mask-Demo 识别页面彻底重建 × AI Orb × 动态水光全流程融合 × 高保真视觉验收 V2.1

**Task ID:** `FISH_MASK_RECOGNITION_SCENE_REBUILD_VISUAL_FIDELITY_V2_1`

**Contract ID:** `FISH_MASK_RECOGNITION_SCENE_VISUAL_FIDELITY_V2_1`

**Repository:** `pan277942135/Fish-Mask-Demo`

**Target Branch:** `main` ONLY

**Starting Main SHA:** `fb39ef1f0967f334594169504c6e313e3f4906ec`

**Visual Master:**

`app/src/main/assets/models/水光触达鱼体：水下生态轨迹.png`

**Visual Master SHA256:**

`4c2c111c851782a740e10e9ae72340a6f1da7b12f83b9550ca6853fac2984a84`

**Execution Mode:** Autonomous Goal-Driven Development

**Completion:** V6 全部通过，最终 APK 和视觉证据交付。

---

# 0. 本轮唯一目标与最高优先级决策

## 0.1 任务目标

本轮不是在现有识别页面上优化布局。

**必须彻底废弃用户选择照片后进入的旧识别页面，重新构建一套完整的 RecognitionScene。**

新页面必须以冻结的 Stage 04–05 高保真参考图为唯一视觉方向，完整融合已经实现的 AI Orb、WaterWorld、照片外围水光、真实 Mask、鱼体能量分支和鱼种揭晓。

最终实现：

1. 选择照片后进入全新 RecognitionScene。
2. 完整水下生态背景铺满识别页面。
3. AI Orb 正常显示，保留真实3D球壳、体积材质、生态运动。
4. 能量从真实 AI Orb 发出。
5. 能量抵达照片边缘，产生真实接触折射。
6. 冰蓝、翡翠、香槟金三种材质形成照片外围 L1–L4 水光。
7. 外围水光完整覆盖照片并持续运转。
8. 能量从真实激活的外围位置分流。
9. 能量分支抵达真实鱼体 Mask/Contour。
10. 鱼体轮廓完整绘制并稳定1000ms。
11. 真实分类器返回中文鱼种名称。
12. 完成 Result Handoff。

最终完整体验：

**Photo Selection → New RecognitionScene → Full Underwater Background → AI Orb → Orb Energy → Photo Contact → Perimeter L1–L4 → Continuous Flow → Fish Energy Branch → Real Contour → Stable 1000ms → Chinese Species Reveal → Result Handoff**

## 0.2 最重要的页面决策

必须遵守以下决策，不允许自行改变。

| 项目 | 最终决定 |
|---|---|
| 选择照片之前的首页 | 保留 |
| 相机和相册入口 | 保留 |
| 选择照片后的旧识别页面 | 完全废弃 |
| 旧 PhotoStageSection | 退出生产调用链 |
| 旧 BrandHeader 识别页布局 | 废弃 |
| 旧 RadialGradient 背景 | 废弃 |
| 旧中间区域 GL Host 布局 | 废弃 |
| 旧 BottomActionArea 识别页布局 | 废弃 |
| 新识别页面 | 从零重新构建 |
| AI Orb 底层 | 复用 |
| WaterWorld 底层 | 复用 |
| GPU 水光 Renderer | 复用并优化 |
| 模型及推理系统 | 完整保留 |
| 真实 Mask/Contour | 完整保留 |
| Bitmap/GL 生命周期 | 完整保留 |

**页面推倒重建，底层成熟能力复用。**

禁止将旧识别页面包裹在一个新 Box 中，禁止只扩大旧 PhotoStageSection 的高度，禁止保留旧页面的布局规则再做局部补丁。

---

# 1. 仓库、历史合同与执行准入

## 1.1 唯一开发仓库

`pan277942135/Fish-Mask-Demo`

GitHub：

https://github.com/pan277942135/Fish-Mask-Demo

只允许：

- Main 单线开发。
- 普通 Fast-forward 提交。
- 普通 Fast-forward Push。

禁止：

- 切换到 Fish-Mask-Gold-Contour-Lab-Demo。
- 在 AI-Orb-Demo 开发生产功能。
- 新建功能分支。
- 创建 PR。
- Force Push。
- 覆盖远端历史。
- 删除其他提交。
- 随意清理已有模型和资源。

AI-Orb-Demo 和历史 Fish-Mask 工程只能作为已有实现和迁移资产的只读参考。

## 1.2 已有工程合同

开始前必须重新读取：

1. `AGENTS.md`
2. `docs/ai-orb-integration/GOAL_DRIVEN_AUTONOMOUS_DEVELOPMENT_V1_1.md`
3. `docs/ai-orb-integration/GOAL_DRIVEN_AUTONOMOUS_DEVELOPMENT_V1_0.md`
4. `docs/ai-orb-integration/FISH_MASK_AI_ORB_FULL_FLOW_ARCHITECTURE_V2_0.md`
5. `docs/ai-orb-integration/p0-01/HIGH_FIDELITY_VISUAL_SPEC_V1.md`
6. `docs/ai-orb-integration/p0-01/RUNTIME_RESOURCE_MANIFEST_V1.json`
7. 已有 Resource Dependency Closure、Render Graph、Coordinate、Lifecycle 和 Protection 合同。

V1.0、V1.1 和 Architecture V2.0 历史文件不得覆盖。

本合同是新的视觉页面与视觉验收专项权威文件：

`docs/ai-orb-integration/RECOGNITION_SCENE_VISUAL_FIDELITY_V2_1.md`

本合同只在识别页面结构、视觉布局和视觉验收方面取代旧页面设计，不得改变旧合同中仍然有效的模型、业务、生命周期、Receipt 和 Git 保护要求。

## 1.3 追踪体系

原 GitHub Issue #1 已关闭，必须保留为已完成的全流程识别工程历史记录。

新建独立的视觉专项 Issue，实际编号以 GitHub 创建结果为准。

新建：

`docs/ai-orb-integration/RECOGNITION_SCENE_PROGRESS_V2_1.md`

持续记录：

- 最新 Main SHA。
- 当前阶段。
- 旧页面废弃状态。
- 新页面实现状态。
- 模块迁移记录。
- 测试结果。
- API36 视觉结果。
- 截图和录屏。
- APK SHA256。
- 剩余问题。
- 下一步执行计划。

同步增量更新 `AGENTS.md`，将本轮视觉专项设置为当前执行目标，保留原 Issue #1 的历史链接，不重新打开。

如果 Codex Goal 功能可用，创建独立的 Persistent Goal，使用本任务 ID，不修改已完成的历史 Goal。

## 1.4 Main 准入

执行：

- Fetch Main。
- 检查 HEAD。
- 检查工作区。
- 检查当前未提交文件。
- 检查远端差异。
- 检查 GitHub CLI 非交互式写入授权。
- Push Dry-run。

使用现有 `GH_TOKEN` 或已配置的 GitHub 凭据。

禁止输出 Token，禁止为了本轮重复生成设备码。

若远端 Main 已发生变化，先审查和合并差异，不得覆盖。

---

# 2. V0：现有页面与底层资源全量审计

**目标：准确界定哪些旧代码必须退出，哪些成熟能力必须保留。**

本阶段只做必要审计、合同冻结和迁移映射，不能把它变成重复资源拆解项目。

## 2.1 当前生产页面审计基线

重点检查：

`app/src/main/java/com/yujian/fishmasklab/app/FishMaskHomeScreen.kt`

当前结构包含：

```text
FishMaskHomeScreen
│
├── RadialGradient Background
│
├── Column
│   ├── BrandHeader
│   ├── Weighted Workspace
│   │   └── AnimatedContent
│   │       ├── EmptyHeroSection
│   │       └── PhotoStageSection
│   │           ├── Compose Photo Fallback
│   │           ├── Tab2WaterWorldCanvas
│   │           ├── FishContourGlowCanvas
│   │           ├── ProcessingStatusPill
│   │           └── ErrorStatusCard
│   │
│   └── BottomActionArea
│
├── Diagnostic Export
├── Snackbar
└── Source Bottom Sheet
```

已确认的布局问题：

1. 识别场景被限制在 Column 的中间 Workspace。
2. BrandHeader 和 BottomActionArea 挤占场景高度。
3. GLSurfaceView 只覆盖 PhotoStageSection，而不是完整识别页面。
4. GL 背景只能覆盖自己的 Surface，无法覆盖整个页面。
5. 旧 RadialGradient 在 GL Surface 之外继续显示。
6. 照片、Orb、背景和状态文字分属不同布局层级。
7. 原有照片与 Orb 的相对位置由旧页面分区间接决定。
8. 原有布局计算容易受到旧容器尺寸影响。
9. GL Surface 的 alpha 当前与 `photoDisplayReady` 关联，需要区分场景可见和照片纹理就绪。
10. Compose 图片 Fallback 与 GL 图片的缩放方式需要统一核验。

## 2.2 必须审计的生产文件

| 文件 | 处理 |
|---|---|
| `FishMaskHomeScreen.kt` | 改成页面路由和全局状态协调入口 |
| `FishMaskViewModel.kt` | 保留业务状态和识别所有权 |
| `Tab2WaterWorldCanvas.kt` | 复用唯一 GL Host，迁移到新场景根节点 |
| `Tab2WaterWorldSceneRenderer.kt` | 保留唯一场景协调器 |
| `Tab2LayoutGeometry.kt` | 审计旧布局算法，清除重复生产入口 |
| `TaskSceneLayoutSnapshot.kt` | 演进为唯一权威布局快照 |
| `TaskEnergyController.kt` | 保留真实能量阶段 |
| `TaskEnergyRibbonRenderer.kt` | 升级真实 Orb 能量输出 |
| `PerimeterWaterLightRenderer.kt` | 保留并校准 L1–L4 |
| `FishEnergyBranchGeometry.kt` | 保留真实分支几何 |
| `FishEnergyBranchRenderer.kt` | 升级多层光学效果 |
| `FishContourGlowCanvas.kt` | 保留真实 Contour 绘制，迁移到新 Overlay |
| `WaterWorldStaticRenderer.kt` | 保留 Orb/WaterWorld 渲染所有权 |
| `OrbFluidVolumeRenderer.kt` | 保留3D流体体积所有权 |

## 2.3 现有布局的明确问题

当前 `OrbViewportLayoutAllocator`：

```kotlin
MIN_SAFE_VIEWPORT_SIDE_PX = 24
```

并允许在空间不足时创建24px降级视口。

当前 `TaskSceneLayoutSnapshot.isValid()`：

```kotlin
orbViewport.sidePx >= 24
```

这会导致极小 Orb 视口仍可能被视为有效。

当前 `Tab2PageLayoutSnapshot` 又有48px限制，存在两套布局约束需要核对。

本轮必须消除这种不一致。

新页面不允许以24px、48px等静默降级方式宣称 Orb 正常显示。

## 2.4 GL 可见性审计

当前 `Tab2WaterWorldCanvas` 中：

`glPhotoPresented` 通过 `status.photoDisplayReady` 更新，并控制 GLSurfaceView 的 alpha。

必须审查这种设计是否导致：

- 背景未能及时出现。
- Orb 等待照片纹理加载后才整体显示。
- 照片上传失败时整套场景不可见。
- Compose Fallback 与 GL Surface 发生遮挡或闪烁。

新页面必须将以下状态分开：

1. Background Draw Ready。
2. Orb Draw Ready。
3. Photo Texture Uploaded。
4. Photo Actual Draw Ready。
5. Complete Scene Visible。

每项必须由对应真实 Draw Receipt 或有效渲染回执证明，不能用初始化布尔值代替。

## 2.5 资源复用审计

检查：

- `app/src/main/assets/orb_v3/`
- `app/src/main/assets/water_world_v2_1/`
- `app/src/main/assets/perimeter/`
- `app/src/main/assets/models/`
- `app/src/main/assets/perimeter/geometry/`
- `app/src/main/assets/perimeter/motion/`

必须确认：

- 现有水下背景的真实加载路径。
- Orb V3 Shell 和 Volume 的真实生产调用。
- WaterWorld Static Renderer 的真实调用。
- Resident、Fish、Plant、Rock 和 Bubble 资产的真实调用。
- Perimeter L1–L4 Texture 是否进入 GPU。
- GPU Material 是否实际执行 Draw。
- Refraction FBO 是否真实有效。
- Branch 是否真实进入 GL Draw。

禁止把资源目录存在作为运行效果已经接入的证据。

## 2.6 V0 输出

归档：

1. 新页面架构图。
2. 旧页面废弃清单。
3. 底层复用清单。
4. 生产调用链。
5. 资源 SHA 和完整性检查。
6. 新页面迁移映射。
7. V1–V6 依赖关系。
8. 当前视觉问题基线。

完成 V0 后立即提交 Main，进入 V1。

---

# 3. 新页面总架构：RecognitionScene 完全重建

这是本任务的核心架构决策。

## 3.1 页面路由

`FishMaskHomeScreen` 不再承担完整识别页面的布局。

改为应用入口和路由协调：

```text
FishMaskHomeScreen
│
├── CameraCaptureScreen
│
├── HomeLandingScreen
│   ├── BrandHeader
│   ├── EmptyHeroSection
│   └── Photo Selection
│
└── RecognitionSceneScreen
    ├── Fullscreen RecognitionSceneRoot
    │
    ├── Single Tab2WaterWorldCanvas
    │
    └── RecognitionSceneOverlay
        ├── Processing Status
        ├── Real Contour
        ├── Species Reveal
        ├── Result Actions
        └── Error / Cancel
```

判断逻辑：

- 相机打开：使用原 CameraCaptureScreen。
- `pipelineState == EMPTY`：显示原首页。
- 用户选图并进入识别流程：显示全新的 RecognitionSceneScreen。
- 错误、处理、结果和重播全部留在新 RecognitionScene 内完成。

保留：

- Photo Picker。
- Camera Permission。
- Camera Capture。
- Source Bottom Sheet。
- Snackbar。
- BackHandler。
- Diagnostic Export。
- `FishMaskViewModel`。

## 3.2 旧页面废弃要求

以下旧组件必须从识别生产调用路径移除：

- `PhotoStageSection`
- 旧识别页 `BrandHeader`。
- 旧 `BottomActionArea` 识别页布局。
- 旧识别页 Column 分区结构。
- 旧 RadialGradient 识别页背景。
- 旧中间 Workspace 尺寸约束。
- 旧 PhotoStageSection 的独立 Viewport 计算。

旧代码可以在迁移过程中暂时存在，但 V1 完成时必须满足：

1. 不再被生产识别页面调用。
2. 不再影响新页面布局。
3. 不再拥有 GL Host。
4. 不再拥有照片显示区域。
5. 不再拥有 Orb 位置计算。
6. 不再产生第二套视觉状态。
7. 不再影响结果操作区布局。

确认没有其他生产用途后，删除已经失去用途的旧 Composable 和旧布局辅助代码。

不得为了追求删除代码而误删底层业务能力。

## 3.3 新页面架构

创建：

`RecognitionSceneScreen.kt`

`RecognitionSceneLayout.kt`

`RecognitionSceneOverlay.kt`

实际命名可以根据当前包结构调整，但必须保持职责独立。

最终结构：

```text
RecognitionSceneScreen
│
└── RecognitionSceneRoot
    │
    ├── Fullscreen GL Scene
    │   │
    │   └── Tab2WaterWorldCanvas
    │       │
    │       └── Tab2WaterWorldSceneRenderer
    │           │
    │           ├── Underwater Background
    │           ├── WaterWorld Environment
    │           ├── Real AI Orb
    │           ├── Orb Energy
    │           ├── Photo
    │           ├── Photo Contact
    │           ├── Perimeter L1-L4
    │           └── Fish Energy Branch
    │
    └── Compose Overlay
        │
        ├── Recognition Status
        ├── Fish Contour
        ├── Species Reveal
        ├── Result Actions
        ├── Error Status
        └── Debug Diagnostics
```

要求：

- GL Host 覆盖完整识别页面。
- 背景覆盖整个 Scene。
- 照片与 Orb 处于同一个场景空间。
- Compose Overlay 不占用 GL 场景的布局空间。
- 状态文字不改变照片或 Orb 的位置。
- Result Actions 不重新布局 GL Host。
- 页面状态变化不能导致 Host 无故重建。
- 重播不能创建第二个 Host。

## 3.4 单一 GL Host

必须继续使用：

`Tab2WaterWorldCanvas`

不允许：

- 创建第二个 GLSurfaceView。
- 创建第二个生产 WaterWorldSceneRenderer。
- 将 AI Orb 拆成独立生产 Scene。
- 在 Compose 内重新绘制一套静态 Orb。
- 同时使用 GL Orb 和另一套 Compose Orb。

唯一的 GL Scene Renderer 继续负责所有生产 GPU 内容。

Compose 只承担交互、文本、状态和必要的真实轮廓 Overlay。

## 3.5 场景显示时序

必须将 GL Scene 的可见性与 Photo Texture Ready 分离。

新场景显示顺序：

1. GLSurfaceView 创建成功。
2. GL Context 有效。
3. Underwater Background 实际 Draw。
4. Orb Shell/Volume/Composite 实际 Draw。
5. 产生 Scene Base Draw Receipt。
6. Scene 背景与 Orb 显示。
7. Photo Texture 上传。
8. Photo 实际 Draw。
9. 产生 Photo Draw Receipt。
10. 进入完整照片处理视觉状态。

不能因为照片尚未上传，就把整个 GL 场景隐藏。

如果保留 Compose Photo Fallback：

- 必须保证真实照片不闪烁。
- 必须保证不会同时重复显示两张照片。
- 必须保证 GL 和 Compose 的 Photo Rect 完全一致。
- 必须通过实际截图证明 SurfaceView 与 Compose Overlay 的 Z-order 正确。

不得使用固定延时伪造 Ready。

---

# 4. 高保真页面空间合同

## 4.1 唯一参考图

参考文件：

`app/src/main/assets/models/水光触达鱼体：水下生态轨迹.png`

固定：

- 1672×941。
- SHA256：`4c2c111c851782a740e10e9ae72340a6f1da7b12f83b9550ca6853fac2984a84`。
- 四列 Stage04–05 分镜。
- REFERENCE_ONLY。

不得将参考图作为生产页面背景。

不得将四列分镜直接放进 APK。

不得重新生成或修改原图。

## 4.2 单个分镜的归一化布局

以单列宽度约415px、高度941px作为参考。

| 元素 | 参考值 |
|---|---|
| Photo 左边 | 约9.6% |
| Photo 右边 | 约94.7% |
| Photo 宽度 | 约85% |
| Photo 顶部 | 约22.1% |
| Photo 底部 | 约70.4% |
| Status 中心 | 约73.6% |
| Orb 中心 X | 约52% |
| Orb 中心 Y | 约85.6% |
| Orb Shell Diameter | 约25.5% Scene Width |

这些都是归一化设计目标，不是 Android 固定像素坐标。

## 4.3 Photo

新页面：

- 水平居中。
- 目标宽度约85% Scene Width。
- 目标显示高度参考约48.3% Scene Height。
- 顶部位置参考22% Scene Height。
- 底部位置参考70% Scene Height。
- 圆角保持参考图的柔和大圆角。
- 边缘有轻微冰蓝透明高光。

实际显示必须根据照片原始宽高比自适应。

禁止非等比拉伸。

优先完整显示鱼获主体，不得因 CenterCrop 切掉鱼头、鱼尾或重要鱼体区域。

如果使用 CenterCrop，必须将相同 UV Transform 应用到照片、Mask、Contour、Branch 和点击坐标。

Compose 和 GL 必须共享同一照片显示变换。

## 4.4 Status

Processing Status 位于照片下方、Orb 上方。

目标中心位置约73.6% Scene Height。

处理时显示简洁状态：

`正在理解照片`

不同业务阶段可以更新状态，但不能通过虚假百分比制造进度。

状态文字不占据独立纵向布局高度，不能挤压 Photo 或 Orb。

## 4.5 AI Orb

必须复用真实 Orb。

保留：

- Shell。
- Volume。
- Glass Back/Front。
- 内部水下生态。
- 五条 Resident。
- 3D轨道运动。
- 真实球体折射和材质。
- 底部水波及环境反射。

已有比例：

```kotlin
WATERWORLD_SPHERE_DIAMETER_RATIO = 0.6735226f
DESIRED_SHELL_DIAMETER_OF_WIDTH = 0.255f
```

目标：

`OrbShellDiameter = SceneWidth × 0.255`

容差±5%。

Viewport：

`OrbViewportSide = OrbShellDiameter / 0.6735226`

Orb 中心：

- X 约52%。
- Y 约85.6%。

必须保留外围运动空间。

不能缩小 Orb 来迁就旧布局。

不能因为显示空间不足而静默缩小到24px。

如果照片和 Orb 无法同时满足视觉目标，优先重新调整 Photo Frame 和空隙，不能破坏 Orb 的冻结比例。

## 4.6 背景

使用仓库已经存在的水下背景资源。

重点核实：

- `app/src/main/assets/water_world_v2_1/tab2_underwater_bg.png`
- `app/src/main/assets/water_world_v2_1/01_REUSED_ASSETS/01_BACKGROUND/background.png`

以 `Tab2UnderwaterBackgroundRenderer` 的真实生产加载路径为准，不得随意替换。

背景必须：

- 覆盖完整 Scene。
- 不留顶部深色区域。
- 不留底部深色区域。
- 不出现中间矩形背景边界。
- 不破坏水下环境和底部水面。
- 与 Orb 的环境光一致。

旧 RadialGradient 不得出现在识别页面。

## 4.7 系统 Insets

GL 场景使用完整的 Scene Bounds。

Compose 文字和按钮使用真实 Safe Insets。

禁止对整个页面统一套用 `statusBarsPadding()` 和 `navigationBarsPadding()`，导致 GL 场景被压缩。

背景允许延伸至系统栏下方。

照片、Orb 和交互区域根据设备安全边界计算。

主要目标屏幕比例：

- 9:16。
- 19.5:9。
- 20:9。

其他宽高比必须保证没有重叠、裁切和布局崩溃。

高保真主验收以竖屏手机为准。

---

# 5. 唯一权威 Layout Snapshot

## 5.1 统一坐标

以现有生产 `TaskSceneLayoutSnapshot` 为迁移基础。

将其演进为完整 RecognitionScene 的唯一权威布局快照，不允许再建立第二套独立的生产布局计算系统。

必须包含：

- Scene Width/Height。
- Density。
- Safe Insets。
- Full Scene Rect。
- Photo Source Dimensions。
- EXIF Corrected Dimensions。
- Photo Display Rect。
- Photo UV Transform。
- Orb Viewport。
- Orb Center/Radius。
- Status Region。
- Result Action Region。
- Perimeter Geometry。
- Fish Branch Transform。
- Compose ↔ GL Transform。
- Layout Revision。

`Tab2PageLayoutSnapshot`、`Tab2LayoutGeometry` 必须核查实际调用。

如果它们只是重复的独立布局权威，必须统一为：

- 纯几何辅助；
- 只读适配器；
- 或确认无调用后移除。

不能让 Compose、GL 和 Branch 各自重新计算布局。

## 5.2 坐标转换

统一：

`EXIF Source Pixels → Normalized Photo Coordinates → Scene Physical Pixels → GL Framebuffer Pixels → NDC`

所有生产绘制和交互必须使用同一变换。

必须保证：

- Photo 实际显示位置。
- Mask 真实坐标。
- Contour。
- Branch Anchor。
- Perimeter。
- 点击位置。

全部保持一致。

## 5.3 Layout Revision

每次有效布局变化都生成新的 Revision。

旧 Revision 的 Receipt 失效。

所有回执必须验证：

- Session ID。
- Host Instance ID。
- Context Epoch。
- Photo Generation ID。
- Task ID。
- Replay Token。
- Layout Revision。

## 5.4 禁止静默降级

移除24px静默降级路径。

Orb 视口必须满足真实视觉尺寸合同。

当布局无法满足时：

`VISUAL_LAYOUT_UNSATISFIABLE`

必须提供实际几何数据、限制原因和调整策略。

不能返回一个有效的小视口然后宣称 PASS。

---

# 6. V1：旧页面废弃 × 新 RecognitionScene 完整构建 × AI Orb 恢复

**P0 第一阶段。**

本阶段只关注页面结构、完整背景、真实照片和 Orb 的正确显示。

## 6.1 实施顺序

### V1-01：旧页面退出生产调用链

完成：

- FishMaskHomeScreen 路由重构。
- HomeLandingScreen 保留。
- 新 RecognitionSceneScreen 创建。
- PhotoStageSection 退出生产路径。
- 旧 BottomActionArea 退出识别页路径。
- 旧 RadialGradient 退出识别页面。
- 旧 BrandHeader 只保留首页使用。

### V1-02：全屏场景

- 单一 GL Host 覆盖完整 RecognitionScene。
- 水下背景完整显示。
- Safe Insets 正确。
- Compose Overlay 独立。
- 不发生 SurfaceView 覆盖异常。

### V1-03：Photo

- 接入真实 displayBitmap。
- 使用统一 Photo Transform。
- 保留 Photo Upload Queue。
- 保留 Bitmap Owner/Lease。
- 真实照片上传成功后显示。
- Compose Fallback 不产生重复图像。

### V1-04：Orb

- 复用 WaterWorldStaticRenderer。
- 复用 OrbFluidVolumeRenderer。
- 复用 SphereComposite。
- 复用 WaterWorldMotionRuntime。
- Orb 通过真实 Shell/Volume/Composite Draw Receipt 确认显示。
- 不等待模型全部结束才初始化 Orb。
- 不因 Photo 上传延迟而隐藏整个场景。

### V1-05：Overlay

重新设计：

- Processing Status。
- Error Status。
- Diagnostic Export。
- Back/Cancel。
- Result UI 占位区域。

不允许改变 GL Host 尺寸。

## 6.2 V1 测试

必须覆盖：

- 首页进入识别页面。
- 选择照片。
- 相机拍照。
- 真实照片上传。
- GL Host 只创建一次。
- Orb 正确大小。
- 背景完整。
- Surface Pause/Resume。
- Context Lost/Restore。
- Photo Generation 变化。
- Replay。
- 取消任务。
- Bitmap Lease 释放。
- 9:16、19.5:9、20:9。
- EXIF 旋转。
- 不同照片宽高比。

## 6.3 V1 PASS

必须取得：

1. 新页面生产调用链证据。
2. 旧页面退出证据。
3. 全屏水下背景截图。
4. 真实照片截图。
5. AI Orb 实际绘制截图。
6. Orb 尺寸误差报告。
7. Layout Snapshot 报告。
8. GL Host 数量为1的证据。
9. 基础测试报告。
10. Debug APK。

不能用静态图片代替 Orb。

V1 完成后继续 V2。

---

# 7. V2：AI Orb 能量真实输出 × 照片接触

## 7.1 复用现有模块

- TaskEnergyController。
- TaskEnergyGeometry。
- TaskEnergyRibbonRenderer。
- OrbViewportTransform。
- PhotoTextureRenderer。
- Tab2WaterWorldSceneRenderer。

不得新建独立 Beam 系统。

## 7.2 能量来源

能量必须从真实 Orb Anchor 发出。

起点使用当前 Orb Transform。

终点使用真实 Photo Display Rect 的下边缘。

要求：

- 四路独立能量。
- 不同相位。
- 不同流速。
- 自然曲线。
- 主体与辅助流清晰。
- 能量具有动态前沿。
- 不覆盖主要照片内容。

## 7.3 Refraction 修复

审查当前 `TaskEnergyRibbonRenderer.draw()` 的实际调用。

此前源码审计发现其生产调用存在未传递有效 `refractionTexId` 的风险，必须重新核验。

要求：

- Refraction Texture ID 有效。
- FBO 已成功创建。
- Texture 属于当前 Context Epoch。
- 采样源与目标不构成反馈循环。
- 照片绘制与折射 Snapshot 顺序正确。
- Context Lost 后不复用旧纹理。

不能用非零 ID 或布尔值伪造折射成功。

## 7.4 Photo Contact

照片边缘接触必须实际绘制：

- 冰蓝接触高光。
- 局部亮度聚集。
- 轻微折射。
- 左右扩散。
- 香槟金辅助闪光。

增加或完善：

`PhotoEnergyContactDrawReceipt`

必须证明实际接触高光 Draw 已提交。

## 7.5 V2 PASS

- Orb Energy 起点正确。
- 能量路径连续。
- 照片真实接触。
- 接触折射实际可见。
- 无无效纹理。
- 无遮挡。
- Receipt 身份一致。

完成 KF01 截图和 APK，继续 V3。

---

# 8. V3：照片外围 L1–L4 完整水光 × 持续流动

## 8.1 资源和 Renderer

复用：

- PerimeterWaterLightRenderer。
- PerimeterWaterLightMaterial.Tab2V22。
- Perimeter GPU Textures。
- L1_RGBA。
- L2_RGBA。
- L3_RGBA。
- L1/L2/L3 Normal。
- L1/L2/L3 Flow。
- L4 Droplet Atlas。
- PerimeterPathGeometry。
- PerimeterArcLengthTable。
- PerimeterFlowSequenceTracker。

不得重复拆解资源。

不得创建第二套 Perimeter Renderer。

## 8.2 四层效果

### L1｜Ice Blue Body

- 冰蓝透明主体。
- 具有流体厚度。
- 不规则宽度变化。
- 沿照片外围连续传播。

### L2｜Emerald Veil

- 翡翠绿色透明光幕。
- 独立流动。
- 具有深浅变化。
- 与 L1 有空间层次。

### L3｜Champagne Gold Filament

- 香槟金细光丝。
- 不规则弯曲。
- 局部能量聚集。
- 不允许全程金色过曝。

### L4｜Droplets / Particles

- 复用原有 Atlas。
- 不规则分布。
- 自然大小变化。
- 避免机械珠链。
- 不大量覆盖照片内容。

## 8.3 KF02 外围覆盖

传播：

`Photo Contact → Bottom Left/Right Split → Side Ascend → Top Join → Complete Loop`

必须：

- 从真实接触位置开始。
- 左右两侧独立传播。
- 圆角连续。
- 顶边自然连接。
- 四边无明显断裂。
- L1–L4 都有真实 Draw。
- 不允许静态矩形描边冒充覆盖。

覆盖进度必须来自真实路径几何。

左右进度均达到0.999后，才允许进入完整外围激活状态。

## 8.4 KF03 持续运转

完成覆盖后：

- L1–L4 继续流动。
- 光丝保持动态。
- 水滴继续运动。
- 局部亮度持续变化。
- 外围不会因 Branch 启动而停止。
- 不重新触发 KF01。

必须使用真实 PerimeterFlowSequenceReceipt。

不能仅凭一次 Draw 判定持续流动完成。

## 8.5 V3 PASS

- 四边覆盖。
- 四角连续。
- 左右进度达标。
- L1–L4 实际绘制。
- Material Loaded。
- Material Drawn。
- Flow Time 持续变化。
- 连续流动回执有效。
- 原始分辨率截图可辨识四层光学效果。

完成 KF02、KF03 截图和 APK，继续 V4。

---

# 9. V4：真实外围能量分流 × Fish Branch 高保真升级

## 9.1 Branch 启动门

当前生产 Branch 不能仅凭外围开始激活就启动。

必须等待：

1. 当前 Photo Generation 有效。
2. 当前 Perimeter Activation 有效。
3. Perimeter 左右覆盖满足要求。
4. PerimeterFlowSequenceReceipt 有效。
5. 连续运转时间和帧数满足现有 Tracker 合同。
6. 当前真实 Mask/Contour 有效。
7. 当前 Context Epoch 有效。
8. 当前 Layout Revision 有效。

**Branch 只能从真实、持续激活的外围发出。**

不得使用固定位置和固定时间启动。

## 9.2 真实几何

保留：

`FishEnergyBranchGeometry`

起点：

真实 Active Perimeter Frontier。

终点：

真实 Fish Contour Anchor。

保留：

- Bezier。
- 真实 Mask。
- 真实 Contour。
- Image Coordinate Mapper。
- Photo UV Transform。
- Anchor Error 合同。
- Replay Token。
- Session Identity。

不得：

- 固定 BBox。
- 固定鱼体坐标。
- 伪造鱼体轮廓。
- 使用图片中心代替真实 Anchor。

## 9.3 Branch 光学升级

当前 Renderer 的固定宽度和单层 Ribbon 不足以表达冻结参考图的动态能量。

必须升级为多层材质：

| Layer | 作用 |
|---|---|
| Outer Halo | 柔和外围光晕 |
| Soft Body | 半透明冰蓝主体 |
| Core Ribbon | 清晰主能量带 |
| Gold Filament | 香槟金辅助光丝 |
| Energy Head | 动态前沿 |
| Arrival Spark | 鱼体抵达高光 |

要求：

- 所有层共用真实 Bezier Centerline。
- 宽度按 Scene/Photo 归一化。
- 根据屏幕空间曲率自适应细分。
- 不使用固定2.2px作为所有设备的唯一宽度。
- 不允许不同 Layer 错位。
- 不允许过度加粗。
- 不允许机械激光束。
- 能量前沿必须真实移动。
- 抵达真实 Contour 后产生局部高光。

优先在现有 Renderer 中实现多层 Pass，避免创建重复资源和重复 GL 所有者。

## 9.4 V4 PASS

- Branch 从真实外围发出。
- 等待连续外围回执。
- 几何真实。
- Anchor Error 不超过既有0.5px合同。
- 多层视觉实际显示。
- 能量前沿移动。
- 真实抵达回执。
- 鱼体抵达处高光可见。
- Perimeter 在 Branch 运行期间继续运动。

完成 KF04 截图和 APK，继续 V5。

---

# 10. V5：真实 Contour 绘制 × 1000ms稳定 × 中文揭晓

## 10.1 真实轮廓

继续使用：

`FishContourGlowCanvas.kt`

保留真实：

- Mask。
- ContourData。
- Contour Identity。
- Draw Receipt。
- Contour Stability Receipt。
- Species Reveal Receipt。
- Result Handoff Receipt。

不得重新开发分割和轮廓算法。

## 10.2 视觉统一

鱼体绘画必须与 Branch 连续。

要求：

1. Branch 抵达位置成为轮廓绘制的视觉起点。
2. 核心轮廓使用冰蓝与香槟金融合。
3. 外部 Halo 柔和。
4. 绘制前沿清晰。
5. 鱼鳍和鱼尾等细节保留。
6. 不使用固定 BBox。
7. 不使用粗重深色描边。
8. 不遮挡照片主体。

## 10.3 1000ms 稳定

必须使用现有真实稳定门：

- 有效 Contour Draw Complete Receipt。
- 同一 Gate Identity。
- 连续稳定不少于1000ms。
- 不少于既有8帧门槛。
- 无中途身份失效。
- 无 Context Epoch 不一致。
- 无 Layout Revision 不一致。

不能通过固定 Sleep 或动画结束时间伪造稳定。

## 10.4 中文鱼种揭晓

分类器结果必须来自真实 TFLite 推理。

分类与分割继续按现有业务合同并行。

揭晓条件：

- 分类终态确认。
- 真实 Contour 完成。
- 1000ms 稳定。
- 同一身份。
- Reveal Receipt 有效。

UNKNOWN/ERROR 必须诚实展示未知或识别失败，不能随机生成鱼种。

## 10.5 Result Handoff

结果操作区必须与视觉动画完成状态分离。

不能用 `uiState.isResultVisible` 单独决定结果按钮显示。

必须验证：

`resultHandoffReceipt`。

只有 Handoff 完成，才显示结果操作。

Result Actions 作为 Compose Overlay 出现，不得改变：

- GL Host 尺寸。
- Photo Rect。
- Orb Center。
- Perimeter Bounds。

## 10.6 V5 PASS

完整链路：

`Photo → Orb → Energy → Contact → Perimeter → Branch → Contour → Stable → Reveal → Result`

所有 Receipt 身份一致。

完成真实中文揭晓。

完成 Result Handoff。

不允许卡在中间阶段。

继续 V6。

---

# 11. V6：原始分辨率视觉验收 × API36 KVM × 最终 APK

这是整个任务的最终验收阶段。

**不能用现有缩小分辨率的 API36 全流程测试替代视觉验收。**

## 11.1 现有 API36 测试基线

保留：

- `.github/workflows/android-ci.yml`
- `scripts/run_api36_classifier_regression.sh`
- `FishClassifierFourPhotoInstrumentationTest.kt`
- `scripts/verify_api36_full_flow.py`

继续使用已有成功的 Hosted Runner 方式：

- Ubuntu 24.04。
- API 36。
- Google APIs。
- x86_64。
- Pixel 6 Profile。
- `/dev/kvm`。
- `reactivecircus/android-emulator-runner@v2`。

KVM 不可用时必须标记为基础设施阻断，不允许使用 TCG 冒充成功。

## 11.2 新增原始分辨率视觉模式

当前 `run_api36_classifier_regression.sh` 的 `full_flow` 模式会将：

- `wm size`
- `wm density`

同时缩小到原来的三分之一。

该模式可以继续用于已有全流程回归，但不能用于本轮高保真视觉验收。

新增：

`API36_RUN_MODE=visual_full_resolution`

该模式必须：

1. 使用 Pixel 6 原始 AVD 配置。
2. 不执行 `wm size` 缩小。
3. 不执行 `wm density` 缩小。
4. 不覆盖 Emulator 原始分辨率。
5. 记录实际物理分辨率。
6. 记录实际 Density。
7. 记录 GLES Version。
8. 记录 GL Vendor。
9. 记录 GL Renderer。
10. 记录 GPU 模式。
11. 记录应用窗口实际尺寸。

必须验证不存在显示尺寸和 Density Override。

不得将 SwiftShader 结果声称为华为真实 GPU 驱动测试结果。

但它可以作为原始分辨率下的虚拟设备视觉回归证据。

## 11.3 真实生产页面 Instrumentation

新增：

`FishMaskRecognitionSceneVisualInstrumentationTest.kt`

必须启动真实 MainActivity。

通过现有照片加载和 ViewModel 生产路径进入 RecognitionScene。

使用真实冻结照片 Fixture。

执行真实：

- YOLOX。
- TFLite。
- SlimSAM。
- Mask。
- Contour。
- Orb。
- Energy。
- Perimeter。
- Branch。
- Reveal。
- Result Handoff。

不允许注入伪造的中间业务状态。

测试可以观察 Receipt、读取日志、监听实际渲染事件。

不能直接设置：

- `perimeterComplete=true`。
- `branchArrived=true`。
- `contourStable=true`。
- `speciesReveal=true`。

所有状态必须由真实生产逻辑生成。

## 11.4 关键帧截图

必须由真实阶段回执触发截图。

| ID | 取证内容 |
|---|---|
| KF01 | 全屏场景、AI Orb、能量首次接触照片 |
| KF02 | 照片外围完整覆盖 |
| KF03-A | 外围持续运转 |
| KF03-B | 真实外围能量分流 |
| KF04 | 能量抵达真实鱼体 |
| C01 | Contour 绘制25% |
| C02 | Contour 绘制50% |
| C03 | Contour 绘制75% |
| C04 | Contour 绘制100% |
| S01 | 1000ms稳定完成 |
| R01 | 中文鱼种揭晓 |
| R02 | Result Handoff |

每张截图同时记录：

- Timestamp。
- Frame ID。
- Stage。
- Photo Generation。
- Session ID。
- Task ID。
- Host Instance ID。
- Context Epoch。
- Layout Revision。
- Replay Token。
- 实际 Draw Receipt。

必须使用真实 `adb screencap` 或等价设备截图。

必须生成完整 MP4。

不得使用 Compose Preview 或静态示意图代替。

## 11.5 动态效果验收

单张截图不能证明水光在运动。

KF03 必须连续采集至少三个不同时间点的画面。

验证：

- Flow Time 真实变化。
- 光丝位置变化。
- Droplet 位置变化。
- Perimeter 不是静态描边。
- Branch 前沿随进度移动。
- Orb Residents 具有真实运动。

生成实际帧差和运动区域报告。

## 11.6 视觉量化

参考图必须先拆分为四个分镜区域。

禁止直接拿完整四列 Storyboard 与一张手机截图做整体 SSIM。

对每个实际画面计算：

### 页面空间

- 背景覆盖率。
- 照片宽度比例。
- 照片位置误差。
- Orb 中心误差。
- Orb 直径误差。
- Status 位置。
- 页面重叠情况。

目标：

- Photo Width：约84%–86% Scene Width。
- Photo Top：约21%–23% Scene Height。
- Photo Bottom：约69%–72% Scene Height。
- Orb Center X：约50%–54%。
- Orb Center Y：约83%–88%。
- Orb Shell Diameter：目标25.5% Scene Width，误差不超过5%。

### Perimeter

- 外围路径覆盖率。
- 四角连续性。
- 最大断裂长度。
- L1/L2/L3 材质区分。
- L4 粒子分布。
- 动态帧差。

初始视觉目标：

- KF02外围可辨识覆盖率不低于90%。
- 任一连续未覆盖缺口不超过外围弧长1.5%。

具体图像分析算法和阈值必须在测试脚本中冻结，不能每次失败就临时修改阈值。

### Branch

- 起点与真实外围一致。
- 终点与真实 Contour 一致。
- 多层结构可辨识。
- 核心与 Halo 区分。
- 能量前沿动态。
- 不覆盖鱼体主要内容。

### Contour

- 完整。
- 无断裂。
- 无明显错位。
- 细节保留。
- 与 Branch 色温连续。
- 稳定后不抖动。

### 人工视觉走查

Codex 必须实际检查输出的 Contact Sheet 和关键帧。

不能只看 JSON 的 PASS 字段。

对照冻结参考图，逐项审查：

- 整体构图。
- 照片大小。
- Orb 大小。
- 背景颜色。
- 水光密度。
- 水光亮度。
- 光丝粗细。
- 金色占比。
- 能量路径。
- 鱼体抵达效果。

发现明显偏离必须继续调整和重新截图。

## 11.7 最终 CI

扩展现有 Actions。

至少保证：

1. Exact-HEAD Basic CI。
2. JVM/Robolectric。
3. Runtime Resource Integrity。
4. Four-Photo Model Regression。
5. API36 Production Full Flow。
6. API36 Full Resolution Visual Regression。
7. APK Build。
8. APK Signature。
9. APK SHA256。
10. Evidence ZIP 校验。

每个 Job 必须核对：

`git rev-parse HEAD == GITHUB_SHA`

所有证据绑定同一个 Main SHA。

---

# 12. 基础测试与负向测试

必须保留原有测试，不能删除或放宽。

V1–V6 新增以下测试：

## 12.1 页面测试

- 首页仍正常。
- 选图进入新页面。
- 相机进入新页面。
- 旧 PhotoStageSection 不再进入生产路径。
- 单一 RecognitionScene。
- 单一 GL Host。
- 无旧背景。
- 无旧布局残留。

## 12.2 Layout 测试

- 不同宽高比。
- 不同 Density。
- Safe Insets。
- 窗口尺寸变化。
- 横竖照片。
- EXIF。
- Photo/Orb 无重叠。
- Orb 尺寸不退化。
- Layout Revision 变化。

## 12.3 GL 测试

- Context 创建。
- Shader Compile。
- Program Link。
- Texture Upload。
- FBO。
- Refraction。
- Draw Receipt。
- Context Lost。
- Resume。
- Resource Release。

## 12.4 生命周期测试

- 选图。
- 连续换图。
- 取消。
- 重播。
- 后台。
- 前台。
- Activity 重建。
- Bitmap Lease。
- GL Host Dispose。
- 旧异步任务失效。

## 12.5 全流程负向测试

- Photo Upload 失败。
- Orb 初始化失败。
- Perimeter Shader 失败。
- Refraction 无效。
- Perimeter 不完整。
- Branch 不满足条件。
- Anchor 不匹配。
- Contour 缺失。
- Stability 不足1000ms。
- Classifier UNKNOWN。
- Result Handoff 失败。

失败必须进入明确状态，不能伪造成功。

---

# 13. 自主开发与修复规则

Codex 必须持续执行：

**审计 → 设计 → 实现 → 测试 → APK → API36 → 截图 → 视觉审查 → 根因修复 → 回归 → Main 提交 → 下一阶段。**

禁止：

- 只提交设计文档。
- 只完成 V1。
- 只显示 Orb 就停止。
- 只完成基础测试。
- 只完成 API36 业务回归。
- 只生成 APK。
- 用代码存在证明画面完成。
- 用 Draw Call 证明光效可见。
- 用静态图片代替动态水光。
- 用模拟器缩小画面冒充原始分辨率视觉验收。

出现问题必须：

1. 记录具体失败项。
2. 定位源码和调用路径。
3. 读取运行日志和 Receipt。
4. 查看实际截图。
5. 确认根因。
6. 修复根因。
7. 运行最小定向测试。
8. 运行完整回归。
9. 重新生成截图。
10. 继续推进。

普通代码问题不允许终止 Goal。

只有真实外部基础设施阻断或用户保留决策才允许暂停，并且必须保留完整恢复状态。

---

# 14. GitHub Main 治理

所有开发只在：

`pan277942135/Fish-Mask-Demo`

`main`

每阶段可以形成独立提交：

- V0 Contract Freeze。
- V1 RecognitionScene Rebuild。
- V2 Orb Energy Contact。
- V3 Perimeter Flow。
- V4 Fish Branch。
- V5 Contour Reveal。
- V6 Visual QA and Delivery。

每次 Push 前：

1. Fetch Main。
2. 检查远端 SHA。
3. 检查工作区。
4. 检查差异。
5. 确认普通 Fast-forward。
6. 推送。
7. 验证远端 HEAD。
8. 检查 Exact-HEAD Actions。

禁止 Force Push。

禁止覆盖无关提交。

禁止丢失已通过的模型和代码。

禁止把任何 Token 或私密凭据提交到仓库。

---

# 15. 最终交付物

必须完整交付：

## 工程资料

- V2.1 视觉重建合同。
- 旧页面废弃审计。
- 新页面架构图。
- 新 Layout 合同。
- V1–V6 Progress Ledger。
- 资源复用报告。
- 最终生产调用链。

## 视觉证据

- KF01–KF04 原始分辨率截图。
- C01–C04 Contour 截图。
- S01 稳定截图。
- R01 中文揭晓截图。
- R02 Result 截图。
- 完整 MP4。
- Reference Comparison Contact Sheet。
- Visual Metrics JSON。
- Visual Acceptance Report。

## 测试证据

- 完整 JUnit。
- API36 四照片真实模型回归。
- API36 全流程报告。
- Runtime Receipt Chain。
- Logcat。
- Emulator Exit Info。
- Memory Samples。
- Diagnostic ZIP。
- SHA256SUMS。

## 产品交付

- Debug APK。
- APK SHA256。
- APK 签名验证。
- APK Build Metadata。
- Exact-HEAD Actions。
- 最终 Main SHA。
- 可下载 GitHub Artifact。

---

# 16. 最终完成条件

必须全部通过。

| 验收 | 完成标准 |
|---|---|
| V0 | 合同冻结、资源与调用链审计 |
| V1 | 旧页面废弃、新页面完整重建、Orb 正常 |
| V2 | Orb 能量真实抵达照片 |
| V3 | L1–L4 完整覆盖并持续流动 |
| V4 | 真实外围分支抵达鱼体 |
| V5 | 真实 Contour、稳定1000ms、中文揭晓 |
| V6 | 原始分辨率视觉验收、完整回归、APK 交付 |

最终工程状态：

`RECOGNITION_SCENE_REBUILT`

`SOFTWARE_TEST_PASS`

`HOSTED_API36_FULL_FLOW_PASS`

`HOSTED_API36_VISUAL_FIDELITY_PASS`

`EXACT_HEAD_CI_PASS`

`FINAL_APK_DELIVERED`

`ENGINEERING_GOAL_COMPLETE`

HUAWEI CMS-AL20 / Android 16 真机验收由用户负责，独立记录：

`USER_DEVICE_QA_PENDING`

该状态不得阻止 Codex 完成虚拟设备工程验收，也不得冒充真机 PASS。

只有用户实际测试后才能记录真机验收结果。

---

# 17. Codex 最终执行命令

你现在负责完成整个视觉重建工程。

不是只负责生成方案，不是只负责完成第一版页面，也不是只负责生成一个能安装的 APK。

你的工作必须覆盖：

1. 读取最新 Main。
2. 审计旧页面。
3. 完全废弃旧识别页面。
4. 保留首页与选图功能。
5. 新建 RecognitionScene。
6. 重建完整全屏页面空间。
7. 接入真实 AI Orb。
8. 恢复完整 WaterWorld 背景。
9. 接入 Orb Energy。
10. 完成 Photo Contact。
11. 完成 Perimeter L1–L4。
12. 完成外围持续运转。
13. 完成真实 Fish Branch。
14. 完成 Contour 绘制。
15. 完成1000ms稳定。
16. 完成真实中文揭晓。
17. 完成 Result Handoff。
18. 完成原始分辨率 API36 视觉验收。
19. 自主修复所有发现的问题。
20. 生成最终 Debug APK。
21. 上传所有证据。
22. 普通 Fast-forward 提交 Main。
23. 更新专项 Issue 和 Persistent Goal。

**不能以任何中间阶段作为最终完成。**

尤其不能因为：

- 新页面已经显示；
- Orb 已经出现；
- Shader 已经编译；
- Perimeter 已经有 Draw Call；
- 识别业务已经完成；
- 86项或更多基础测试通过；
- API36 功能测试通过；
- APK 已经构建；

就宣称达到高保真目标。

最终必须用原始分辨率真实运行截图、连续动态证据、参考图对照和完整真实业务回执证明效果。

发现画面偏离参考图，必须继续修复。

**最终完成标准：用户选择真实钓鱼照片后，旧识别页面不再出现，直接进入全新 RecognitionScene。页面完整呈现冻结的水下场景、正确大小的真实 AI Orb、从 Orb 发出的能量、照片四周完整动态水光、外围能量分流、鱼体轮廓绘制和真实中文鱼种揭晓。整个流程真实、连续、稳定，达到冻结高保真参考图的视觉方向。**

现在从 V0 开始，完成合同和准入后立即进入 V1，随后自动推进 V2–V6。

不得等待用户逐阶段批准。

不得重复进行已经完成的资源拆解。

不得重新开发已经成熟的模型和渲染内核。

**直到 V6 全部通过、Main 归档完成、APK 和视觉证据全部交付，才允许结束本任务。**

---

# V0 审计附录：参考资源路径核验

原始任务正文所列视觉母图路径 `app/src/main/assets/models/水光触达鱼体：水下生态轨迹.png` 在 Main `fb39ef1f0967f334594169504c6e313e3f4906ec` 中不存在。具有指定 SHA256 的冻结参考母图实际位于：

`docs/ai-orb-integration/p0-01/references/水光触达鱼体：水下生态轨迹.png`

SHA256 为 `4c2c111c851782a740e10e9ae72340a6f1da7b12f83b9550ca6853fac2984a84`，尺寸为 1672×941，RGB。该图是视觉验收参考，不复制到生产 assets 或 APK。

当前真实生产背景加载常量为 `water_world_v2_1/tab2_underwater_bg.png`；对应文件 SHA256 为 `f3dc1549919f48f939df5a6cf5baf18fb6846164c6f857df8e20cfe247b495ba`。原始 WaterWorld 背景 `water_world_v2_1/01_REUSED_ASSETS/01_BACKGROUND/background.png` SHA256 为 `291e38407d556ac0cb8d9b85f6b5c72b5f66cda61075f7fcde24ee9f837705a2`。V1 场景实现应沿用现有生产渲染器和资产加载合同，并以截图验收确认其最终裁切与参考方向。
