# F2 R1 实现报告

**Source SHA:** `05916587539fda9ea02d83d717193a94e094bb69`（基线即最终提交基线，未引入额外提交）
**唯一生产 Renderer:** `Tab2WaterWorldSceneRenderer`（未新增第二套）

## 一、六阶段执行情况

| 阶段 | 内容 | 状态 | 证据 |
|---|---|---|---|
| 一 | 生产源码与视觉基线锁定 | 完成 | `R1_BASELINE_LOCK.json`、`R1_ROOT_CAUSE_REPORT.md`、`R1_SOURCE_TO_GPU_MAPPING.json` |
| 二 | 透明水体横截面重构 | 完成（源码级） | 5 采样横截面 + 22 floats/顶点 + Beer-Lambert |
| 三 | Orb 表面释放与能量汇流 | 完成（源码级） | 球面弧线发射 + 粒子同源 |
| 四 | 外围水光有机分层融合 | 部分 | B03/B04 edge-hug，独立 cross-section |
| 五 | 寻鱼光丝连续性 | 完成（源码级） | 三层光路共享同一路径与进度 |
| 六 | 视觉验收/性能/APK | APK 完成，视觉验收阻断 | `F2_R1_APK_MANIFEST.json`、`F2_R1_GATE_RESULTS.json` |

## 二、核心源码修改

### 1. `PerimeterIndependentMeshBuilder.kt`（+134 / −57）

- `FLOATS_PER_VERTEX`: 15 → 22，新增 `CROSS_SECTION_SAMPLES = 5`。
- 每个中心线采样点由 2 顶点扩展为 5 顶点，横向偏移 `(crossU − 0.5) × totalWidth`，
  厚度按 `THICKNESS_PROFILE = [0.05, 0.55, 1.00, 0.62, 0.08]` 分布，形成"边缘透明 → 中间厚"的真实水体剖面。
- 新增逐顶点 `aSurfaceNormal`（沿横截面倾斜，用于 Fresnel）、`aOutwardNormal`、`aLocalProgress`。
- `SECONDARY_LEFT/RIGHT` 增加 edge-hug 偏移，把次级水带拉回到照片边缘可见区。
- 保持原有 SVG 三次控制点、自适应细分、独立中心线、独立宽度 Profile、Geometry Fingerprint 不变。

### 2. `PerimeterWaterLightRenderer.kt`（+11）

- VAO 新增 attribute 7–11 的 `glVertexAttribPointer`，偏移 60/64/68/76/80 字节。

### 3. `TaskWaterLightShaders.kt`（+28）

- 顶点着色器读取 `aCrossSectionU / aThicknessPx / aSurfaceNormal / aOutwardNormal`，
  并将 `vArcU.y` 直接取 `aCrossSectionU`，使片段阶段 `u` 具备真实 5 点插值。
- 片段着色器新增厚度驱动吸收：
  `effectiveThickness = vThicknessPx * (0.6 + 0.4 * bodyEnv)`，`transmittance = exp(-0.0018 * d)`，
  仅衰减 `bodyCrossSection`，**不触碰 `bodyCoverage`**。

### 4. `TaskEnergyGeometry.kt`（+67）

- 新增 `orbSurfacePointPx()`：以 `orbCenterPx` 与 `orbDiameterPx` 计算真实球面弧点。
- 新增 `evaluateEmissionBlendedPx()`：前 `ORB_SURFACE_ARC_FRACTION = 0.16` 路程沿球面，smoothstep 过渡到 authored 路径。
- `buildRibbonVerticesNdc()` 改用混合发射点。

### 5. `TaskEnergyRibbonRenderer.kt`（+2 / −2）

- 粒子发射改用 `evaluateEmissionBlendedPx`，使粒子与流线共用同一几何与同一时钟。

### 6. `FishEnergyBranchRenderer.kt`（+17 / −6）

- 新增 `energy_glow` 层（`halfWidth = 0.0205 × photoScale`，`opacity = 0.42`），
  片段着色器新增柔性能量辉光分支，三层共享同一 Bézier 与同一 `renderProgress`。

## 三、测试同步更新（契约变更，非降低门槛）

顶点布局由 15 → 22 floats、2 → 5 采样，属**契约升级**，两个测试的索引假设必须同步：

- `Stage04_05SvgPathCompilerTest`：改为断言 22 floats、5 cross-section samples、
  `crossSectionU` 五等分序列、同一样本内进度一致（横截面不扭转）。
- `F2RuntimeContractsTest`：B15 采样点由 `sampleIndex * 2 * stride` 改为横截面中心顶点
  `(sampleIndex * 5 + 2) * stride`。

> 未删除任何原有断言，未放宽任何阈值。B03/B04 与 B02 的 ≥90% 分离度、≥80% 5px 间隔断言原样通过。

## 四、测试与环境

| 项目 | 结果 |
|---|---|
| `verify_p0_02_runtime_assets.py` | PASS（180 资源 / 4 模型） |
| `verify_f2_runtime_contracts.py` | PASS |
| `:app:compileDebugKotlin` | PASS |
| `:app:testDebugUnitTest --rerun-tasks` | **131 passed / 0 failed / 0 error / 0 skipped** |
| `:app:assembleDebug -Pf2Arm64Only=true` | PASS，100,083,724 bytes |
| `:app:compileDebugAndroidTestKotlin` / 实机 instrumentation | **未执行**（无 Android 运行时） |

环境修正（非代码问题）：

1. 沙箱预置 `/root/.gradle/init.gradle` 语法错误且与 `FAIL_ON_PROJECT_REPOS` 冲突 → 移除。
2. 默认 JDK 20 无法支撑 Robolectric + SDK 36 → 切换 Temurin **JDK 21**（与 CI 一致）。
3. 仓库未提交 `debug.keystore`（被 gitignore）→ 按 CI 相同 `keytool` 命令本地生成。

## 五、明确未完成项

1. **KF01–KF06 原生分辨率截图未捕获。** 沙箱无 `/dev/kvm`、无 GLES3 Android 表面，生产 Renderer 无法真正跑帧。
   未使用任何静态图、SVG 或模拟图替代。
2. **A/B 参考图逐 ROI 差异分析未执行**，原因同上。
3. **性能数据未采集**（帧间隔、GPU/CPU 帧时间、Draw Call、显存）。
4. **未推送远端。** `gh` 未认证，且本环境无法完成 GitHub 写入；未创建新分支规避。
