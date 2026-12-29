# 历史 bug → CI 检查对照审计（2026-12-29 首版）

来源：2026-12-28 Bob 批准进每日代码循环池子（Boris Cherny 老代码库提示词：
看每个历史 bug/回归，写能拦住的 CI 检查，优先类型/lint）。
本表只做对照：每条历史回归现在有没有检查拦得住、缺口在哪、建议加什么。
**动发版门禁（新增/改严检查）算中风险，等 Bob 定，本表不直接改 CI。**

现有检查面（2026-12-29 实测）：

- `build-apk.yml`（push/PR 触发，per-commit 门）：`assembleDebug` +
  `testDebugUnitTest` 一次 Gradle 调用、APK 签名/manifest 核验、
  `scripts/lint-design-tokens.sh` 设计 token lint。
- `smoke-test.yml`（构建完成后 workflow_run + nightly）：模拟器冒烟
  `scripts/smoke.sh`（3625 行，testTag 定位断言 + 截图存档）；
  失败不阻塞 publish-ota。
- `smoke-matrix.yml`（手动 dispatch + nightly）：多配置矩阵，
  `layout_check.py` 几何不相交断言、`a11y_check.py`。
- `publish-ota.yml`（手动 dispatch）：`build_run_id` 钉死取包并核验
  run 结论/workflow 名/build job 结论；版本号从 APK aapt 解析。

## 对照表

| 历史回归 | 现在拦得住吗 | 证据 / 缺口 | 建议检查（待 Bob 定） |
|---|---|---|---|
| 687/692 应用中心打开即崩：巨型组合函数 ART VerifyError 寄存器溢出（两次） | ❌ 无 | `scripts/`、`.github/` 无函数大小检查（2026-12-29 grep 实测）；拆分全靠人工，692 是 687 拆完一天后复发 | **最高优先**：CI 加组合函数规模 lint（行数或字节码方法大小阈值，先量现存最大函数再定线），超线 fail |
| 665 应用中心列表整片空白（底部栏全高 Box 把列表挤成 0 高，连发三版） | ✅ 冒烟拦 | `smoke.sh` ac_list 段断言列表高度/节点（668 加）；但冒烟失败不阻塞发版 | 无需新检查；是否把冒烟升为发版门属门禁改动，另议 |
| 646 账单卡「应还 [金额]」占位符漏到界面 | 🟡 部分 | 模型输出三条路径已堵 + 单测覆盖占位清洗（SmartCardPrepTest 等）；新路径仍可能漏 | 单测加占位符模式（`[...]` 内部标记）对全部卡片文案出口的统一断言 |
| publish-ota 选包劫持（494 抢并行分支包、310 探针包误发、374 旧构建 tag 已存在） | ✅ 基本拦 | `build_run_id` 钉死 + 核验（publish-ota.yml Resolve build run 步）；残留：手动 dispatch 不传 id 时回退「最新成功构建」，竞态窗还在 | 回退路径加 head_branch=main 过滤，或去掉回退、强制钉死 |
| 升版漏改 versionCode（603 升版首提交、2026-10-19 v0.68.71/72） | 🟡 部分 | publish-ota 从 APK 解析版本号写 update.json，不会写错；但升版提交本身无断言，漏改要到 dispatch 才暴露 | build job 加断言：versionCode > 上一个 release tag 的 versionCode（或与 CHANGELOG 顶部条目一致） |
| 设计 token 偏离（386 标签偏离轴线 13.6dp、间距随机数值） | ✅ 拦 | `lint-design-tokens.sh` 在 build-apk design-lint job 对新增行检查 | 存量逐步收敛即可 |
| 未用 import 堆积（693 拆分残留 97 处，2026-12-29 循环删） | ❌ 无 | Kotlin 编译只 warning 不 fail，拆分/重构后残留无人拦 | detekt UnusedImports 或编译器警告升 error（只升 unused import 一类） |
| rail 字母截断（563/565/566 三次修法被真机证伪） | ❌ 无 | 冒烟有截图存档但无字形完整性断言；裁剪层问题只能真机看 | 冒烟截图加 rail 区像素检查（字母下半部非空）——可行性待验证 |
| 横屏搜索框被键盘挡（694 兜底抬升真机仍挡、695 搜索框与状态栏重叠） | 🟡 部分 | 冒烟有输入态定位断言（清除钮/胶囊 testTag），无「搜索框在键盘上方/不压状态栏」的几何断言 | smoke 输入态段加搜索框 bounds vs ime 顶边、状态栏底边的几何断言（layout_check.py 同款） |
| 重复点 AI 签崩溃（681→682）、搜索返回键不清空（680→681） | 🟡 部分 | 有应用中心单测（AppCenterMagTest 等）；手势/返回路径靠冒烟与真机 | 冒烟补「重复点同一签」「输入态按返回」两段路径断言 |
| 字母导航四处同步（首页竖/横、应用中心竖/横改一处漏一处） | ❌ 无 | 纯纪律，无自动检查；共享代码改了不等于四处生效 | 单测断言四处调用点关键参数一致（需先把参数抽成可测常量） |
| 刘海/状态栏避让（CUTOUT_SPEC 逐项人工查） | 🟡 部分 | 矩阵有横屏/平板腿 + layout_check 几何断言；挖孔两种旋转方向未覆盖 | 矩阵加挖孔机模拟腿（display cutout emulation） |
| APK 签名/manifest 异常 | ✅ 拦 | build-apk Verify APK signature and manifest 步 | — |

## 结论

- 已拦住：列表空白（冒烟）、设计 token、选包劫持（钉死路径）、签名/manifest。
- 部分：占位符、升版漏 versionCode、键盘遮挡、崩溃/返回路径、刘海避让。
- 没拦住且已复发过：**巨型组合函数 VerifyError**（两次崩溃、承诺的大小门禁
  未落地）——建议第一个做；其次未用 import lint（便宜、零误报面小）。
- 以上建议项动 CI/门禁的，按中风险等 Bob 点头后逐项落地；
  纯单测补充（占位符统一断言）属低风险，可进循环池子排队。
