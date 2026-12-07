# F2 R1 证据索引

**Source SHA:** `05916587539fda9ea02d83d717193a94e094bb69`
**最终状态:** `PARTIAL_SOFTWARE_CANDIDATE_VISUAL_GATE_NOT_VERIFIED`
**用户真机验收:** `USER_DEVICE_QA_PENDING`

## 一、证据包

| 文件 | 大小 | SHA256 |
|---|---|---|
| `F2_R1_FINAL_EVIDENCE.zip` | 67,769 B | `1a414a9f55640096105a6b3773d6bb1921c29df4be9b67a297287de732d7617a` |
| `../app/build/f2-delivery/Fish-Mask-Demo-F2-R1-arm64-v8a-debug.apk` | 100,083,724 B | `db91e94bdb2c0c56800499141ccdad752e1a322132c4c3299ba19ed90b9f3ac7` |

`F2_R1_FINAL_EVIDENCE.zip` 内含 `SHA256SUMS`（53 条），打包脚本在写出后重新解压逐条校验，
53 / 53 全部一致；`SHA256SUMS` 文件记录的是 ZIP 自身摘要。

## 二、包内结构

```
EVIDENCE_MANIFEST.json          汇总：最终状态、门禁计数、JUnit、APK 身份
SHA256SUMS                      53 个文件的逐文件摘要
apk/F2_R1_APK_MANIFEST.json     APK 身份与闭包清单
reports/R1_BASELINE_LOCK.json   源码/远端 SHA 锁定，worktree clean，祖先校验
reports/R1_ROOT_CAUSE_REPORT.md RC-01 ~ RC-04 根因与修复映射
reports/R1_IMPLEMENTATION_REPORT.md  六阶段执行情况与逐文件改动量
reports/R1_SOURCE_TO_GPU_MAPPING.json 22 floats 顶点布局 → 12 个 attribute
reports/F2_R1_GATE_RESULTS.json R1-G01 ~ R1-G15 判定
reports/F2_MESH_GEOMETRY_CONTRACT.json 等 5 份运行时契约
tests/junit-summary.json        131 用例总分（含 38 个报告明细）
tests/junit-xml/*.xml           原始 JUnit XML，38 份
tests/NOT_CAPTURED.json         全部未采集项，逐条写明原因与门禁归属
```

## 三、门禁判定（15 项）

| 状态 | 数量 | 门禁 |
|---|---|---|
| PASS | 7 | G01 基线锁定、G02 资源接线、G03 多采样横截面、G04 透明水体材质、G05 B15 零覆盖、G14 ARM64 APK、G15 证据完整性 |
| PARTIAL | 4 | G06 Orb 表面释放、G07 外围水光分层、G08 寻鱼光丝、G13 JUnit（AndroidTest 未执行） |
| BLOCKED | 4 | G09 生产 Renderer 全流程、G10 KF01–KF06 视觉验收、G11 API36 运行、G12 性能与生命周期 |

> PARTIAL 与 BLOCKED 的唯一共同原因：本沙箱无 `/dev/kvm`、未安装 Android SDK 模拟器包、无 GLES3 表面，
> 生产 GLES 渲染器无法出帧。**未使用任何静态图、SVG 或模拟图替代真实截图。**

## 四、软件测试

| 项目 | 结果 |
|---|---|
| `:app:testDebugUnitTest --rerun-tasks` | **131 / 131 通过**，38 份报告，0 失败 / 0 错误 / 0 跳过 |
| `verify_p0_02_runtime_assets.py` | PASS（180 运行时资源 / 4 模型） |
| `verify_p0_02_runtime_assets.py --apk` | PASS（APK 内资源闭包一致） |
| `verify_f2_runtime_contracts.py` | PASS（B02–B10 源码路径与生产消费方连通） |
| `:app:assembleDebug -Pf2Arm64Only=true` | PASS，100,083,724 B |
| `apksigner verify` | PASS，v2 方案，CN=Android Debug |
| ZIP 完整性 / 内嵌 40 位 SHA | PASS / PASS |

## 五、复现命令

```bash
# 资源与契约
python3 scripts/verify_p0_02_runtime_assets.py
python3 scripts/verify_f2_runtime_contracts.py

# 单元与 Robolectric
./gradlew --no-daemon :app:testDebugUnitTest --rerun-tasks

# ARM64 APK 与签名
./gradlew --no-daemon :app:assembleDebug -Pf2Arm64Only=true
python3 scripts/create_f2_apk_manifest.py \
  --apk app/build/f2-delivery/Fish-Mask-Demo-F2-R1-arm64-v8a-debug.apk \
  --source-sha 05916587539fda9ea02d83d717193a94e094bb69 \
  --output app/build/f2-delivery/F2_R1_APK_MANIFEST.json

# 重新打证据包（含逐文件校验）
python3 design/stage04-05-waterlight/f2/r1/tools/package_r1_evidence.py \
  --source-sha 05916587539fda9ea02d83d717193a94e094bb69
```

## 六、未完成项

1. KF01–KF06 原生分辨率截图、A/B 逐 ROI 差异、性能计数全部 `NOT_CAPTURED`（详见 `tests/NOT_CAPTURED.json`）。
2. 三个 API36 Actions 作业未在本沙箱执行；需 Exact-HEAD 托管运行。
3. **未推送远端**：`gh` 未认证，候选提交仅存在于本地工作区，因此（a）门禁结果 R1-G01 的"基线锁定"成立，
   但仓库历史未新增提交；（b）`main` 仍是 `0591658`，未来推送必须普通快进。
