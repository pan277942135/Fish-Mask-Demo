# F0.1 资源准入审计

**Task:** `FISH_MASK_F0_1_RESOURCE_VISUAL_MAPPING_ORB_REUSE_EVENT_CONTRACT`

**审计基线:** Fish-Mask-Demo Main `e51f08c0a164c797f51a7efcb9f18c2c5427e273`
**状态:** `PARTIAL`，等待用户审查。当前资源路径不满足 Stage 05 的 R06 照片到鱼体合同，且 B05/B06 与外围水光职责冲突。

## 本轮结果

- 从冻结的 F0 ZIP Manifest、SVG、JSON、PNG 与材质配置生成 A01–A15、B01–B18 共 33 项映射；每项列出真实 ZIP 路径、原生尺寸、Alpha/coverage 摘要、颜色、归一化区域、职责、层级、宽度、运动和证据置信度。详见 [资源映射表](RESOURCE_VISUAL_MAPPING_V1.0.md) 与 JSON。
- 保留两张 941×1672 原图作为 `REFERENCE_ONLY`。没有将整张参考图作为运行时纹理，也未核对源图 SHA256。
- 生成 A/B 两组透明叠加、原图合成、逐项 contact sheet、Alpha 检查及外围局部放大图。叠加图只是离线映射证据，不是 GLES 运行截图或高保真验收。
- 按 Fish-Mask Main 和精确 AI-Orb-Demo commit `35f5e735d1ba2570968447ece20ffed60d2a0069` 锁定现有 Orb、WaterWorld、环境植被、焦散和 Resident 的来源与渲染责任。历史 AI Orb 中的五条 R06 曲线是 Orb-local 3D Resident 光带，不是照片到鱼体的五条寻鱼路径。
- 冻结 B02–B18 的可见职责和材质输入职责，并给出真实 receipt 门控的 Stage 04–05 事件合同。Stage 05 的原始路径接线因 R06 语义资产未找到而保持阻断。

## 预览

| A — Orb Energy Release | B — Photo Perimeter Waterlight |
|---|---|
| ![A 合成预览](previews/A_REFERENCE_COMPOSITE.png) | ![B 合成预览](previews/B_REFERENCE_COMPOSITE.png) |

![B 外围局部放大](previews/B_PERIMETER_DETAIL.png)

![B05/B06 原始路线审计图](previews/B_UNRESOLVED_PATHS_COMPOSITE.png)

主要 B 合成图叠加了边缘、独立角部几何与稀疏 sprite；B05/B06 因源路径不符合外围职责而没有混进主外围图。它们保留在独立的 [RGBA 路线审计叠加](previews/B_UNRESOLVED_PATHS_OVERLAY_RGBA.png) 和上图中，可直接看到两条原始路径分别斜穿照片内部。B02 只显示从底部接触点开始的部分传播，不把整条圆角闭合几何当作完整可见边框。B07–B10 的独立角部原始尺寸仍需结合真实 photo radius 校准。B16 是 L8 光晕输入，在 composite 中不作为色块直接绘制。

## 资产责任摘要

- 一个生产 GLES host：`Tab2WaterWorldCanvas`；一个 Tab 2 场景协调者：`Tab2WaterWorldSceneRenderer`。
- 一个既有 WaterWorld scene graph / 一个 Orb volume renderer：`WaterWorldStaticRenderer` 调用 `OrbFluidVolumeRenderer.drawVolumeOnly`；不新增独立 `AIOrbScene` 或第二个 Orb shell。
- 生产外围绘制者是现有 `PerimeterWaterLightRenderer`。F0 A/B 新资源尚未接入该 renderer。
- WaterWorld 环境 BACK/FRONT 水草、Orb Resident 后层/前层、Orb 内部焦散、环境水体焦散属于不同既有资产与 pass，不可合并成新背景图或以普通模糊光代替。
- `FishEnergyBranchGeometry` 当前可从有效闭合 Mask contour 和照片外围实时生成动态 branch；它不是 AI-Orb-Demo R06 原始路径，不能冒称 R06 已复用。

## 下一轮开发入口

用户审阅后，先处理 `reports/RESOURCE_COVERAGE_REPORT.md` 列出的材质绑定与 B05/B06 路径冲突，再依据：

1. [RESOURCE_VISUAL_MAPPING_V1.0.json](RESOURCE_VISUAL_MAPPING_V1.0.json)
2. [ASSET_REUSE_MATRIX_V1.0.md](ASSET_REUSE_MATRIX_V1.0.md)
3. [B02_B18_RENDER_RESPONSIBILITY_V1.0.md](B02_B18_RENDER_RESPONSIBILITY_V1.0.md)
4. [STAGE04_05_DYNAMIC_EVENT_CONTRACT_V1.0.md](STAGE04_05_DYNAMIC_EVENT_CONTRACT_V1.0.md)

不要为通过本轮而改写 Orb、WaterWorld、植被、焦散或 R06。若后续获得真实 R06 路径来源，再恢复 `PATH_TO_FISH` 接线。

## 校准边界

参考图中的光效与照片像素已经融合，不能精确反推出每个独立 pass 的 alpha。B 参考 frame 坐标为对原图的视觉测量，需由运行时 `PhotoFrameGeometry` 变换替代。透明叠加的 Sprite 位置/尺寸、局部流相和颜色强度都属于预览估计。真机/GPU 的折射、混合、动态纹理和帧时序校准未执行。

## 证据与验证

`F0_1_VISUAL_EVIDENCE_PACK.zip` 包含本目录文件、九张 PNG 预览和原始参考 PNG 副本；原图副本按原字节写入包，没有 SHA256 校验。资源 ZIP CRC、PNG 解码尺寸、透明 overlay、Evidence ZIP CRC 与重复 entry 检查见 [验证报告](reports/F0_1_VALIDATION_REPORT.md)。

本轮只新增 `design/stage04-05-waterlight/f0.1/` 内容；生产代码修改 0，Orb 重做 0，APK 生成 0，GPU 集成与设备测试未执行。到此暂停，等待用户审查，不自动进入 Stage 04–05 生产代码开发。
