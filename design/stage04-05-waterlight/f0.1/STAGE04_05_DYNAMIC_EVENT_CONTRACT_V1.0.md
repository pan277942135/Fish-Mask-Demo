# STAGE 04–05 DYNAMIC EVENT CONTRACT V1.0

## 状态与事实来源

本合同复用 Fish-Mask Main 现有单 GLES host、Orb/WaterWorld scene、`TaskEnergyController`、render receipts、perimeter renderer 和 contour branch。AI-Orb-Demo 精确 commit 中有 `AIOrbScene` source，但 Fish-Mask Main 当前没有其生产 class/callsite；因此事件生产者必须是当前 Tab2 scene 中已存在的真实渲染/模拟所有者，不可假设历史独立 Scene 正在运行。

合同链：

`ORB_RELEASE → PHOTO_CONTACT → PERIMETER_START → PERIMETER_READY → PATH_TO_FISH`

状态推进必须由有效 receipt 驱动。单调时间只推进被 receipt 激活的渲染状态，不可用一组延时器伪造触达、闭环、R06 路径到达。

## 事件契约

所有事件遵守 [JSON Schema](STAGE04_05_EVENT_SCHEMA_V1.0.json)，并携带当前 `OrbReceiptIdentity` 的完整字段：`hostInstanceId, sessionId, contextEpoch, photoGenerationId, taskId, replayToken, layoutRevision`。`photoGeometryRevision` 必须等于 identity 的 `layoutRevision`。`timestampMonotonicMs` 从 receipt `timestampNs / 1_000_000` 转换，禁止 wall clock。

| 事件 | 唯一 source → target | 真实触发条件 / payload | 接受条件与输出 |
|---|---|---|---|
| `ORB_RELEASE` | 当前 `Tab2WaterWorldSceneRenderer`/`TaskEnergyController` → `TaskEnergyTimelineAdapter` | 有效的 `OrbEnergyOutputReceipt`：Orb、volume、composite、energy frame ID 相同；释放起点 `originPx`、由 live `PhotoFrameGeometry` 得到的 `photoTargetPx`、`releaseDirection=(photoTarget-origin).normalized`、来自该帧 `TaskEnergySnapshot` 的 `energyIntensity`、`releaseProgress`、vertex/draw count、monotonic `timestampNs`、`glError` | 必须由 `isValidOrbEnergyOutputReceipt` 通过，identity 完全匹配且 `glError=0`。其 anchor 映射为照片局部归一化，不缓存固定屏幕像素。只有新 `eventId` 接受一次。 |
| `PHOTO_CONTACT` | `TaskEnergyRibbonRenderer` / scene receipt aggregator → `PerimeterWaterLightRenderer` | 有效 `PhotoEnergyContactReceipt`：当前照片 `PhotoFrameGeometry`、底边接触 anchor、stream endpoint、照片/外围实际 draw frame、contact time/strength、refraction snapshot 和 geometry revision | 复用 validator：同 identity；照片、外围、接触与 refraction 是同 frame；实际端点误差 ≤1.0 px；releaseProgress ≥0.999；接触高光确有 draw；GL 无错。A09 只可在该 receipt 后激活。 |
| `PERIMETER_START` | `TaskEnergyTimelineAdapter` → `PerimeterWaterLightRenderer` | PHOTO_CONTACT receipt 已接受；输入为 live photo bounds/radius、边界版本、底边 contact anchor、每侧弧长表、flow/normal/coverage/LUT material handles | 左右两侧从 contact 分开推进。每层保有独立宽度、alpha、phase 和 reveal interval。B02 只是边缘路径/覆盖 guide；不得全边等宽同时亮。B05/B06 只有修复/确认来源后才能接入。 |
| `PERIMETER_READY` | `PerimeterWaterLightRenderer` receipt tracker → Stage 05 gate | `PerimeterFlowSequenceReceipt`，由每帧真实 perimeter draw 汇总 | 复用 Main gate：同 identity、连续帧、flow clock 单调、至少 24 帧/250ms、L1/L2/L3/L4 draw 有效且无 GL error。此 receipt 只证明当前 runtime 的持续动态 perimeter draw，不代表截图通过，也不代表 R06 存在。 |
| `PATH_TO_FISH` | `PERIMETER_READY` receipt → R06 path adapter（**当前阻断**） | 需原始 photo-to-fish path ID、path geometry/source revision、path coordinate space/direction、真实 fish contour target anchor、对应 session/perimeter receipt | 当前没有找到可被授权的 R06 照片到鱼体路径。不得以 AI Orb 的 C01/G01/G02/A01/A02 Orb-local 3D Resident 曲线代替，不得把 `FishEnergyBranchGeometry` 实时生成的其他 path 冒称 R06。故当前不得发出该事件，Stage 05 保持 blocked。 |

### Stage 04 视觉边界

PERIMETER 开始于真实 PHOTO_CONTACT。Path 依据 live frame 的 bounds/radius 建立弧长坐标，底边 contact 后左右分流，依次跨过角部、向上推进。顶部 join 只有真实 join geometry/frame receipt 到达时触发。任一时刻都可以是局部、不同步、不同宽/亮的活动弧；取消可局部衰减或回收。Stage 04 不画完整鱼体轮廓，不因单个 timer 到点而宣布边框完成。

### Stage 05 边界与 R06 阻断

恢复真实 R06 path source 后，一次最多选择 1–2 条原始路径：由真实周界 anchor 指向真实 Mask contour anchor，使用 1–2 条断续细金色光丝和沿线透明水滴；按已有合同目标舒展 350–450ms、局部回收 690–950ms。上述时长是未来路径运动目标，不是已核验的 R06 资产属性，也不授权在本轮重绘路径。不得点亮五条路径、显示完整金色鱼体或提前揭晓鱼种。没有原始 path 身份与几何时，合同 Gate 为 `EVENT_CONTRACT_BLOCKED`。

## 事件身份、幂等与恢复

- 唯一键：`identity + eventId`；推荐 `eventId = sessionId/photoGenerationId/taskId/eventType/sequence`。同键同内容为幂等重放，只返回既有结果；同键不同 payload 是冲突，转 `FLOW_FAILED/DUPLICATE_EVENT_CONFLICT`。
- 顺序：同身份事件 sequence 严格递增；时间戳不得倒退。允许阶段间隔，但不允许越过上游 receipt gate。阶段 event 的 sequence 不要求相邻，per-frame draw receipt 另按 `frameId` 检查连续性。
- 隔离：任何 `hostInstanceId/sessionId/contextEpoch/photoGenerationId/taskId/replayToken/layoutRevision` 不匹配的 receipt 都过期并丢弃。照片更换、Layout 改版、GL context epoch/replay token 改变会取消旧会话、清空缓存/局部动画与 receipt latch，再按新 live layout 开始。
- 暂存：下游 renderer 尚未 ready 时，只允许按同一个完整 identity 暂存有上游真实 receipt 的事件；每个 eventId 仅一项且保持原顺序。renderer 准备后重新校验 identity、时间戳、布局版本和上游 receipt；过期或版本不符就丢弃，禁止合成补发。
- 中断：Activity pause 按现有 scene clock pause/resume 语义暂停时间，不跳进度；context loss 使 GL 资源 receipt 失效，必须恢复并重新取得真实 draw receipt。用户取消/换图立即发 `FLOW_CANCELLED` 并清掉活动弧；失败不得落入下一阶段。
- 超时：实现须对“等 photo upload/layout、contact receipt、renderer ready、perimeter draw receipt、R06 source/path”各门配置 timeout。到期只转 `FLOW_FAILED/TIMEOUT_<GATE>` 并保留最后一份 receipt/breadcrumb；不触发下游事件。时长应取现有运行参数并以运行日志校准，本合同不臆造固定完成延时。
- 失败：无效 frame、GL error、缺少材质输入、identity 不同、资源不存在、单调时钟回退、receipt gap 超限或异常均停在当前 gate，附事件 ID、identity、frame ID、时间戳与原因；只有明确恢复且新 receipt 通过后才能重试。

## State / receipt flow

```mermaid
flowchart TD
    A[Existing Orb V3 volume + TaskEnergy state owner] -->|valid same-frame OrbEnergyOutputReceipt| B[ORB_RELEASE]
    B -->|live photo bounds + stream reaches edge; PhotoEnergyContactReceipt valid| C[PHOTO_CONTACT]
    C -->|identity + layout revision + arc table| D[PERIMETER_START]
    D -->|B02 partial left/right arc + independent lanes; actual GL draws| E[PerimeterFlowDrawReceipt sequence]
    E -->|same identity, >=24 contiguous frames, >=250ms, L1/L2/L3/L4, GL=0| F[PERIMETER_READY]
    F -->|requires resolved original R06 photo-to-fish path| G{R06 source available?}
    G -->|yes: select 1-2 real paths, real contour target| H[PATH_TO_FISH]
    H --> I[1-2 intermittent gold filaments + transparent droplets]
    G -->|no: current audit result| X[EVENT_CONTRACT_BLOCKED; stop at Stage 04]
    B -->|new photo/layout/context/replay| CXL[FLOW_CANCELLED; clear stale events/receipts]
    C -->|photo/session changed| CXL
    D -->|photo/session changed| CXL
    E -->|invalid draw, timeout, GL/resource failure| ERR[FLOW_FAILED; keep evidence; no next state]
    B -->|duplicate same key and payload| IDEM[Return existing receipt; no second activation]
    B -->|same key with different payload or stale identity| ERR
    D -->|renderer not ready| Q[Buffer only same-identity receipt event; revalidate before drain]
    Q -->|identity/geometry still current| D
    Q -->|expired or changed| CXL
```

`PERIMETER_READY` 是 receipt gate，不是对主观“看起来完整”的判断；仍需后续 GPU/视觉验收。本轮没有执行运行时验证。
