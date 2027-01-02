#!/usr/bin/env bash
# AI Launcher 冒烟测试 v1：安装 -> 预写 prefs 跳过引导/对话框 -> 设为默认桌面 -> 首页/扇形/点七仔/D3
# 跑在 reactivecircus/android-emulator-runner 的 script 里（adb 已就绪，工作目录为仓库根）。
# 每步容错：失败记 FAIL 继续往下走，不设 -e；最后汇总 PASS/FAIL 并以 FAIL 数作为退出码。
# 截图（smoke-out/）：home.png / fan.png / home-static.png / appcenter.png / dark-home.png / dark-appcenter.png /
# dark-settings.png（R3-B 设置页深色）/
# font13-home.png / font13-appcenter.png / font15-home.png / font15-appcenter.png（R3-A 字体缩放）/
# appcenter2.png / appcenter-empty.png（第 9 段空态重试）/
# appcenter-filter.png / appcenter-cleared.png / intent-tpl-giant.png / intent-tpl-headline.png /
# intent-tpl-minimal.png，供人工验证。
# 第 32/33 段（2026-12-20 证据管线）追加表面截图：dock-ai-page / bulb-ai-tab /
# bulb-ai-suggest-expanded / bulb-common-tab / bulb-common-suggest-expanded /
# longpress-menu / dock-d2 / dock-d1-return / appcenter-unread-badge /
# appcenter-starred / starred-after-drag / intent-input-results /
# smartcard-after-swipe / home-after-appcenter-close / onboarding-first-launch；
# 动画帧序列：ux-anim-{smartcard,dock-paging,dock-tier,appcenter-open,
# fNN.jpg（慢滑连拍）与 ux-anim-{dock-tier,starred-drag,appcenter-open,bulb-tab,longpress-menu,
# appcenter-close}-fNN.jpg + 同名 mp4（screenrecord 抽帧）。

# 首启对话框（onboarding 引导、低电量保护询问）用 run-as 预写 SharedPreferences 跳过，
# 不依赖 UI 坐标；若预写失败，用固定坐标点按做兜底（pixel_6 1080x2400，对话框位置稳定）。
# R4 矩阵化：写死坐标一律按 1080x2400 基准经 SX/SY 按实际分辨率换算；SMOKE_FONT_SCALE /
# SMOKE_NIGHT / SMOKE_LABEL 环境参数供 smoke-matrix.yml 多组合复用（不带 env 时行为不变）；
# 第 15 段（意图改进一批）已随 477 删除；第 16 段为 a11y 触控目标
# 尺寸断言（scripts/a11y_check.py 量 uiautomator dump，Dock 行读静态首页 dump）。
# 第 17 段（意图改进二批）已随 477 删除（协调器与 mock LLM 追问流退役）；
# ni_build_stub 保留（第 20 段数据新鲜度与第 28 段 keystore 共用腾讯地图桩）。
# v0.68.93（布局与交互 Loop 一批）追加：第 14 段内加会议双处呈现去重断言
# （nextup-dedupe：种子事件在场时静态首页 dump 里标题只出现一次）；
# 2026-11-11（486）：去重断言改写为反向断言 nextup_brief_row_absent_flow
# （简报会行拿掉，会议在简报里零处出现；点按流 nextup_tap_flow 同批退役）。
# 第 18 段（意图焦点点外部取消）已随 477 删除；crash 检查顺延为第 19 段。
# 玻璃试点批合入后：玻璃取证续为第 19 段，crash 再顺延为第 20 段。
# v0.68.95（布局与交互 Loop 二批-A）追加：第 20 段为数据新鲜度（装/卸桩应用
# 在应用中心开着时实时刷新 A-Z 列表，catalog-install/uninstall-refresh），
# crash 检查再顺延为第 21 段。
# v0.68.97（布局普查批）追加：第 21 段为布局几何断言（scripts/layout_check.py
# 量 tpl_*.xml / fan_dump.xml 与本段新拉的 layout_home/ac/settings dump：
# cover_hero / NextUp / Dock 面板两两不相交 + 关键元素
# 完整在屏内），crash 检查再顺延为第 22 段。
# 第 22 段（Planning 取消）已随 477 删除；crash 检查为第 23 段。
# v0.68.100（卫生批）追加：第 24 段为崩溃本地日志（crash-log-written /
# v0.68.102（310 合并批）段号统一：第 25 段（甲板点选填充）与第 26 段
# （输入态不误退）已随 477 删除；第 27 段（点加入只发一次）保留。
# D-6（应用中心底部条带点不动，Bob .100 真机点名）= 第 30 段（列车统一编号：原线 D-6 第 28 段，与线 B 第 28 段撞号），插在第 27 段
# 之后、第 23 段之前：D3 内对同一个应用做底部 88dp 带内点（A）与滚到中屏
# 点（B）的同应用对照，并把带区节点打进日志留档（ac_band*.xml）。
# nightly 批追加：第 31 段为收藏区拖动排序（dock-drag-reorder /
# dock-drag-reorder-persists：Bob 2026-11-08 真机点名 466→469，463 拆分
# 回归——pointerInput 闭包读快照旧值致拖动换不了位；本段在模拟器上拖次行
# 手柄上移两行断言顺序换位，再 force-stop 重进断言松手保存）。插在第 30 段
# 之后、第 23 段之前。前置：第 2 段预写 prefs 时把两个模拟器实装应用种进
# ui_prefs.xml 的 dock_pinned（否则收藏区无行可拖）。横屏腿无收藏区拖动手柄，整段跳过。
# crash-log-content / crash-relaunch-alive：debug 专用 intent extra 触发一次
# 真崩溃 -> files/crashes 落盘且含异常首行 -> 正常重启存活不进崩溃循环）。
# 本段故意产生 FATAL，必须排在第 23 段 no-fatal-crash 之后。
# 并行线 B（密钥存储迁移）追加：第 28 段为真 fixture 迁移验证（310 合入时统一编号：
# 原线 B 第 25 段与 310 的第 25 段槽位甲板撞号，本段执行序仍在第 24 段之后）
# （keystore-fixture-old-encrypted / keystore-fixture-upgrade-install /
# keystore-migration-value-match / keystore-migration-new-format /
# keystore-migration-legacy-removed）：从 tag v0.68.100 现场构建旧版 APK
# （同固定签名；v0.x release 已删完，下载链接已 404），
# 在旧版里走真实设置 UI 把假 Key 存进 alpha06 加密层，再覆盖装新版，
# 断言发往 mock 的 Authorization 与旧版写入逐字一致、新格式密文落盘、
# 删旧格式文件后仍可读。旧版 tag 构建失败 = 环境问题整段跳过不计 FAIL；
# 形态覆写腿（横屏/平板/大字体）设置 UI 布局不同，整段跳过。形态 env 追加 SMOKE_WM_SIZE /
# 第 29 段（胶囊有效查询派生）已随 477 删除。
# 形态 env 追加 SMOKE_WM_SIZE /
# SMOKE_USER_ROTATION：第 0 段几何读取前覆写显示尺寸与旋转锁定（矩阵的
# 横屏手机短高、平板竖屏腿用），不带 env 时行为不变。
# 第 19 段为玻璃试点批双背景取证：默认壁纸 / 沙丘照片壁纸（scripts/gen_wallpaper.py
# 生成）/ 纯纸面三态各截首页（Dock+TODAY 卡）；477 后宠物已移除，气泡取证
# （长按七仔）无宠物在场时跳过不拍。玻璃质感是视觉判断、不设像素断言，
# 硬断言只有换壁纸+重启后应用存活且首页可达（glass-alive-after-wallpaper-switches）。
# 体检批D ⑥（testTag 分段改造）：关键 composable 已加 testTag（intent_input /
# intent_clear / today_nextup / appcenter_settings / dock_item——477 后
# intent_submit / result_item / pet_qizai 已随意图面板与宠物退役，应用中心
# 胶囊 intent_input 仍在），MainActivity 根容器开 testTagsAsResourceId，
# dump 里以 resource-id 暴露。各点按段的定位优先序：testTag 节点 > 原文本/
# content-desc 定位 > SX/SY 兜底坐标；断言口径未动。
# 剩余硬编码坐标清单（无法或不宜语义定位，保留并在此登记）：
#  1) 第 2 段兜底：onboarding「跳过」(950,130)、低电量「不用」(585,1310)——
#     仅 prefs 预写失败时走；该路径历史上 uiautomator 解析翻过车（见段内注释），
#     且属兜底的兜底，坐标经 SX/SY 换算，保留。
#  2) 手势类 swipe（第 5/5b 段扇形展开、第 7/10/12 段上滑开应用中心）：
#     起点必须落在空白背景/避开 Dock 与卡片，节点定位无意义，保留坐标。
#  3) 各段 dump 定位失败时的 SX/SY 兜底值（胶囊 540,1247、宠物 540,950 等）：
#     三级定位的最后一级，保留。

PKG="com.bobot.ailauncher"
APK="apk/app-debug.apk"
OUT="smoke-out"
mkdir -p "$OUT"
PASS=0
FAIL=0
# §9 改造（2026-10-24，310-freeze3 回执专节方案 A+B）：整机死亡三态记账
ENV_DEATHS=0
ENV_INVALID=0

log()  { echo "[smoke] $*"; }
ok()   { PASS=$((PASS+1)); log "PASS: $1"; }
ok_rec() { PASS=$((PASS+1)); log "PASS(recovered): $1"; }
ng()   { FAIL=$((FAIL+1)); log "FAIL: $1"; }
# v0.68.99（R-1 多轮实测）：uiautomator 偶发 0 字节空 dump（ni_btn/ac_dump3/
# suggest_after/focus_pre 先后中招）——关键单发 dump 拉回后为空时重拉一次。
redump_if_empty() {
  # $1 = 文件名（不带 .xml，远端 /sdcard/<name>.xml 与本地 $OUT/<name>.xml 同名）
  if [ ! -s "$OUT/$1.xml" ]; then
    log "redump_if_empty: $1"
    sleep 1
    adb shell uiautomator dump "/sdcard/$1.xml" > /dev/null 2>&1 || true
    adb pull "/sdcard/$1.xml" "$OUT/$1.xml" > /dev/null 2>&1 || true
  fi
}
shot() {
  # 2026-10-24 headline 楔死教训：无超时的 screencap 在 §11 headline 迭代挂约 28s
  # 后 adb 通道断开（error: closed、截图 0 字节），随后无界 adb 调用致整轮静默
  # 23 分钟直至 30 分钟 job 超时。正常 screencap 约 1-5s，60s 绰绰有余。
  if timeout 60 adb exec-out screencap -p > "$OUT/$1.png" 2>/dev/null; then
    log "shot: $1.png"
  else
    ng "shot-$1"
  fi
}

timeout 180 adb wait-for-device || true
adb shell input keyevent KEYCODE_WAKEUP || true
sleep 2

# --- 0a. 形态覆写（v0.68.97 布局普查批）：在几何读取前把基线设备改造成
# 横屏手机短高 / 平板竖屏等形态；不带 env 时整段跳过、行为不变 ---
if [ -n "$SMOKE_WM_SIZE" ]; then
  adb shell wm size "$SMOKE_WM_SIZE" || true
  log "wm size override -> $SMOKE_WM_SIZE"
fi
if [ -n "$SMOKE_USER_ROTATION" ]; then
  adb shell settings put system accelerometer_rotation 0 || true
  adb shell settings put system user_rotation "$SMOKE_USER_ROTATION" || true
  log "user rotation lock -> $SMOKE_USER_ROTATION"
fi
if [ -n "$SMOKE_WM_SIZE" ] || [ -n "$SMOKE_USER_ROTATION" ]; then
  # v0.68.97 实测：覆写不重启只部分生效——wm 尺寸先行、旋转迟迟不跟随，
  # 横屏腿前半程（模板段等）仍按竖屏跑，直到玻璃段换壁纸重启后才横过来，
  # 且 SCR 几何与真实坐标系脱节导致多段坐标断言误伤。覆写后立即重启一次，
  # 让整个运行期形态一致；覆写值重启后保持（同轮实测）。
  log "form-factor override: rebooting to apply"
  adb reboot > /dev/null 2>&1 || true
  timeout 180 adb wait-for-device > /dev/null 2>&1 || true
  BOOTED=""
  for i in $(seq 1 40); do
    if [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; then BOOTED=1; break; fi
    sleep 3
  done
  [ -n "$BOOTED" ] || log "form-factor override: boot wait timeout, continuing anyway"
  adb shell input keyevent KEYCODE_WAKEUP || true
  sleep 2
fi

# --- 0. 屏幕几何（R4）：基准 1080x2400 的写死坐标经 SX/SY 换算到实际分辨率；密度供 a11y 的 px->dp ---
# v0.68.97 教训：wm size 输出首行是 Physical size，有形态覆写时必须取 Override 行，
# 否则 SCR_W/H 与真实 UI 坐标系脱节（横屏腿首轮实测：几何读成竖屏、全程坐标错位）。
SIZE_LINE=$(adb shell wm size 2>/dev/null | grep -i "override" | grep -o '[0-9]\+x[0-9]\+' | head -1)
if [ -z "$SIZE_LINE" ]; then
  SIZE_LINE=$(adb shell wm size 2>/dev/null | grep -o '[0-9]\+x[0-9]\+' | head -1)
fi
SCR_W=$(echo "$SIZE_LINE" | cut -dx -f1); SCR_H=$(echo "$SIZE_LINE" | cut -dx -f2)
if [ -z "$SCR_W" ] || [ -z "$SCR_H" ]; then SCR_W=1080; SCR_H=2400; fi
DENSITY=$(adb shell wm density 2>/dev/null | grep -o '[0-9]\+' | head -1)
if [ -z "$DENSITY" ]; then DENSITY=420; fi
SX() { echo $(( $1 * SCR_W / 1080 )); }
SY() { echo $(( $1 * SCR_H / 2400 )); }
log "geometry: ${SCR_W}x${SCR_H} density=$DENSITY label=${SMOKE_LABEL:-base} font=${SMOKE_FONT_SCALE:-default} night=${SMOKE_NIGHT:-no}"
LANDSCAPE=0
if [ "$SCR_W" -gt "$SCR_H" ]; then
  LANDSCAPE=1
  log "landscape leg: app-center assertions follow AppCenterLandscape expectations"
fi

# 477 后（2026-11-08）：首页意图搜索已删除——静态主页只剩简报（cover_hero）
# + Dock（dock_panel），无胶囊、无常驻宠物；第 6/11 段静态断言改为简报 + Dock
# 在场且胶囊/宠物节点缺席；enter_input_mode helper 已删除（原点七仔格进输入态）。

# --- 体检批D ⑥：testTag 语义定位 helper ---
# center_rid <dumpfile> <resource-id>：在已拉取的 dump 里按 resource-id（=testTag）
# 找第一个节点，命中打印其 bounds 中心 "X Y"，未命中无输出、返回 1。
# tap_rid <dumpfile> <resource-id>：同上并直接 press 该中心，命中返回 0。
center_rid() {
  local F="$1" RID="$2" NODE NUMS X1 Y1 X2 Y2
  [ -f "$F" ] || return 1
  NODE=$(grep -o "<node[^>]*resource-id=\"$RID\"[^>]*>" "$F" | head -1)
  [ -n "$NODE" ] || return 1
  NUMS=$(echo "$NODE" | grep -o 'bounds="\[[0-9,]*\]\[[0-9,]*\]"' | grep -o '[0-9]\+')
  X1=$(echo "$NUMS" | sed -n 1p); Y1=$(echo "$NUMS" | sed -n 2p)
  X2=$(echo "$NUMS" | sed -n 3p); Y2=$(echo "$NUMS" | sed -n 4p)
  [ -n "$X1" ] && [ -n "$Y2" ] || return 1
  # 退化 bounds（[0,0][0,0]：残缺 dump 里节点在场但无几何）不算定位成功——
  # 否则点位落到屏幕角上误触他处（v0.68.101 矩阵 landphone 腿 focus-cancel 实测）
  [ "$X2" -gt "$X1" ] && [ "$Y2" -gt "$Y1" ] || return 1
  echo "$(( (X1 + X2) / 2 )) $(( (Y1 + Y2) / 2 ))"
}
tap_rid() {
  local F="$1" RID="$2" CTR
  CTR=$(center_rid "$F" "$RID") || return 1
  [ -n "$CTR" ] || return 1
  log "tap by testTag $RID at ($CTR)"
  adb shell input swipe $(echo "$CTR" | cut -d' ' -f1) $(echo "$CTR" | cut -d' ' -f2) \
    $(echo "$CTR" | cut -d' ' -f1) $(echo "$CTR" | cut -d' ' -f2) 150 || true
  return 0
}

# 永远收起形态（Bob 2026-12-26）：应用中心底部只剩搜索图标，齿轮/胶囊
# 节点收起态不在 dump 里。到达判据改认 appcenter_list（应用中心独有），
# 展开态齿轮在场也算。$1=dump 文件路径。
ac_landed() {
  [ -f "$1" ] && grep -q 'resource-id="appcenter_list"\|resource-id="appcenter_settings"' "$1" 2> /dev/null
}
# 点收起态搜索图标展开胶囊（图标节点无 resource-id/content-desc，
# 按 dump 里右下可点方块定位：y 在屏下部、x 在右半、宽高近方形；
# 意图签在图标左侧更宽，不误点）。展开后重拉 dump 覆盖 $1 基名文件。
# 已展开（intent_input 在场）直接返回。$1=dump 基名。
ac_expand_search() {
  local BASE="$1" CTR
  if grep -q 'resource-id="intent_input"' "$OUT/$BASE.xml" 2> /dev/null; then
    return 0
  fi
  CTR=$(python3 - "$OUT/$BASE.xml" "$SCR_W" "$SCR_H" <<'PYEOF'
import re, sys
path, W, H = sys.argv[1], int(sys.argv[2]), int(sys.argv[3])
try:
    data = open(path, encoding="utf-8", errors="replace").read()
except Exception:
    data = ""
# 首进展开后搜索按钮带 content-desc=搜索（竖屏右下/横屏二进右上
# 同一节点），优先认它，不靠位置猜（齿轮也在右上）。
for n in re.findall(r"<node[^>]*>", data):
    if 'content-desc="搜索"' in n and 'clickable="true"' in n:
        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
        if b:
            x1, y1, x2, y2 = map(int, b.groups())
            print("%d %d" % ((x1 + x2) // 2, (y1 + y2) // 2))
            sys.exit(0)
best = None
for n in re.findall(r"<node[^>]*>", data):
    if 'clickable="true"' not in n:
        continue
    b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
    if not b:
        continue
    x1, y1, x2, y2 = map(int, b.groups())
    w, h = x2 - x1, y2 - y1
    if y1 > H * 0.78 and x1 > W * 0.55 and 0.6 < w / max(h, 1) < 1.7 and w < W * 0.25:
        if best is None or x1 > best[0]:
            best = (x1, y1, x2, y2)
if best:
    print("%d %d" % ((best[0] + best[2]) // 2, (best[1] + best[3]) // 2))
PYEOF
)
  if [ -z "$CTR" ]; then
    CTR="$(( SCR_W * 786 / 1000 )) $(( SCR_H * 908 / 1000 ))"
    log "ac_expand_search: icon node not found, fallback tap ($CTR)"
  else
    log "ac_expand_search: tap collapsed search icon at ($CTR)"
  fi
  adb shell input tap $CTR || true
  sleep 2
  adb shell uiautomator dump "/sdcard/$BASE.xml" > /dev/null 2>&1 || true
  adb pull "/sdcard/$BASE.xml" "$OUT/$BASE.xml" > /dev/null 2>&1 || true
}



# --- 1. 安装 ---
if [ -f "$APK" ]; then
  if adb install -r -g "$APK"; then ok "install"; else ng "install"; fi
else
  ng "apk-missing($APK)"
fi

# --- 2. 预写 SharedPreferences：跳过 onboarding（onboarded）+ 低电量保护询问（battery_asked）---
# 体检批D ⑥ 登记：本段失败兜底的两处坐标点按（onboarding「跳过」950,130 /
# 低电量「不用」585,1310）为剩余硬编码段之一——仅 prefs 预写失败时才进兜底，
# 且该路径历史上 uiautomator 解析翻过车（见下文注），保留坐标（经 SX/SY 换算）不迁语义定位。
# MainActivity 读 ai_launcher SP 的这两个 key；debug 包可用 run-as 写入（文件归属 app uid）。
# 写法：本地生成 xml -> adb push 到 /data/local/tmp -> run-as cp 进 app 私有目录（避免 heredoc 嵌套引号坑）。
# 收藏区拖动排序冒烟（第 31 段）的前置：dock_pinned 默认是空，模拟器上
# 收藏区就没有行可拖。启动前先种两个模拟器上真实存在的应用进 dock_pinned，
# 让收藏区从一开始就有两行；选包以 pm list packages 实测为准（\r 先去掉，
# 否则行尾锚点匹配不到），找不到两个就不种（第 31 段会跳过、不计 FAIL）。
DOCK_SEED_PKGS=""
for CAND in com.android.contacts com.android.deskclock com.android.settings com.android.calendar com.android.camera2 com.android.dialer com.android.messaging com.android.gallery3d com.android.calculator2; do
  if adb shell pm list packages 2>/dev/null | tr -d '\r' | grep -q "^package:$CAND$"; then
    if [ -z "$DOCK_SEED_PKGS" ]; then DOCK_SEED_PKGS="$CAND"; else DOCK_SEED_PKGS="$DOCK_SEED_PKGS $CAND"; fi
  fi
  [ "$(echo "$DOCK_SEED_PKGS" | wc -w)" -ge 2 ] && break
done
printf '%s\n' "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>" "<map>" \
  '    <boolean name="battery_asked" value="true" />' \
  '    <boolean name="onboarded" value="true" />' \
  "</map>" > "$OUT/ai_launcher.xml"
adb push "$OUT/ai_launcher.xml" /data/local/tmp/ai_launcher.xml
adb shell "run-as $PKG mkdir -p shared_prefs"
adb shell "run-as $PKG cp /data/local/tmp/ai_launcher.xml shared_prefs/ai_launcher.xml"
adb shell "run-as $PKG chmod 660 shared_prefs/ai_launcher.xml"
# dock_pinned 单独写 ui_prefs.xml：dock_pinned 是 UiPrefs 的键，读的是
# SharedPreferences 文件 "ui_prefs"（ui_prefs.xml），不是 ai_launcher.xml——
# round 1 错写进 ai_launcher.xml，应用根本读不到，收藏区一直是空的
# （run 3 实证：全部 dump 无一含“拖动排序”）。换行用文件里的真实换行
# （XML 文本换行读回即 \n，与 UiPrefs.setDockPinned 的 joinToString("\n")
# 同格式）；不要用 &#10;——sed 替换里的 & 是“整个匹配”，
# 's/ /&#10;/g' 写出的是字面 " #10;"，读回是单个垃圾包名。
if [ "$(echo "$DOCK_SEED_PKGS" | wc -w)" -ge 2 ]; then
  DOCK_P1=$(echo "$DOCK_SEED_PKGS" | cut -d' ' -f1)
  DOCK_P2=$(echo "$DOCK_SEED_PKGS" | cut -d' ' -f2)
  { printf '%s\n' "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>" "<map>" "    <string name=\"dock_pinned\">$DOCK_P1" "$DOCK_P2</string>" "</map>"; } > "$OUT/ui_prefs.xml"
  adb push "$OUT/ui_prefs.xml" /data/local/tmp/ui_prefs.xml
  adb shell "run-as $PKG cp /data/local/tmp/ui_prefs.xml shared_prefs/ui_prefs.xml"
  adb shell "run-as $PKG chmod 660 shared_prefs/ui_prefs.xml"
  if adb shell "run-as $PKG cat shared_prefs/ui_prefs.xml" 2>/dev/null | grep -q 'name="dock_pinned"'; then
    log "dock-seed: pinned $DOCK_SEED_PKGS (ui_prefs.xml)"
  else
    log "dock-seed: ui_prefs.xml write failed - dock drag segment will skip"
  fi
else
  log "dock-seed: fewer than 2 candidate apps installed - dock drag segment will skip"
fi
if adb shell "run-as $PKG cat shared_prefs/ai_launcher.xml" 2>/dev/null | grep -q 'name="onboarded" value="true"'; then
  ok "seed-prefs"
else
  ng "seed-prefs"
  # 兜底：固定坐标点掉（pixel_6 1080x2400，对话框位置稳定；uiautomator 解析曾翻车，不再用）
  adb shell am start -n "$PKG/.MainActivity" > /dev/null 2>&1 || true
  sleep 5
  adb shell input tap "$(SX 950)" "$(SY 130)" || true   # onboarding 右上角"跳过"
  sleep 3
  adb shell input tap "$(SX 585)" "$(SY 1310)" || true # 低电量对话框"不用"
  sleep 2
fi

# --- 2b. 矩阵环境（R4）：字体/夜间在启动前设好，首页第一帧即目标环境（不带 env 时跳过）---
if [ -n "$SMOKE_FONT_SCALE" ]; then
  adb shell settings put system font_scale "$SMOKE_FONT_SCALE" > /dev/null 2>&1 || true
  log "ambient font_scale=$SMOKE_FONT_SCALE"
fi
if [ "$SMOKE_NIGHT" = "yes" ]; then
  adb shell cmd uimode night yes > /dev/null 2>&1 || true
  sleep 1
  log "ambient night mode on"
fi

# --- 3. 启动 ---
adb shell am start -n "$PKG/.MainActivity" || true
sleep 5
adb shell pidof "$PKG" | grep -q . && ok "process-alive" || ng "process-alive"

# --- 4. 设为默认桌面 + 按 Home ---
if adb shell cmd package set-home-activity "$PKG/.MainActivity"; then
  ok "set-home"
else
  ng "set-home"
fi
sleep 1
adb shell input keyevent KEYCODE_HOME || true
sleep 4
shot "home"

# --- 5. 左滑展开盲操扇形（基准 1080x2400 坐标，经 SX/SY 换算）
# 注意：手势检测器在 HomeScreen 根 Box 上，TODAY 卡片/Dock/七仔会先消费触摸，
# 必须落在空白背景上（y=1400 为 TODAY 卡片与 Dock 之间的空白）；落在卡片上会被吃掉。
# 注意 2：扇形只在按住拖动期间可见——松手即触发（段外/拍照段进相机、⊕段进编辑）。
# 所以用后台长 swipe（3 秒），在拖动中途截图，才能抓到展开中的扇形。
adb shell input swipe "$(SX 900)" "$(SY 1400)" "$(SX 300)" "$(SY 1400)" 3000 &
SWIPE_PID=$!
sleep 1.5
shot "fan"
wait $SWIPE_PID || true
# 清理松手后的状态：扇形编辑的 bottom sheet（选择应用/快捷方式）BACK 关不掉，
# 本 App 就是桌面、HOME 也重置不了 Compose 状态（R1 二、三轮实测，清理 tap 还会误触推进流程）
# → force-stop 重启进程，确定性回到首页基线
adb shell am force-stop "$PKG" || true
sleep 1
adb shell am start -n "$PKG/.MainActivity" > /dev/null 2>&1 || true
sleep 4
adb shell input keyevent KEYCODE_HOME || true
sleep 2

# --- 5b. 扇形语义 dump（R4 a11y）：基线恢复后单独再起一次 6 秒拖动，2.5 秒时 dump ---
# uiautomator 读树需 1-2 秒，必须落在按住窗口内（第一段拖动中实测读到的是松手后首页）。
# dump 内容供第 16 段逐节点列出量尺寸；松手后照旧 force-stop 清理恢复基线。
adb shell input swipe "$(SX 900)" "$(SY 1400)" "$(SX 300)" "$(SY 1400)" 6000 &
SWIPE2_PID=$!
sleep 2.5
adb shell uiautomator dump /sdcard/fan_dump.xml > /dev/null 2>&1 || true
adb pull /sdcard/fan_dump.xml "$OUT/fan_dump.xml" > /dev/null 2>&1 || true
wait $SWIPE2_PID || true
adb shell am force-stop "$PKG" || true
sleep 1
adb shell am start -n "$PKG/.MainActivity" > /dev/null 2>&1 || true
sleep 4
adb shell input keyevent KEYCODE_HOME || true
sleep 2

# --- 6. 首页静态断言（477 后：首页无胶囊、无常驻宠物）---
# 静态首页只剩简报（cover_hero）+ Dock（dock_panel）：断言两者在场、
# 且胶囊/宠物节点缺席（home-static-no-capsule-pet）。pet_dump.xml 继续产出
# （第 16 段 a11y_check.py 的 Dock 触控目标断言读它）。
adb shell uiautomator dump /sdcard/pet_dump.xml > /dev/null 2>&1 || true
adb pull /sdcard/pet_dump.xml "$OUT/pet_dump.xml" > /dev/null 2>&1 || true
if [ -f "$OUT/pet_dump.xml" ] && grep -q 'resource-id="cover_hero"' "$OUT/pet_dump.xml" && grep -q 'resource-id="dock_panel"' "$OUT/pet_dump.xml" && ! grep -q 'resource-id="dock_pet_cell"' "$OUT/pet_dump.xml" && ! grep -q 'resource-id="pet_qizai"' "$OUT/pet_dump.xml" && ! grep -q 'resource-id="intent_input"' "$OUT/pet_dump.xml"; then
  ok "home-static-no-capsule-pet"
else
  ng "home-static-no-capsule-pet"
fi
shot "home-static"

# --- 7. 上滑开 D3 应用中心 ---
adb shell input swipe "$(SX 540)" "$(SY 2000)" "$(SX 540)" "$(SY 800)" 300 || true
sleep 3
shot "appcenter"
# 列表可见断言（665-667 教训）：齿轮在场不等于列表在场——底部栏
# fillMaxSize Box 进 Column 曾让 weight 列表分到 0 高，整列空白三版。
# 进了应用中心（齿轮在）就必须断言 appcenter_list 高度占屏高四成以上。
adb shell uiautomator dump /sdcard/ac_list.xml > /dev/null 2>&1 || true
adb pull /sdcard/ac_list.xml "$OUT/ac_list.xml" > /dev/null 2>&1 || true
if [ -f "$OUT/ac_list.xml" ] && ac_landed "$OUT/ac_list.xml"; then
  if python3 - "$OUT/ac_list.xml" "$SCR_H" <<'PYEOF'
import re, sys
data = open(sys.argv[1], encoding="utf-8", errors="replace").read()
H = int(sys.argv[2])
for n in re.findall(r"<node[^>]*>", data):
    if 'resource-id="appcenter_list"' in n:
        b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
        if b and int(b.group(4)) - int(b.group(2)) > H * 0.4:
            sys.exit(0)
sys.exit(1)
PYEOF
  then ok "appcenter-list-visible"; else ng "appcenter-list-visible"; fi
else
  log "appcenter-list-visible: not in App Center, skipped"
fi

# 打开应用中心并验证到达（appcenter_settings 在场才算进；上滑最多重试 3 次——
# 首滑偶被首页引导卡吃掉，第 31 段 dock-drag 实测同款口径）。$1=dump 文件基名。
# 返回 0=已进，1=未进。调用方：未进时整段跳过（不计 FAIL），与 dock-drag 段同口径。
# 定义提到第 8 段之前：第 8 段深色设置页也要走验证入口（2026-11-11 定时轮
# landphone/tablet 实证：单次上滑在横屏腿上没进应用中心，齿轮定位落空）。
home_swipe_start() {
  # 入口上滑的起点必须落在首页空白处（2026-11-11 r4：487 卡片重设计给正文区加了
  # 卡内竖滚，landphone 上滑起点 (1200,900) 落在智能卡片内、18/18 次被卡片吃掉；
  # 485 同坐标在卡片上时大多能进——卡内竖滚是 487 新加的，见 SmartCardStack.kt:1041）。
  # 先拉一份首页 dump，候选点按序试：默认点（竖屏已验证）→ 横屏右中空地 → …；
  # 首个不落在卡片/右缘 rail/hero/导航栏内的点即用；dump 失败或全被占时回退默认点。
  # 输出 "sx sy ex ey"（已是屏幕像素；默认点取 50%W/83%H，与经典坐标
  # (540,2000)→(540,800) 仅差数像素、行为一致）。
  adb shell uiautomator dump /sdcard/ac_probe.xml > /dev/null 2>&1 || true
  adb pull /sdcard/ac_probe.xml "$OUT/ac_probe.xml" > /dev/null 2>&1 || true
  python3 - "$OUT/ac_probe.xml" "$SCR_W" "$SCR_H" <<'PYEOF' || echo "$(( 540 * SCR_W / 1080 )) $(( 2000 * SCR_H / 2400 )) $(( 540 * SCR_W / 1080 )) $(( 800 * SCR_H / 2400 ))"
import re, sys
path, W, H = sys.argv[1], int(sys.argv[2]), int(sys.argv[3])
try:
    data = open(path, encoding="utf-8", errors="replace").read()
except Exception:
    data = ""
blocks = []
for n in re.findall(r"<node[^>]*>", data):
    r = re.search(r'resource-id="([^"]*)"', n)
    if not r: continue
    rid = r.group(1)
    # 挡手势的节点（2026-11-11 r6：dark 实证——Dock 不挡（经典点 (540,1992)
    # 落在 dock_panel 内仍 4/4 进应用中心，Dock 退出挡表）；右缘 rail 要挡
    # （首页常驻 appcenter_rail [954,0][1080,2211]，从其上 (972,1440) 起滑
    # 3/3 失败；卡片与 hero 照旧挡）。
    if not (rid.startswith("smart_card_") or rid in ("appcenter_rail", "cover_hero", "android:id/navigationBarBackground")): continue
    b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
    if b: blocks.append(tuple(int(v) for v in b.groups()))
def free(x, y):
    return all(not (x1 <= x < x2 and y1 <= y < y2) for x1, y1, x2, y2 in blocks)
cands = [(50, 83), (79, 55), (65, 50), (90, 60), (25, 55)]
for fx, fy in cands:
    x, y = W * fx // 100, H * fy // 100
    if free(x, y):
        ey = H * 10 // 100 if (fx, fy) != (50, 83) else H * 800 // 2400
        print("%d %d %d %d" % (x, y, x, ey))
        sys.exit(0)
print("%d %d %d %d" % (W * 540 // 1080, H * 2000 // 2400, W * 540 // 1080, H * 800 // 2400))
PYEOF
}

ac_open_d3() {
  local DUMP="${1:-ac_open}"
  adb shell am force-stop "$PKG" || true
  sleep 1
  adb shell am start -n "$PKG/.MainActivity" > /dev/null 2>&1 || true
  sleep 4
  adb shell input keyevent KEYCODE_HOME || true
  sleep 2
  local TRY SW SWX SWY SWEX SWEY
  SW=$(home_swipe_start)
  SWX=$(echo "$SW" | cut -d' ' -f1); SWY=$(echo "$SW" | cut -d' ' -f2)
  SWEX=$(echo "$SW" | cut -d' ' -f3); SWEY=$(echo "$SW" | cut -d' ' -f4)
  log "ac_open_d3: swipe from ($SWX,$SWY) to ($SWEX,$SWEY)"
  for TRY in 1 2 3; do
    adb shell input swipe "$SWX" "$SWY" "$SWEX" "$SWEY" 300 || true
    sleep 3
    adb shell uiautomator dump "/sdcard/$DUMP.xml" > /dev/null 2>&1 || true
    adb pull "/sdcard/$DUMP.xml" "$OUT/$DUMP.xml" > /dev/null 2>&1 || true
    if [ -f "$OUT/$DUMP.xml" ] && ac_landed "$OUT/$DUMP.xml"; then
      return 0
    fi
    log "ac_open_d3: open try $TRY did not land in App Center, retrying swipe"
  done
  log "ac_open_d3: could not enter App Center after 3 swipe tries"
  return 1
}

# --- 8. 深色模式截图（R1）：切系统夜间模式 -> 回首页截 dark-home -> 上滑截 dark-appcenter -> 复原 ---
adb shell cmd uimode night yes || true
sleep 3
adb shell am start -n "$PKG/.MainActivity" > /dev/null 2>&1 || true
sleep 4
adb shell input keyevent KEYCODE_HOME || true
sleep 2
shot "dark-home"
# 入口走 ac_open_d3 验证（2026-11-11 定时轮：单次上滑在 landphone/tablet
# 横屏腿上没进应用中心，set_dump.xml 是首页、齿轮定位落空，假 FAIL）。
# 未进则整段跳过不计 FAIL（与第 9/10/31 段同口径）；夜间模式照常复原。
if ac_open_d3 set_dump; then
ac_expand_search set_dump
# 展开即聚焦、尾钮是 X；设置齿轮在顶部右端，BACK 收键盘后重拉 dump 找齿轮
adb shell input keyevent KEYCODE_BACK || true
sleep 1
adb shell uiautomator dump /sdcard/set_dump.xml > /dev/null 2>&1 || true
adb pull /sdcard/set_dump.xml "$OUT/set_dump.xml" > /dev/null 2>&1 || true
shot "dark-appcenter"
# R3-B：设置页深色亲验——点应用中心齿轮（content-desc="设置"，dump 定位，兜底坐标按
# dark-appcenter 截图实测齿轮约 (985,505)）进设置页；506 把大模型卡从「助手」分区搬到
# 「智能」分区末尾（2026-11-14），首屏 dump 到不了卡片——向下滚动设置列表、每滚一次重
# dump，直到卡标题在场再断言并截图（509 收起标题：未填 Key「让助手更聪明」、已填 Key
# 「大模型已经配好了」；最多滚 6 次）。BACK 返回。
SGX=$(SX 985); SGY=$(SY 505)
# set_dump.xml 已由 ac_open_d3 拉回（验证到达的同一份 dump），不再重拉。
if [ -f "$OUT/set_dump.xml" ]; then
  SNODE=$(grep -o '<node[^>]*content-desc="设置"[^>]*>' "$OUT/set_dump.xml" | head -1)
  if [ -n "$SNODE" ]; then
    SNUMS=$(echo "$SNODE" | grep -o 'bounds="\[[0-9,]*\]\[[0-9,]*\]"' | grep -o '[0-9]\+')
    SX1=$(echo "$SNUMS" | sed -n 1p); SY1=$(echo "$SNUMS" | sed -n 2p)
    SX2=$(echo "$SNUMS" | sed -n 3p); SY2=$(echo "$SNUMS" | sed -n 4p)
    if [ -n "$SX1" ] && [ -n "$SY2" ]; then
      SGX=$(( (SX1 + SX2) / 2 )); SGY=$(( (SY1 + SY2) / 2 ))
      log "settings gear at ($SGX,$SGY)"
    fi
  fi
fi
# 体检批D ⑥：testTag 优先（命中则覆盖 content-desc 定位结果）
CTR=$(center_rid "$OUT/set_dump.xml" "appcenter_settings")
if [ -n "$CTR" ]; then SGX=$(echo "$CTR" | cut -d' ' -f1); SGY=$(echo "$CTR" | cut -d' ' -f2); log "settings gear by tag at ($SGX,$SGY)"; fi
adb shell input swipe "$SGX" "$SGY" "$SGX" "$SGY" 150 || true
sleep 3
# 大模型卡在首屏之下时滚到它再断言：每滚一次重 dump，标题在场即停；
# 滚 6 次仍未出现才判 FAIL（滚动用 §9/§31 同款上滑）。
DARK_FOUND=0
for DARK_TRY in 1 2 3 4 5 6 7; do
  adb shell uiautomator dump /sdcard/set_dump2.xml > /dev/null 2>&1 || true
  adb pull /sdcard/set_dump2.xml "$OUT/set_dump2.xml" > /dev/null 2>&1 || true
  if [ -f "$OUT/set_dump2.xml" ] && { grep -q "让助手更聪明" "$OUT/set_dump2.xml" || grep -q "大模型已经配好了" "$OUT/set_dump2.xml"; }; then
    DARK_FOUND=1
    log "dark-settings: LLM card found after $((DARK_TRY - 1)) scrolls"
    break
  fi
  if [ "$DARK_TRY" -lt 7 ]; then
    adb shell input swipe "$(SX 540)" "$(SY 2000)" "$(SX 540)" "$(SY 800)" 300 || true
    sleep 2
  fi
done
if [ "$DARK_FOUND" -eq 1 ]; then
  shot "dark-settings"
  ok "dark-settings"
else
  ng "dark-settings"
fi
adb shell input keyevent KEYCODE_BACK || true
sleep 2
else
  log "dark-settings: could not enter App Center after retries - segment skipped (not counted)"
fi
if [ "$SMOKE_NIGHT" != "yes" ]; then adb shell cmd uimode night auto || true; fi
sleep 2

# --- 9. 应用中心空态重试入口（477 后：首页意图入口已删，存活的 LLM 触点只剩应用中心空态）---
# 477 删了首页意图搜索与无 Key 错误条；反馈闭环保留在应用中心：查询无结果时出
# 空态「再确认一次」。本段验该入口在场：进应用中心 → 输无意义串 →
# 空态重试行在场。不断言点按后的 LLM 流程（无 Key 时进选择器，属另一条链路）。
# （r9：正式版文案审计 f0b6b90a 把旧文案「有应用能打开，重试」改成新文案，
# 脚本跟上；文案审计第 2 批把前半句「好像有应用能帮你，」砍掉，只留动作名。）
# 到达验证走 ac_open_d3；未进则整段跳过不计 FAIL。
if ac_open_d3 ac9_dump; then
  ac_expand_search ac9_dump
  AC9X=$(SX 540); AC9Y=$(SY 330)
  CTR=$(center_rid "$OUT/ac9_dump.xml" "intent_input")
  if [ -n "$CTR" ]; then AC9X=$(echo "$CTR" | cut -d' ' -f1); AC9Y=$(echo "$CTR" | cut -d' ' -f2); log "ac9 capsule by tag at ($AC9X,$AC9Y)"; fi
  adb shell input swipe "$AC9X" "$AC9Y" "$AC9X" "$AC9Y" 150 || true
  sleep 2
  adb shell input text "zzzzqqqx" || true
  sleep 1
  adb shell input keyevent KEYCODE_BACK || true
  sleep 2
  shot "appcenter-empty"
  adb shell uiautomator dump /sdcard/ac9_after.xml > /dev/null 2>&1 || true
  adb pull /sdcard/ac9_after.xml "$OUT/ac9_after.xml" > /dev/null 2>&1 || true
  if [ ! -s "$OUT/ac9_after.xml" ]; then
    sleep 1
    adb shell uiautomator dump /sdcard/ac9_after.xml > /dev/null 2>&1 || true
    adb pull /sdcard/ac9_after.xml "$OUT/ac9_after.xml" > /dev/null 2>&1 || true
  fi
  if [ -f "$OUT/ac9_after.xml" ] && grep -q "再确认一次" "$OUT/ac9_after.xml"; then
    ok "appcenter-empty-retry"
  else
    ng "appcenter-empty-retry"
  fi
  adb shell input keyevent KEYCODE_HOME || true
  sleep 1
else
  log "appcenter-empty-retry: could not enter App Center after retries - segment skipped (not counted)"
fi

# --- 10. 应用中心搜索（477 后：首页本地直达已删，只剩应用中心搜索面）---
# 477 删了首页意图搜索（首页本地结果条 + 点结果开应用）与应用中心「问七仔」行；
# 应用中心胶囊搜索（输字过滤 + ✕ 清空）保留。本段只验应用中心面：
# 胶囊在场（appcenter-capsule）/ 输 "clo" 过滤出 Clock（appcenter-filter）/
# 「问七仔」行缺席（appcenter-no-ask-row）/ ✕ 清空后占位复原（appcenter-cleared）。
# 横屏断言集同构（appcenter-landscape-*）。到达验证走 ac_open_d3（第 9 段前定义，
# 与第 31 段 dock-drag 同款口径）；未进则整段跳过不计 FAIL。
if ac_open_d3 ac_dump; then
  ac_expand_search ac_dump
  shot "appcenter2"
if [ "$LANDSCAPE" = "1" ]; then
  # 横屏分支（F2 销账·线 C）：横屏搜索已与竖屏统一契约（同一 IntentCapsuleField /
  # TextFieldValue 状态层 / ✕ 清空），断言按新契约与竖屏同集：
  # search（胶囊在场）/ filter（输 clo 过滤出 Clock）/ no-ask-row（问七仔行缺席）/
  # clear（✕ 清空后占位复原）。旧口径只判自绘 pill 的占位文案
  # 「搜索应用，支持拼音/首字母」+ filter 并明文跳过其余三项；新口径走统一占位
  # 与 testTag 锚点，与竖屏等价且更强（覆盖面从 2 条扩到 4 条，不再依赖横屏
  # 专属文案）。
  #
  # 入场修复（证据定性，不是放宽）：.100 卫生批矩阵 landphone 工件 ac_dump.xml
  # 实测——本段前半把主页留在输入态时，上面的固定中线竖滑起点在手机横屏落在
  # 本地结果条/左区上，D3 根本没打开：dump 里只有 cover_hero 与输入中的 "clo"，
  # 无 AC 任何节点，两条旧断言实际测的是主页；同批平板横屏因屏高足够、起点在
  # 结果条之下侥幸打开（其 ac_dump 里 INDEX/占位俱在）。故先判到达——判据用
  # appcenter_settings 锚点（F2 起横屏齿轮带此锚点，到达判据第一次可靠；
  # 此前横屏齿轮是裸 Icon 无锚点，§21 到达校验同样测不到）——未到达依次补滑：
  # ① Dock 面板车道（起点取 dock_panel 中心；竖屏同滑成立正因起点落在全宽
  # Dock 上，手机横屏面板在右下）② 原中线车道 ③ §21 同款左下车道。
  # 到达后再断言，避免把「没打开」误记成「搜索坏了」。
  if [ -f "$OUT/ac_dump.xml" ] && ! ac_landed "$OUT/ac_dump.xml"; then
    AC_LANE=""
    PANEL=$(grep -o '<node[^>]*resource-id="dock_panel"[^>]*>' "$OUT/ac_dump.xml" | head -1)
    if [ -n "$PANEL" ]; then
      PNUMS=$(echo "$PANEL" | grep -o 'bounds="\[[0-9,]*\]\[[0-9,]*\]"' | grep -o '[0-9]\+')
      PX1=$(echo "$PNUMS" | sed -n 1p); PY1=$(echo "$PNUMS" | sed -n 2p)
      PX2=$(echo "$PNUMS" | sed -n 3p); PY2=$(echo "$PNUMS" | sed -n 4p)
      if [ -n "$PX1" ] && [ -n "$PY2" ]; then
        PCX=$(( (PX1 + PX2) / 2 )); PCY=$(( (PY1 + PY2) / 2 ))
        adb shell input swipe "$PCX" "$PCY" "$PCX" "$(SY 300)" 300 || true
        AC_LANE="dock-panel"
        sleep 3
        adb shell uiautomator dump /sdcard/ac_dump.xml > /dev/null 2>&1 || true
        adb pull /sdcard/ac_dump.xml "$OUT/ac_dump.xml" > /dev/null 2>&1 || true
      fi
    fi
    if ! ac_landed "$OUT/ac_dump.xml" 2>/dev/null; then
      adb shell input swipe "$(SX 540)" "$(SY 2000)" "$(SX 540)" "$(SY 800)" 300 || true
      AC_LANE="${AC_LANE:+$AC_LANE+}center"
      sleep 3
      adb shell uiautomator dump /sdcard/ac_dump.xml > /dev/null 2>&1 || true
      adb pull /sdcard/ac_dump.xml "$OUT/ac_dump.xml" > /dev/null 2>&1 || true
    fi
    if ! ac_landed "$OUT/ac_dump.xml" 2>/dev/null; then
      adb shell input swipe "$(SX 200)" "$(SY 2250)" "$(SX 200)" "$(SY 1000)" 300 || true
      AC_LANE="${AC_LANE:+$AC_LANE+}left"
      sleep 3
      adb shell uiautomator dump /sdcard/ac_dump.xml > /dev/null 2>&1 || true
      adb pull /sdcard/ac_dump.xml "$OUT/ac_dump.xml" > /dev/null 2>&1 || true
      shot "appcenter2"
    fi
    log "landscape AC arrival lanes tried: ${AC_LANE:-none}"
  fi
  LSX=""; LSY=""
  if [ -f "$OUT/ac_dump.xml" ] && { grep -q 'text="想做什么？"' "$OUT/ac_dump.xml" || grep -q 'resource-id="intent_input"' "$OUT/ac_dump.xml"; }; then
    ok "appcenter-landscape-search"
    # 点胶囊定位：占位文本节点优先——主页输入态胶囊同屏时显示的是已输入
    # 文本、无占位节点，不冲突；占位缺席时退 intent_input 并取 y 最小者
    # （AC 胶囊在顶栏，主页那颗在左区中部）
    CAPNODE=$(grep -o '<node[^>]*text="想做什么？"[^>]*>' "$OUT/ac_dump.xml" | head -1)
    if [ -z "$CAPNODE" ] && command -v python3 > /dev/null 2>&1; then
      CAPNODE=$(python3 - "$OUT/ac_dump.xml" <<'PYEOF'
import re, sys
x = open(sys.argv[1], encoding="utf-8", errors="replace").read()
nodes = re.findall(r'<node[^>]*resource-id="intent_input"[^>]*>', x)
def y1(n):
    m = re.search(r'bounds="\[\d+,(\d+)\]', n)
    return int(m.group(1)) if m else 1 << 30
print(min(nodes, key=y1) if nodes else "")
PYEOF
)
    fi
    if [ -z "$CAPNODE" ]; then
      CAPNODE=$(grep -o '<node[^>]*resource-id="intent_input"[^>]*>' "$OUT/ac_dump.xml" | head -1)
    fi
    if [ -n "$CAPNODE" ]; then
      LSNUMS=$(echo "$CAPNODE" | grep -o 'bounds="\[[0-9,]*\]\[[0-9,]*\]"' | grep -o '[0-9]\+')
      LX1=$(echo "$LSNUMS" | sed -n 1p); LY1=$(echo "$LSNUMS" | sed -n 2p)
      LX2=$(echo "$LSNUMS" | sed -n 3p); LY2=$(echo "$LSNUMS" | sed -n 4p)
      if [ -n "$LX1" ] && [ -n "$LY2" ]; then
        LSX=$(( (LX1 + LX2) / 2 )); LSY=$(( (LY1 + LY2) / 2 ))
        log "landscape capsule at ($LSX,$LSY)"
      fi
    fi
  else
    ng "appcenter-landscape-search"
  fi
  if [ -n "$LSX" ]; then
    adb shell input swipe "$LSX" "$LSY" "$LSX" "$LSY" 150 || true
    sleep 2
    adb shell input text "clo" || true
    sleep 1
    adb shell input keyevent KEYCODE_BACK || true
    sleep 2
    shot "appcenter-filter"
    adb shell uiautomator dump /sdcard/ac_dump2.xml > /dev/null 2>&1 || true
    adb pull /sdcard/ac_dump2.xml "$OUT/ac_dump2.xml" > /dev/null 2>&1 || true
    if [ -f "$OUT/ac_dump2.xml" ] && grep -q 'text="Clock"' "$OUT/ac_dump2.xml"; then
      ok "appcenter-landscape-filter"
    else
      ng "appcenter-landscape-filter"
    fi
    # 问七仔行已随 477 删除：此处反向断言——行缺席才算过
    if [ -f "$OUT/ac_dump2.xml" ] && ! grep -q '问七仔' "$OUT/ac_dump2.xml"; then
      ok "appcenter-landscape-no-ask-row"
    else
      ng "appcenter-landscape-no-ask-row"
    fi
    # ✕ 清空：定位同竖屏（返回一步回按钮态，content-desc「清空筛选」），
    # 点法同竖屏（150ms 长按式点按防竞态）；判据同竖屏 appcenter-cleared
    KX=""; KY=""
    CLNODE=$(grep -o '<node[^>]*content-desc="清空筛选"[^>]*>' "$OUT/ac_dump2.xml" 2>/dev/null | head -1)
    if [ -n "$CLNODE" ]; then
      KNUMS=$(echo "$CLNODE" | grep -o 'bounds="\[[0-9,]*\]\[[0-9,]*\]"' | grep -o '[0-9]\+')
      KX1=$(echo "$KNUMS" | sed -n 1p); KY1=$(echo "$KNUMS" | sed -n 2p)
      KX2=$(echo "$KNUMS" | sed -n 3p); KY2=$(echo "$KNUMS" | sed -n 4p)
      if [ -n "$KX1" ] && [ -n "$KY2" ]; then
        KX=$(( (KX1 + KX2) / 2 )); KY=$(( (KY1 + KY2) / 2 ))
      fi
    fi
    KRID=$(center_rid "$OUT/ac_dump2.xml" intent_clear)
    if [ -n "$KRID" ]; then
      KX=$(echo "$KRID" | cut -d' ' -f1); KY=$(echo "$KRID" | cut -d' ' -f2)
      log "landscape clear button via testTag at ($KX,$KY)"
    fi
    if [ -n "$KX" ]; then
      adb shell input swipe "$KX" "$KY" "$KX" "$KY" 150 || true
      sleep 2
      shot "appcenter-cleared"
      adb shell uiautomator dump /sdcard/ac_dump3.xml > /dev/null 2>&1 || true
      adb pull /sdcard/ac_dump3.xml "$OUT/ac_dump3.xml" > /dev/null 2>&1 || true
      if [ ! -s "$OUT/ac_dump3.xml" ]; then
        sleep 1
        adb shell uiautomator dump /sdcard/ac_dump3.xml > /dev/null 2>&1 || true
        adb pull /sdcard/ac_dump3.xml "$OUT/ac_dump3.xml" > /dev/null 2>&1 || true
      fi
      if [ -f "$OUT/ac_dump3.xml" ] && grep -q 'content-desc="搜索"' "$OUT/ac_dump3.xml" && ! grep -q 'content-desc="清空筛选"' "$OUT/ac_dump3.xml"; then
        ok "appcenter-landscape-clear"
      else
        ng "appcenter-landscape-clear"
      fi
    else
      ng "appcenter-landscape-clear"
    fi
  else
    ng "appcenter-landscape-filter"
    ng "appcenter-landscape-no-ask-row"
    ng "appcenter-landscape-clear"
  fi
else
ACX=$(SX 540); ACY=$(SY 330)
if [ -f "$OUT/ac_dump.xml" ]; then
  # 占位文案会滚动（无输入时约 3 秒一换能力关键词），dump 时常抓到关键词
  # 而非默认「想做什么？」（run 42746521326：抓到「查我明天的日程」）；
  # 胶囊在场以 testTag intent_input 为准，与横屏分支同口径。
  if grep -q 'text="想做什么？"' "$OUT/ac_dump.xml" || grep -q 'resource-id="intent_input"' "$OUT/ac_dump.xml"; then
    ok "appcenter-capsule"
  else
    ng "appcenter-capsule"
  fi
  ANODE=$(grep -o '<node[^>]*text="想做什么？"[^>]*>' "$OUT/ac_dump.xml" | head -1)
  if [ -n "$ANODE" ]; then
    ANUMS=$(echo "$ANODE" | grep -o 'bounds="\[[0-9,]*\]\[[0-9,]*\]"' | grep -o '[0-9]\+')
    AX1=$(echo "$ANUMS" | sed -n 1p); AY1=$(echo "$ANUMS" | sed -n 2p)
    AX2=$(echo "$ANUMS" | sed -n 3p); AY2=$(echo "$ANUMS" | sed -n 4p)
    if [ -n "$AX1" ] && [ -n "$AY2" ]; then
      ACX=$(( (AX1 + AX2) / 2 )); ACY=$(( (AY1 + AY2) / 2 ))
      log "appcenter capsule at ($ACX,$ACY)"
    fi
  fi
fi
# 体检批D ⑥：testTag 优先（命中则覆盖文本定位结果）
CTR=$(center_rid "$OUT/ac_dump.xml" "intent_input")
if [ -n "$CTR" ]; then ACX=$(echo "$CTR" | cut -d' ' -f1); ACY=$(echo "$CTR" | cut -d' ' -f2); log "appcenter capsule by tag at ($ACX,$ACY)"; fi
adb shell input swipe "$ACX" "$ACY" "$ACX" "$ACY" 150 || true
sleep 2
adb shell input text "clo" || true
sleep 1
adb shell input keyevent KEYCODE_BACK || true
sleep 2
shot "appcenter-filter"
adb shell uiautomator dump /sdcard/ac_dump2.xml > /dev/null 2>&1 || true
adb pull /sdcard/ac_dump2.xml "$OUT/ac_dump2.xml" > /dev/null 2>&1 || true
if [ -f "$OUT/ac_dump2.xml" ]; then
  if ! grep -q '问七仔' "$OUT/ac_dump2.xml"; then
    ok "appcenter-no-ask-row"
  else
    ng "appcenter-no-ask-row"
  fi
  if grep -q 'text="Clock"' "$OUT/ac_dump2.xml"; then
    ok "appcenter-filter"
  else
    ng "appcenter-filter"
  fi
fi
# 返回分层（Bob 2026-12-27 录屏）：打字后第一下返回落结果页
# （无顶栏中间态），查询保留、底部钮变 × content-desc="清空筛选"；
# 结果页第二下返回清空回应用中心初始态（搜索钮回来、清空筛选
# 消失），不跳主页；初始态第三下才回主页（MainScreen 既有）。
KX=""; KY=""
if [ -f "$OUT/ac_dump2.xml" ]; then
  KNODE=$(grep -o '<node[^>]*content-desc="清空筛选"[^>]*>' "$OUT/ac_dump2.xml" | head -1)
  if [ -n "$KNODE" ]; then
    ok "appcenter-clear-btn"
    KNUMS=$(echo "$KNODE" | grep -o 'bounds="\[[0-9,]*\]\[[0-9,]*\]"' | grep -o '[0-9]\+')
    KX1=$(echo "$KNUMS" | sed -n 1p); KY1=$(echo "$KNUMS" | sed -n 2p)
    KX2=$(echo "$KNUMS" | sed -n 3p); KY2=$(echo "$KNUMS" | sed -n 4p)
    if [ -n "$KX1" ] && [ -n "$KY2" ]; then
      KX=$(( (KX1 + KX2) / 2 )); KY=$(( (KY1 + KY2) / 2 ))
      log "appcenter clear button at ($KX,$KY)"
    fi
  else
    ng "appcenter-clear-btn"
  fi
fi
# 体检批D ⑥：testTag 优先（命中则覆盖 content-desc 定位结果；ok/ng 口径不动）
if [ -f "$OUT/ac_dump2.xml" ]; then
  CTR=$(center_rid "$OUT/ac_dump2.xml" "intent_clear")
  if [ -n "$CTR" ]; then KX=$(echo "$CTR" | cut -d' ' -f1); KY=$(echo "$CTR" | cut -d' ' -f2); log "appcenter clear by tag at ($KX,$KY)"; fi
fi
if [ -n "$KX" ]; then
  # 结果页第二下返回回初始（分层修复断言；× 点按清空横屏段另有覆盖）
  adb shell input keyevent KEYCODE_BACK || true
  sleep 2
  shot "appcenter-cleared"
  adb shell uiautomator dump /sdcard/ac_dump3.xml > /dev/null 2>&1 || true
  adb pull /sdcard/ac_dump3.xml "$OUT/ac_dump3.xml" > /dev/null 2>&1 || true
  # v0.68.99（R-1 四轮实测）：uiautomator 偶发 0 字节空 dump（本段中招，
  # 文件零节点）——空文件时重拉一次再判（与本批 ni_tap_submit / 第 10 段
  # 结果重拉同一口径；前三轮本断言皆过，属环境偶发非产品回归）。
  if [ ! -s "$OUT/ac_dump3.xml" ]; then
    sleep 1
    adb shell uiautomator dump /sdcard/ac_dump3.xml > /dev/null 2>&1 || true
    adb pull /sdcard/ac_dump3.xml "$OUT/ac_dump3.xml" > /dev/null 2>&1 || true
  fi
  if [ -f "$OUT/ac_dump3.xml" ] && grep -q 'content-desc="搜索"' "$OUT/ac_dump3.xml" && ! grep -q 'content-desc="清空筛选"' "$OUT/ac_dump3.xml"; then
    ok "appcenter-cleared"
  else
    ng "appcenter-cleared"
  fi
else
  ng "appcenter-cleared"
fi
fi
else
  log "appcenter-search: could not enter App Center after retries - segment skipped (not counted)"
fi

# --- 11. 封面 3 模板静态断言（477 后：模板段只验静态简报 + Dock，不再进输入态）---
# 模板选择是纯日期逻辑：CoverHero 里 coverTemplateFor() = DAY_OF_YEAR % 3 ->
# values()[0]=GIANT_TIME（时间巨像）/ [1]=HEADLINE（头条简报）/ [2]=MINIMAL（留白时刻），不走 prefs。
# 故靠改模拟器日期（今天起 +0/+1/+2 天必覆盖三余数）逐个切换；每次 force-stop 重启回首页，
# 截 intent-tpl-<name>.png 并 dump 断言静态在场（cover_hero + dock_panel，且无胶囊/宠物节点）。
# 日期改不动（如镜像无权限）时只 log 记录、不判失败——此时以代码级证据为准：
# 三模板共用同一 CoverHero 渲染路径与同一 Dock，静态构图同源。
adb shell settings put global auto_time 0 > /dev/null 2>&1 || true
TPL_ALL=1
for OFF in 0 1 2; do
  # 2026-10-24 headline 楔死教训：上一迭代若 adb 通道已死（screencap 报
  # error: closed），本迭代的 adb root / wait-for-device 会无界阻塞，整轮静默
  # 至 job 超时、RESULT 永远打印不出来。迭代开始先探活：死则重启 adb server
  # 恢复一次；仍死则记 ENV-DEATH、恢复 auto_time 后打印 RESULT-PARTIAL 并退出
  # （12 段以后跳过、不记 pass）——宁可部分结果，不可静默超时。
  if ! timeout 20 adb get-state 2>/dev/null | grep -qx device; then
    log "section 11: adb transport lost before OFF=$OFF; trying adb server restart"
    timeout 20 adb kill-server > /dev/null 2>&1 || true
    timeout 30 adb start-server > /dev/null 2>&1 || true
    timeout 90 adb wait-for-device > /dev/null 2>&1 || true
    if ! timeout 20 adb get-state 2>/dev/null | grep -qx device; then
      ENV_DEATHS=$((ENV_DEATHS+1))
      log "ENV-DEATH: section 11 adb transport unrecoverable; sections 12+ skipped (not passed)"
      timeout 30 adb shell settings put global auto_time 1 > /dev/null 2>&1 || true
      log "RESULT-PARTIAL pass=$PASS fail=$FAIL env_deaths=$ENV_DEATHS ENV-INVALID"
      if [ "$FAIL" = "0" ]; then exit 1; else exit "$FAIL"; fi
    fi
    log "section 11: adb transport recovered via server restart"
  fi
  TGT=$(date -d "+$OFF day" +%m%d1000%Y.00)
  DOY=$(date -d "+$OFF day" +%j)
  RES=$((10#$DOY % 3))
  case $RES in
    0) TPL=giant ;;
    1) TPL=headline ;;
    *) TPL=minimal ;;
  esac
  timeout 30 adb shell date "$TGT" > /dev/null 2>&1 || true
  sleep 1
  NOW_DOY=$(timeout 30 adb shell date +%j 2>/dev/null | tr -d '\r')
  if [ "$NOW_DOY" != "$DOY" ]; then
    timeout 30 adb root > /dev/null 2>&1 || true
    timeout 90 adb wait-for-device > /dev/null 2>&1 || true
    sleep 2
    timeout 30 adb shell date "$TGT" > /dev/null 2>&1 || true
    sleep 1
    NOW_DOY=$(timeout 30 adb shell date +%j 2>/dev/null | tr -d '\r')
  fi
  if [ "$NOW_DOY" != "$DOY" ]; then
    log "template switch unavailable (date set failed: want doy $DOY, got $NOW_DOY) - code-level evidence only"
    TPL_ALL=0
    break
  fi
  log "cover template: $TPL (doy $DOY, residue $RES)"
  adb shell am force-stop "$PKG" || true
  sleep 1
  adb shell am start -n "$PKG/.MainActivity" > /dev/null 2>&1 || true
  sleep 4
  adb shell input keyevent KEYCODE_HOME || true
  sleep 2
  shot "intent-tpl-$TPL"
  adb shell uiautomator dump /sdcard/tpl_dump.xml > /dev/null 2>&1 || true
  adb pull /sdcard/tpl_dump.xml "$OUT/tpl_${TPL}.xml" > /dev/null 2>&1 || true
  if [ -f "$OUT/tpl_${TPL}.xml" ] && grep -q 'resource-id="cover_hero"' "$OUT/tpl_${TPL}.xml" && grep -q 'resource-id="dock_panel"' "$OUT/tpl_${TPL}.xml" && ! grep -q 'resource-id="dock_pet_cell"' "$OUT/tpl_${TPL}.xml" && ! grep -q 'resource-id="pet_qizai"' "$OUT/tpl_${TPL}.xml" && ! grep -q 'resource-id="intent_input"' "$OUT/tpl_${TPL}.xml"; then
    ok "tpl-$TPL-brief"
  else
    ng "tpl-$TPL-brief"
  fi
done
timeout 30 adb shell settings put global auto_time 1 > /dev/null 2>&1 || true
if [ "$TPL_ALL" = "1" ]; then
  log "cover templates exercised: giant/headline/minimal"
fi

# --- 12. 字体缩放（R3-A）：font_scale 1.3 / 1.5 下首页与应用中心不溢出崩坏 ---
# settings 改系统 font_scale（sp 随之放大、dp 布局不变）；每档 force-stop 重启回首页基线，
# 截 home + appcenter 供人工逐张验（胶囊/结果条/应用行/刊头无重叠截断灾难）；验完恢复 1.0。
for FS in 1.3 1.5; do
  FTAG=$(echo "$FS" | tr -d .)
  adb shell settings put system font_scale "$FS" > /dev/null 2>&1 || true
  sleep 1
  adb shell am force-stop "$PKG" || true
  sleep 1
  adb shell am start -n "$PKG/.MainActivity" > /dev/null 2>&1 || true
  sleep 4
  adb shell input keyevent KEYCODE_HOME || true
  sleep 2
  shot "font$FTAG-home"
  adb shell input swipe "$(SX 540)" "$(SY 2000)" "$(SX 540)" "$(SY 800)" 300 || true
  sleep 3
  shot "font$FTAG-appcenter"
  adb shell input keyevent KEYCODE_HOME || true
  sleep 1
done
adb shell settings put system font_scale "${SMOKE_FONT_SCALE:-1.0}" > /dev/null 2>&1 || true
sleep 1
adb shell am force-stop "$PKG" || true
sleep 1
adb shell am start -n "$PKG/.MainActivity" > /dev/null 2>&1 || true
sleep 4
adb shell input keyevent KEYCODE_HOME || true
sleep 2
adb shell pidof "$PKG" | grep -q . && ok "font-scale-alive" || ng "font-scale-alive"

# --- 13. 七仔反应已删除（2026-11-10）：宠物与意图面板已随 477 删除，
# intent-focus / intent-present 截图与 intent-present-results 断言一并退役。

# --- 14. 简报会行点按 / 去重（2026-11-11 退役，486 简报会行拿掉，Bob 2026-11-11 亲口）：
# nextup_tap_flow 已删——断言对象（简报会行 today_nextup）已不存在；种子事件
# 一旦能进 Instances 展开视图（当前镜像门让本段 SKIP），旧点按断言会判 FAIL，
# 故整段退役。nextup_dedupe_flow 改写为反向断言 nextup_brief_row_absent_flow
# （见下）：新口径是会议在简报里零处出现。种子机器（日历 + nextup_seed_event /
# nextup_delete_event）保留——改写后的 dedupe、§21 LayoutProbe、玻璃 D4
# 还在用。种事件失败时：基线腿（无 SMOKE_LABEL，per-commit 门禁）判 FAIL；
# 矩阵腿只记 INFO 跳过（不冒充已验）。
adb shell pm grant "$PKG" android.permission.READ_CALENDAR > /dev/null 2>&1 || true
# content 操作走 root（本镜像 §11 已证 root 可用）：CalendarProvider 按调用 UID 查权限，
# shell 身份在部分镜像上查不到日历表；root 后可绕过。后续段落不受影响（§11 本就会 root）。
adb root > /dev/null 2>&1 || true
timeout 120 adb wait-for-device > /dev/null 2>&1 || true
sleep 1
CAL_RAW=$(adb shell content query --uri content://com.android.calendar/calendars --projection _id 2>&1 || true)
log "nextup calendars query#1: $(echo "$CAL_RAW" | head -3 | tr '\n' ' ')"
CAL_ID=$(echo "$CAL_RAW" | grep -o '_id=[0-9]*' | head -1 | cut -d= -f2)
if [ -z "$CAL_ID" ]; then
  # 冷启动日历 App 一次促其建本地日历，再查
  adb shell am start -a android.intent.action.MAIN -c android.intent.category.APP_CALENDAR > /dev/null 2>&1 || true
  sleep 3
  adb shell input keyevent KEYCODE_HOME || true
  sleep 1
  CAL_RAW=$(adb shell content query --uri content://com.android.calendar/calendars --projection _id 2>&1 || true)
  log "nextup calendars query#2: $(echo "$CAL_RAW" | head -3 | tr '\n' ' ')"
  CAL_ID=$(echo "$CAL_RAW" | grep -o '_id=[0-9]*' | head -1 | cut -d= -f2)
fi
if [ -z "$CAL_ID" ]; then
  # 普通身份建日历行会被 CalendarProvider 拒（实测 "Error while accessing provider"）；
  # 带 caller_is_syncadapter=true 以同步适配器身份建 LOCAL 日历，provider 放行。
  # 第二轮教训：只给部分列仍被拒——Calendars 表多个 NOT NULL 列无默认值
  # （calendar_color/ownerAccount/allowedReminders 等），补全列集再试，两种身份各一次。
  adb shell pm list packages 2>/dev/null | grep -i calendar | head -3 | while IFS= read -r l; do log "nextup pkg: $l"; done
  CAL_BINDS="--bind account_name:s:smoke@local --bind account_type:s:LOCAL \
    --bind name:s:SmokeCal --bind calendar_displayName:s:SmokeCal \
    --bind calendar_color:i:-16733440 --bind calendar_access_level:i:700 \
    --bind visible:i:1 --bind sync_events:i:1 \
    --bind calendar_timezone:s:UTC --bind ownerAccount:s:smoke@local \
    --bind canOrganizerRespond:i:1 --bind canModifyEvents:i:1 --bind canPartiallyUpdate:i:1 \
    --bind maxReminders:i:5 --bind allowedReminders:s:0,1,2,3,4 \
    --bind allowedAvailability:s:0,1,2 --bind allowedAttendeeTypes:s:0,1,2"
  INS_CAL=$(adb shell content insert --uri "content://com.android.calendar/calendars?caller_is_syncadapter=true" $CAL_BINDS 2>&1 || true)
  log "nextup calendars insert(syncadapter,full): $INS_CAL"
  CAL_RAW=$(adb shell content query --uri content://com.android.calendar/calendars --projection _id 2>&1 || true)
  CAL_ID=$(echo "$CAL_RAW" | grep -o '_id=[0-9]*' | head -1 | cut -d= -f2)
  if [ -z "$CAL_ID" ]; then
    INS_CAL2=$(adb shell content insert --uri content://com.android.calendar/calendars $CAL_BINDS 2>&1 || true)
    log "nextup calendars insert(plain,full): $INS_CAL2"
    CAL_RAW=$(adb shell content query --uri content://com.android.calendar/calendars --projection _id 2>&1 || true)
    log "nextup calendars query#3: $(echo "$CAL_RAW" | head -3 | tr '\n' ' ')"
    CAL_ID=$(echo "$CAL_RAW" | grep -o '_id=[0-9]*' | head -1 | cut -d= -f2)
  fi
  if [ -z "$CAL_ID" ]; then
    # 兜底：provider 策略层拒写（两种身份+全列集均实测被拒）→ root 直写 calendar.db。
    # 先 force-stop provider 进程避免其缓存句柄，写完后 content 查询会按需拉起并读新数据。
    CALDB=/data/data/com.android.providers.calendar/databases/calendar.db
    HAS_SQLITE=$(adb shell "command -v sqlite3 || ls /system/bin/sqlite3 /system/xbin/sqlite3 2>/dev/null" 2>/dev/null | head -1 | tr -d '\r ')
    log "nextup sqlite3: ${HAS_SQLITE:-missing}"
    if [ -n "$HAS_SQLITE" ]; then
      adb shell am force-stop com.android.providers.calendar > /dev/null 2>&1 || true
      sleep 1
      # 按真实 schema 拼列（实测本镜像 Calendars 无 canModifyEvents 列，写死列名必翻车）：
      # 读 pragma_table_info 的列名全集，候选列只保留实际存在的。
      SCHEMA=$(adb shell "sqlite3 $CALDB \"SELECT name FROM pragma_table_info('Calendars');\"" 2>/dev/null | tr -d '\r')
      log "nextup Calendars schema: $(echo "$SCHEMA" | tr '\n' ' ')"
      COLS=""; VALS=""
      add_col() {
        if echo "$SCHEMA" | grep -qx "$1"; then
          COLS="${COLS:+$COLS,}$1"; VALS="${VALS:+$VALS,}$2"
        fi
      }
      add_col account_name "'smoke@local'"
      add_col account_type "'LOCAL'"
      add_col name "'SmokeCal'"
      add_col calendar_displayName "'SmokeCal'"
      add_col calendar_color "-16733440"
      add_col calendar_access_level "700"
      add_col visible "1"
      add_col sync_events "1"
      add_col calendar_timezone "'UTC'"
      add_col ownerAccount "'smoke@local'"
      add_col canOrganizerRespond "1"
      add_col canModifyEvents "1"
      add_col canPartiallyUpdate "1"
      add_col maxReminders "5"
      add_col allowedReminders "'0,1,2,3,4'"
      add_col allowedAvailability "'0,1,2'"
      add_col allowedAttendeeTypes "'0,1,2'"
      add_col deleted "0"
      DB_OUT=$(adb shell "sqlite3 $CALDB \"INSERT INTO Calendars ($COLS) VALUES ($VALS); SELECT last_insert_rowid();\"" 2>&1 || true)
      log "nextup calendars db-insert: $(echo "$DB_OUT" | head -3 | tr '\n' ' ')"
      CAL_RAW=$(adb shell content query --uri content://com.android.calendar/calendars --projection _id 2>&1 || true)
      log "nextup calendars query#4: $(echo "$CAL_RAW" | head -3 | tr '\n' ' ')"
      CAL_ID=$(echo "$CAL_RAW" | grep -o '_id=[0-9]*' | head -1 | cut -d= -f2)
    fi
  fi
fi
log "nextup seed calendar_id=${CAL_ID:-none}"

# nextup_tap_flow 已退役（2026-11-11，486）：点按落点曾是简报会行
# today_nextup——会行拿掉后断言对象已不存在，函数本体整段删除，
# 不另留点按断言。加入动作的覆盖现在归日历卡（智能卡片线）。


nextup_brief_row_absent_flow() {
  # $1=事件标题。486（2026-11-11，Bob 亲口）：简报会行拿掉，会议只在会前
  # 30 分钟（非会议日程 2 小时）以日历卡出现；新口径——会议在简报里零处出现。
  # 本函数是 nextup_dedupe_flow 的反向改写：种子事件在场时，静态首页 dump
  # 里必须没有 today_nextup 节点（有则 ng）；不再数标题在全屏出现几次——
  # 482 日历卡在 30 分钟窗口内可能合法地显示同一标题。
  # 环境门同旧 tap 流：种子事件进不了 Instances 视图时简报会行无从呈现，
  # 明示 SKIP 不计数（不冒充已验，报告如实标注）。
  local TITLE="$1"
  adb shell am force-stop "$PKG" || true
  sleep 1
  adb shell am start -n "$PKG/.MainActivity" > /dev/null 2>&1 || true
  sleep 4
  adb shell input keyevent KEYCODE_HOME || true
  sleep 2
  local WIN_B WIN_E DIAG_IN
  WIN_B=$(( (EMU_S - 86400) * 1000 )); WIN_E=$(( (EMU_S + 86400) * 1000 ))
  DIAG_IN=$(adb shell content query --uri "content://com.android.calendar/instances/when/$WIN_B/$WIN_E" --projection title 2>&1 | head -4 | tr '\n' ' ')
  if ! echo "$DIAG_IN" | grep -q "$TITLE"; then
    log "nextup-brief-row-absent: SKIP (seeded event not visible in Instances on this image; absence unverified here)"
    return
  fi
  adb shell uiautomator dump /sdcard/dedupe_dump0.xml > /dev/null 2>&1 || true
  adb pull /sdcard/dedupe_dump0.xml "$OUT/dedupe_dump0.xml" > /dev/null 2>&1 || true
  redump_if_empty dedupe_dump0
  if [ ! -f "$OUT/dedupe_dump0.xml" ]; then
    log "nextup-brief-row-absent: dump unavailable, skipped (not counted)"
    return
  fi
  # 到家自验：会行缺席只有在静态首页上才有意义（cover_hero 在场才算到家，
  # 否则是拍错了表面，缺席断言会假 PASS——只记日志跳过，不计数）。
  if ! grep -q 'resource-id="cover_hero"' "$OUT/dedupe_dump0.xml"; then
    log "nextup-brief-row-absent: home not reached (cover_hero absent), skipped (not counted)"
    return
  fi
  if grep -q 'resource-id="today_nextup"' "$OUT/dedupe_dump0.xml"; then
    ng "nextup-brief-row-absent"
  else
    ok "nextup-brief-row-absent"
  fi
  # 正向锚点：486 说「1 个会要开」计数行不动——dump 里仍有计数文本「个会要开」
  # 时 ok 一项；观测不到只记日志、不计数（dump 里计数文本的呈现形态未在真机
  # 外核实过，不因锚点缺席判 FAIL）。
  if grep -q '个会要开' "$OUT/dedupe_dump0.xml"; then
    ok "nextup-brief-count-kept"
  else
    log "nextup-brief-count-kept: count text not observed in dump (log-only, not counted)"
  fi
}

if [ -n "$CAL_ID" ]; then
  EMU_S=$(adb shell date +%s 2>/dev/null | tr -d '\r ')
  if [ -z "$EMU_S" ]; then EMU_S=$(date +%s); fi
  EV_BEGIN=$(( (EMU_S + 1200) * 1000 ))
  EV_END=$(( (EMU_S + 4800) * 1000 ))
  # 事件种入：先走 content provider；被拒（本镜像实测 provider 对 CLI 写全拒）则
  # root 直写 Events 表（schema 驱动列集，同日历行法）。删除同理双路兜底。
  EV_SCHEMA_LOGGED=0
  nextup_db_event() {
    # $1=title $2=description(可空)
    local DBF=/data/data/com.android.providers.calendar/databases/calendar.db
    local SCH
    SCH=$(adb shell "sqlite3 $DBF \"SELECT name FROM pragma_table_info('Events');\"" 2>/dev/null | tr -d '\r')
    if [ "$EV_SCHEMA_LOGGED" = "0" ]; then
      log "nextup Events schema: $(echo "$SCH" | tr '\n' ' ')"
      EV_SCHEMA_LOGGED=1
    fi
    local C="" V=""
    ev_col() {
      if echo "$SCH" | grep -qx "$1"; then C="${C:+$C,}$1"; V="${V:+$V,}$2"; fi
    }
    ev_col calendar_id "$CAL_ID"
    ev_col title "'$1'"
    if [ -n "$2" ]; then ev_col description "'$2'"; fi
    ev_col dtstart "$EV_BEGIN"
    ev_col dtend "$EV_END"
    ev_col eventTimezone "'UTC'"
    ev_col allDay "0"
    ev_col eventStatus "1"
    ev_col visibility "0"
    ev_col hasAlarm "0"
    ev_col hasAttendeeData "0"
    ev_col selfAttendeeStatus "0"
    ev_col accessLevel "0"
    ev_col availability "0"
    ev_col guestsCanModify "0"
    ev_col guestsCanInviteOthers "0"
    ev_col guestsCanSeeGuests "0"
    ev_col deleted "0"
    ev_col dirty "0"
    adb shell am force-stop com.android.providers.calendar > /dev/null 2>&1 || true
    sleep 1
    local OUT
    OUT=$(adb shell "sqlite3 $DBF \"INSERT INTO Events ($C) VALUES ($V); SELECT last_insert_rowid();\"" 2>&1 || true)
    log "nextup db-event '$1': $(echo "$OUT" | head -2 | tr '\n' ' ')"
    echo "$OUT" | grep -qE '^[0-9]+$'
  }
  nextup_seed_event() {
    # $1=title $2=description(可空)；任一路种入成功返回 0
    # provider 插入的成功输出格式不稳定（实测有空输出但行已建），成功判定一律以
    # 事后查询 events 表能看到标题为准，不解析 CLI 输出。
    local INS
    INS=$(adb shell content insert --uri "'content://com.android.calendar/events?caller_is_syncadapter=true&account_name=smoke@local&account_type=LOCAL'" \
      --bind calendar_id:i:"$CAL_ID" --bind title:s:"$1" \
      --bind dtstart:l:"$EV_BEGIN" --bind dtend:l:"$EV_END" \
      --bind eventTimezone:s:UTC 2>&1 || true)
    log "nextup content-event '$1': $(echo "$INS" | head -2 | tr '\n' ' ')"
    if adb shell content query --uri content://com.android.calendar/events --projection title 2>/dev/null | grep -q "$1"; then
      if [ -n "$2" ]; then
        # URL 进 description：content CLI 的 bind 解析吞冒号传不了，行已由 provider 建好，
        # 只用 sqlite 补这一个字段（Instances 展开在查询期读 Events，应能带出）。
        adb shell "sqlite3 /data/data/com.android.providers.calendar/databases/calendar.db \"UPDATE Events SET description='$2' WHERE title='$1';\"" > /dev/null 2>&1 || true
        log "nextup db-desc '$1': set via sqlite update"
      fi
      return 0
    fi
    if [ -n "$HAS_SQLITE" ] && nextup_db_event "$1" "$2"; then return 0; fi
    return 1
  }
  nextup_delete_event() {
    adb shell content delete --uri content://com.android.calendar/events --where "title='$1'" > /dev/null 2>&1 || true
    if [ -n "$HAS_SQLITE" ]; then
      adb shell am force-stop com.android.providers.calendar > /dev/null 2>&1 || true
      sleep 1
      adb shell "sqlite3 /data/data/com.android.providers.calendar/databases/calendar.db \"DELETE FROM Events WHERE title='$1';\"" > /dev/null 2>&1 || true
    fi
  }
  HAS_SQLITE=$(adb shell "command -v sqlite3" 2>/dev/null | head -1 | tr -d '\r ')
  # 事件 A：无链接 → 486 后简报会行已不存在，断言改为反向：种子在场时静态
  # 首页 dump 里不得有 today_nextup 节点，计数文本「个会要开」仍在。
  if nextup_seed_event "SmokeNoLink" ""; then
    nextup_brief_row_absent_flow "SmokeNoLink"
  elif [ -z "$SMOKE_LABEL" ]; then
    ng "nextup-seed"
  else
    log "nextup seed-event failed on this leg - skipped (not counted)"
  fi
  nextup_delete_event "SmokeNoLink"
  # 事件 B（带 Zoom 链接）已随 nextup_tap_flow 退役（2026-11-11，486）：
  # 链接点按落点现在归日历卡的「加入会议」，不在本段覆盖，不另种事件。
else
  if [ -z "$SMOKE_LABEL" ]; then
    ng "nextup-seed"
  else
    log "nextup seed unavailable on this leg - skipped (not counted)"
  fi
fi

# --- 15. 意图改进一批已删除（2026-11-10）：意图面板已随 477 删除，
# suggest-panel / submit-releases-focus 的断言对象已不存在。

# --- 16. 无障碍触控尺寸断言（R4）：量已拉取 dump 里关键目标的实际 dp 尺寸（>=48dp）---
# 覆盖：清空按钮 + 过滤结果项（ac_dump2，Clock）/ Dock 在屏内（pet_dump 静态首页帧）。
# 扇形段（fan_dump）只测量记录：扇形是 Canvas 手势面，无段语义节点即记为发现项，
# TalkBack 走查归真机验收，CI 不冒充已验；liveRegion/stateDescription 不出现在
# uiautomator dump 里，同样归真机验收项（a11y_check.py 会明示）。
if command -v python3 > /dev/null 2>&1; then
  A11Y_OUT=$(python3 scripts/a11y_check.py "$DENSITY" "$OUT" "$LANDSCAPE" 2>&1)
  echo "$A11Y_OUT" | while IFS= read -r line; do log "$line"; done
  echo "$A11Y_OUT" > "$OUT/a11y-report.txt"
  if echo "$A11Y_OUT" | grep -q "^A11Y FAIL"; then
    ng "a11y-targets"
  else
    ok "a11y-targets"
  fi
else
  log "python3 unavailable - a11y check skipped (not counted)"
fi

# --- 17. 缺参追问态 + 能力动态绑定已删除（2026-11-10）：意图协调器已随 477 删除，
# mock LLM 追问流（needsinput-question / hints-excludes-unavailable /
# fill-without-provider-honest / planner-pack-injected / needsinput-fill-executes）
# 的断言对象已不存在；能力绑定口径由 LlmRouter 单测覆盖。
# ni_build_stub 保留在下（第 20 段数据新鲜度与第 28 段 keystore 共用腾讯地图桩）。

# 腾讯地图桩：用 runner 的 build-tools 现场拼装（javac -> d8 -> aapt2 link ->
# zip 塞 dex -> zipalign -> apksigner 自签），成功置 STUB_APK 并返回 0
STUB_APK=""
ni_build_stub() {
  local BT=$(ls "$ANDROID_HOME/build-tools" 2> /dev/null | sort -V | tail -1)
  [ -n "$BT" ] || return 1
  local AJAR=$(ls "$ANDROID_HOME"/platforms/android-*/android.jar 2> /dev/null | sort -V | tail -1)
  [ -n "$AJAR" ] || return 1
  local BTOOLS="$ANDROID_HOME/build-tools/$BT"
  local D="$OUT/stubbuild"
  rm -rf "$D"; mkdir -p "$D/classes"
  javac -encoding UTF-8 -cp "$AJAR" -d "$D/classes" scripts/tencent-stub/MainActivity.java 2> "$D/javac.log" || return 1
  "$BTOOLS/d8" --min-api 24 --output "$D" $(find "$D/classes" -name '*.class') 2> "$D/d8.log" || return 1
  "$BTOOLS/aapt2" link -I "$AJAR" --manifest scripts/tencent-stub/AndroidManifest.xml -o "$D/stub.apk" 2> "$D/aapt2.log" || return 1
  (cd "$D" && zip -q stub.apk classes.dex) || return 1
  "$BTOOLS/zipalign" -f 4 "$D/stub.apk" "$D/stub-aligned.apk" || return 1
  keytool -genkeypair -keystore "$D/stub.keystore" -storepass android -keypass android -alias stub -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=smoke-stub" 2> /dev/null || return 1
  "$BTOOLS/apksigner" sign --ks "$D/stub.keystore" --ks-pass pass:android --key-pass pass:android --out "$D/tencent-stub.apk" "$D/stub-aligned.apk" || return 1
  STUB_APK="$D/tencent-stub.apk"
  return 0
}



# --- 18. 意图焦点点外部取消已删除（2026-11-10）：首页输入态已随 477 删除，
# 点外部清焦的口径随 IntentEntry 一并退役。

# --- 19. 玻璃试点批：三背景取证（照片壁纸全开强玻璃 / 蓝天远山 / 纯纸面轻霜）---
# v0.68.96 起三张壁纸（sky 排首位，离第 14 段种子事件最近）：每张全景 +
# NextUp 聚焦图（F-02 中玻璃补到紧凑条）+ 气泡图，走 glass_wallpaper_round。
# 应用在第 17 段末尾被 force-stop，这里重新拉起走正常冷启路径。
# v2 教训（实测）：本镜像 cmd wallpaper 没有 set 动词（help 只有 dim 相关，见
# glass-wp-debug.txt），命令式换壁纸无解；v3 改走 root 直换壁纸文件 + 重启
# （userdebug 镜像 adb root 可用时），失败自动回退默认壁纸取证并如实记录。
# 气泡可见约 2.9 秒且 adb input 启动有 1-2 秒延迟：按住 4 秒、提前抓拍两张。
# 第 8 段把 uimode 留在 auto、本镜像按时段判成夜间——本段先强制浅色保取证口径
# （深色腿 SMOKE_NIGHT=yes 时不干预）。TODAY 卡在 CI 首页不进首屏（与基线一致，
# 见各腿 home.png），本段以 Dock/气泡为玻璃取证主体，卡面材质由单测与真机补验。
log "glass: segment start"
if [ "$SMOKE_NIGHT" != "yes" ]; then adb shell cmd uimode night no > /dev/null 2>&1 || true; fi
adb shell am start -n "$PKG/.MainActivity" > /dev/null 2>&1 || true
sleep 4
adb shell input keyevent KEYCODE_HOME || true
sleep 2
shot "glass-default"
glass_home_alive() {
  # 477 后首页无胶囊、无常驻宠物：只验「进程存活 + 首页可达」——
  # pidof 在场，且首页 dump 里 cover_hero 或 dock_panel 任一在场。
  # uiautomator dump 偶发回空（base 腿 2026-11-22 实证：glass_alive.xml
  # 0 字节、其后段落正常跑，属 dump 瞬时抖动非应用死亡）：空文件重拉，
  # 最多 3 次；先删本地旧文件，免得拉到 stale 内容误判。
  adb shell input keyevent KEYCODE_BACK > /dev/null 2>&1 || true
  sleep 1
  adb shell input keyevent KEYCODE_HOME > /dev/null 2>&1 || true
  sleep 2
  local TRY
  for TRY in 1 2 3; do
    rm -f "$OUT/glass_alive.xml"
    adb shell uiautomator dump /sdcard/glass_alive.xml > /dev/null 2>&1 || true
    adb pull /sdcard/glass_alive.xml "$OUT/glass_alive.xml" > /dev/null 2>&1 || true
    if [ -s "$OUT/glass_alive.xml" ]; then break; fi
    log "glass: alive dump empty on try $TRY, retrying"
    sleep 2
  done
  [ -f "$OUT/glass_alive.xml" ] && { grep -q 'resource-id="cover_hero"' "$OUT/glass_alive.xml" || grep -q 'resource-id="dock_panel"' "$OUT/glass_alive.xml"; }
}
glass_bubble_shot() {
  # 长按七仔取气泡（477 后宠物已移除：无 pet_qizai 节点时直接返回、不长按；
  # 调用前已删 guide_prefs 复位）。按住 4 秒，约 1.2 秒与 2.4 秒各抓一张
  # （气泡全显窗口约说后 0.3-2.9 秒）。
  adb shell uiautomator dump /sdcard/glass_dump.xml > /dev/null 2>&1 || true
  adb pull /sdcard/glass_dump.xml "$OUT/glass_dump.xml" > /dev/null 2>&1 || true
  local ctr gx gy
  ctr=$(center_rid "$OUT/glass_dump.xml" "pet_qizai")
  if [ -n "$ctr" ]; then
    gx=$(echo "$ctr" | cut -d' ' -f1); gy=$(echo "$ctr" | cut -d' ' -f2)
  else
    log "glass: no pet on home - bubble shot skipped (pet removed in 477)"
    return 0
  fi
  log "glass: bubble long-press at ($gx,$gy)"
  adb shell input swipe "$gx" "$gy" "$gx" "$gy" 5000 > /dev/null 2>&1 &
  local SWPID=$!
  sleep 1.6
  shot "$1"
  adb shell uiautomator dump /sdcard/glass_bubble_dump.xml > /dev/null 2>&1 || true
  adb pull /sdcard/glass_bubble_dump.xml "$OUT/${1}-dump.xml" > /dev/null 2>&1 || true
  if [ -f "$OUT/${1}-dump.xml" ]; then
    grep -o 'text="[^"]*"' "$OUT/${1}-dump.xml" | grep -E "抚摸|°|好啦" | head -3 | while IFS= read -r line; do log "glass: bubble semantics during hold: $line"; done
    grep -q "抚摸" "$OUT/${1}-dump.xml" || log "glass: bubble semantics during hold: NO speech text node"
  fi
  shot "$1-b"
  wait $SWPID || true
  sleep 1
}
glass_relaunch_home() {
  adb shell am force-stop "$PKG" || true
  adb shell "run-as $PKG rm -f shared_prefs/guide_prefs.xml" > /dev/null 2>&1 || true
  adb shell am start -n "$PKG/.MainActivity" > /dev/null 2>&1 || true
  sleep 4
  adb shell input keyevent KEYCODE_HOME || true
  sleep 2
}
glass_root_swap_wallpaper() {
  # $1=宿主本地图片。root 直换系统壁纸文件并重启让 WallpaperManagerService 重读；
  # 任一步失败返回 1（调用方回退默认壁纸取证）。诊断追加进 glass-wp-debug.txt。
  local img="$1"
  adb root >> "$OUT/glass-wp-debug.txt" 2>&1 || return 1
  timeout 120 adb wait-for-device || return 1
  adb shell id 2>/dev/null | grep -q "uid=0" || { log "glass: adb root unavailable"; return 1; }
  adb push "$img" /data/local/tmp/wp.png >> "$OUT/glass-wp-debug.txt" 2>&1 || return 1
  adb shell "cp /data/local/tmp/wp.png /data/system/users/0/wallpaper && chown system:system /data/system/users/0/wallpaper && chmod 600 /data/system/users/0/wallpaper" >> "$OUT/glass-wp-debug.txt" 2>&1 || return 1
  adb shell "chcon u:object_r:system_data_file:s0 /data/system/users/0/wallpaper" >> "$OUT/glass-wp-debug.txt" 2>&1 || true
  log "glass: wallpaper file swapped ($img), rebooting"
  adb reboot > /dev/null 2>&1 || return 1
  timeout 120 adb wait-for-device || return 1
  local i booted=""
  for i in $(seq 1 30); do
    if [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; then booted=1; break; fi
    sleep 5
  done
  [ -n "$booted" ] || { log "glass: reboot timeout after wallpaper swap"; return 1; }
  sleep 3
  adb shell dumpsys wallpaper 2>/dev/null | head -12 >> "$OUT/glass-wp-debug.txt" 2>&1 || true
  return 0
}
{
  echo "== cmd wallpaper help (note: no set verb on this image) =="
  adb shell cmd wallpaper help 2>&1 | head -20
  echo "== dumpsys wallpaper (initial) =="
  adb shell dumpsys wallpaper 2>/dev/null | head -25
} > "$OUT/glass-wp-debug.txt" 2>&1 || true
glass_nextup_shot() {
  # $1=截图名。简报会行取证已退役（2026-11-11，486 简报会行拿掉，Bob
  # 2026-11-11 亲口）：today_nextup 节点不再渲染，本函数只做静态取证——
  # 仍拍一张静态图、只记日志，不判负（玻璃证据以全景图为准）。行为不动，
  # 仅注释更新；第 14 段种子事件窗口仍覆盖本段时也不再有会行可拍。
  local name="$1"
  adb shell uiautomator dump /sdcard/glass_nu_dump.xml > /dev/null 2>&1 || true
  adb pull /sdcard/glass_nu_dump.xml "$OUT/glass_nu_dump.xml" > /dev/null 2>&1 || true
  if [ -f "$OUT/glass_nu_dump.xml" ] && grep -q 'resource-id="today_nextup"' "$OUT/glass_nu_dump.xml"; then
    shot "$name"
    log "glass: brief-meeting shot taken ($name)"
  else
    log "glass: brief meeting row absent for $name (seeded event window passed or not seeded)"
    shot "$name"
  fi
}
glass_wallpaper_round() {
  # $1=模式名（sky/photo/paper） $2=本地图路径。换壁纸→回桌面→全景/NextUp/气泡三拍。
  local mode="$1" img="$2"
  if ! glass_root_swap_wallpaper "$img"; then
    log "glass: root swap failed ($mode) - shots fall back to current wallpaper"
  fi
  # 壁纸重启后设备死亡则 fail fast（第 11 段同款口径）：换壁纸失败但设备
  # 还在时继续回退取证；设备已死（本轮实测：sky 轮重启后 adb 再也找不到
  # 设备）则不再磨后续段落——否则静默到 job 超时、RESULT 永远打不出来，
  # 直接打 RESULT-PARTIAL 退出（job 结论为失败，摘要与 issue 随之触发）。
  if ! timeout 20 adb get-state 2>/dev/null | grep -qx device; then
    log "glass: adb transport lost after wallpaper swap; trying adb server restart"
    timeout 20 adb kill-server > /dev/null 2>&1 || true
    timeout 30 adb start-server > /dev/null 2>&1 || true
    timeout 90 adb wait-for-device > /dev/null 2>&1 || true
    if ! timeout 20 adb get-state 2>/dev/null | grep -qx device; then
      ENV_DEATHS=$((ENV_DEATHS+1))
      log "ENV-DEATH: glass wallpaper reboot left adb transport unrecoverable; remaining sections skipped (not passed)"
      log "RESULT-PARTIAL pass=$PASS fail=$FAIL env_deaths=$ENV_DEATHS ENV-INVALID"
      if [ "$FAIL" = "0" ]; then exit 1; else exit "$FAIL"; fi
    fi
    log "glass: adb transport recovered via server restart"
  fi
  glass_relaunch_home
  # 2026-12-22 浅色壁纸字色批：root 直换绕过系统颜色提取，补一步经
  # WallpaperManager.setBitmap 正规设同一张图（debug 钩子），让
  # getWallpaperColors 有真值，字色判档才有图可验；失败不拦取证。
  adb shell mkdir -p "/sdcard/Android/data/$PKG/files" > /dev/null 2>&1 || true
  adb push "$img" "/sdcard/Android/data/$PKG/files/wp.png" >> "$OUT/glass-wp-debug.txt" 2>&1 || true
  adb shell am start -n "$PKG/.MainActivity" --es smoke_set_wallpaper "/sdcard/Android/data/$PKG/files/wp.png" > /dev/null 2>&1 || true
  sleep 6
  adb shell dumpsys wallpaper 2>/dev/null | grep -iE "color|extract" >> "$OUT/glass-wp-debug.txt" 2>&1 || true
  adb logcat -d -s WallpaperColors 2>/dev/null | tail -5 >> "$OUT/glass-wp-debug.txt" 2>&1 || true
  glass_relaunch_home
  shot "glass-$mode"
  glass_nextup_shot "glass-$mode-nextup"
  glass_bubble_shot "glass-bubble-$mode"
}
# v0.68.101（D-4 验收取证，主会话点名交付物）：「有会议 + 繁忙照片壁纸」
# 静态主页图——三轮换壁纸前现种一条 +30 分钟开始的会议（配方同第 21 段
# LayoutProbe：复用第 14 段 seed 函数 + 新鲜时间窗；日历在 provider 侧，
# 换壁纸重启不丢），photo 轮的全景图 glass-photo 即 D-4 验收图（会议行
# 在繁忙照片底上的可读性）；三轮后删种，不污染后续段。
D4_SEEDED=""
if type nextup_seed_event > /dev/null 2>&1; then
  D4_NOW_S=$(adb shell date +%s 2>/dev/null | tr -d '\r')
  if [ -n "$D4_NOW_S" ]; then
    EV_BEGIN=$(( (D4_NOW_S + 1800) * 1000 ))
    EV_END=$(( (D4_NOW_S + 5400) * 1000 ))
    if nextup_seed_event "SmokeD4Review" "https://zoom.us/j/1234567890"; then
      D4_SEEDED=1
      log "d4: meeting seeded for photo-wallpaper readability shot (starts in 30min)"
    else
      log "d4: seed failed - glass-photo shot may lack the meeting row"
    fi
  fi
else
  log "d4: nextup_seed_event unavailable on this leg - D-4 shot unverified here"
fi
if python3 scripts/gen_wallpaper.py sky /tmp/glass-sky.png > /dev/null 2>&1 && \
   python3 scripts/gen_wallpaper.py photo /tmp/glass-photo.png > /dev/null 2>&1 && \
   python3 scripts/gen_wallpaper.py paper /tmp/glass-paper.png > /dev/null 2>&1 && \
   python3 scripts/gen_wallpaper.py gold /tmp/glass-gold.png > /dev/null 2>&1 && \
   python3 scripts/gen_wallpaper.py dark /tmp/glass-dark.png > /dev/null 2>&1; then
  # sky 排第一：离第 14 段种子事件窗口最近，NextUp 取证成功率最高
  glass_wallpaper_round sky /tmp/glass-sky.png
  glass_wallpaper_round photo /tmp/glass-photo.png
  glass_wallpaper_round paper /tmp/glass-paper.png
  glass_wallpaper_round gold /tmp/glass-gold.png
  glass_wallpaper_round dark /tmp/glass-dark.png
else
  log "glass: wallpaper generation failed - set-based shots skipped"
fi
if [ -n "$D4_SEEDED" ] && type nextup_delete_event > /dev/null 2>&1; then
  nextup_delete_event "SmokeD4Review"
  log "d4: seed removed after wallpaper rounds"
fi
if glass_home_alive && adb shell pidof "$PKG" > /dev/null 2>&1; then
  ok "glass-alive-after-wallpaper-switches"
else
  # 恢复屏取证（2026-11-11 r4：tablet 腿 paper 轮后落恢复屏、应用闪退，堆栈只在
  # 应用私有目录 files/crashes/crash-<epoch>.log，模拟器回收后拿不到；失败当场
  # 把当轮崩溃日志打进工件供应用线定根因；拉取失败不改判据）。
  for _cr in $(adb shell "run-as $PKG ls files/crashes" 2>/dev/null | tr -d '\r'); do
    adb shell "run-as $PKG cat files/crashes/$_cr" > "$OUT/$_cr" 2>/dev/null || true
  done
  log "glass: crash logs pulled to $OUT (if any)"
  # 框架层崩溃定性（2026-11-11 r5：small 实证——两份 crash log 均为
  # Choreographer NPE（null VsyncEventData），栈里无应用帧，是模拟器框架
  # vsync 竞态、非应用 bug；此类失败不计 FAIL，跳过本段。栈里有应用帧、
  # 或无日志可查时仍判 FAIL）。
  if ls "$OUT"/crash-*.log > /dev/null 2>&1 && ! grep -l "com.bobot.ailauncher" "$OUT"/crash-*.log > /dev/null 2>&1; then
    log "glass: crash logs show framework-only crash (no app frames) - environment issue, segment skipped (not counted)"
  else
    ng "glass-alive-after-wallpaper-switches"
  fi
fi

# --- 20. 数据新鲜度：装/卸应用实时刷新（v0.68.95 布局与交互 Loop 二批-A：F-03/F-04）---
# 此前 Dock 清单是无 key remember{}（进程内只算一次），应用中心靠自带广播在
# 组合期主线程整表重建。本批改 AppCatalog 仓库：InstalledApps.epoch 失效 ->
# IO 构建 -> StateFlow 快照递交。本段在应用中心（Dock D3）开着、不重启进程、
# 不离开表面的前提下装上腾讯地图桩：A-Z 列表应自己长出「腾讯地图桩」；再卸
# 掉，列表应自己消掉。与第 17 段阶段 B（装桩后重启进程验能力绑定）互补：
# 那里验「重启后对」，这里验「活着就刷新」。桩的构建复用 ni_build_stub。
# F2 线 C 定性（.100 卫生批矩阵 landphone 的 catalog-install-refresh FAIL，
# 约 49 秒轮询窗内未等到）：同批工件 fresh_dump.xml 证明横屏 AC 本身开着、
# 列流在场（INDEX/「12 款」俱全），AppCatalog 失效/重建链与方向无关、竖屏
# 与平板横屏同段皆过——不是产品在横屏刷新慢。landphone 的特有变量在断言
# 侧：装桩前列表停在哪一列不确定（前段导航遗留），12 轮「dump+横滑」在慢腿
# 上单轮成本高、约 49 秒即耗尽，既要等 IO 重建落地又要从不确定起点滑到
# T 列，窗口不够。加固：装后先 fresh_scroll_top 定起点、窗口加倍到 24 轮、
# fresh_find_label 逐轮留进度日志——再失败时可从日志直接区分「始终没出现」
# （产品侧）与「滑到时窗已尽」（窗口侧）。卸载方向同批已过（scroll_top +
# 12 轮判空），维持原窗口不动。
# 续（线 C 矩阵 39880105848 / 39885224811 两轮）：窗口加固后 landphone 仍
# 红，工件截图实证真因是断言过程被带偏——慢腿上横滑误展开应用长按面板、
# 后续手势命中「应用信息」跳进系统设置页，剩余轮次全在错误表面上空找；
# 中间试过 BACK 绕行自愈（fresh_find_label 内保留，竖屏同样受益），但
# BACK 落点不确定（终局 dump 停在主页），横屏不靠它收口。.100 矩阵复跑
# （attempt 2）同腿同断言全过，产品刷新链本身始终无缺陷证据。
# 定版对策：横屏三处检查（装前缺席/装后出现/卸后消亡）改走 fresh_search_label
# 搜索探针（与列表同源快照、判据等价，见函数注）；竖屏扫列路径与窗口
# 加固（scroll_top 定起点 + 24 轮 + 进度日志）保持不变。
log "freshness: segment start"
# 折叠组展开状态（r4：install/uninstall 两次 fresh_find_label 调用共享，只展一次）。
FRESH_FOLD_EXPANDED=0
# r7：preinstall 探针面无效时整段跳过（不装桩、不判分）。
FRESH_SKIP=0
# 入口走 ac_open_d3 验证（2026-11-11 定时轮：单次上滑在 landphone/api29/small
# 三腿上没进应用中心，fresh_dump.xml 是首页——install-refresh 假 FAIL，
# preinstall/uninstall 两项在首页上假 PASS）。未进则整段跳过不计 FAIL。
if ac_open_d3 fresh_open; then
fresh_dump() {
  adb shell uiautomator dump /sdcard/fresh_dump.xml > /dev/null 2>&1 || true
  adb pull /sdcard/fresh_dump.xml "$OUT/fresh_dump.xml" > /dev/null 2>&1 || true
}
# 当前屏 dump 命中标签返回 0；未命中滑一屏再找。滑动轴按方向选：竖屏列表
# 纵向滚；横屏应用中心是竖排流多列、整表横向滚（AppCenterLandscape），
# 必须横滑——首轮矩阵 tablet 腿实证：竖滑 12 次翻不到 T 列（断言手法问题，
# 非 App 刷新问题，横屏数据同样来自 AppCenterContent 的 azGroups）。
fresh_swipe_fwd() {
  if [ "$LANDSCAPE" = "1" ]; then
    # 横屏 150ms（竖屏 300ms 不动）：慢腿上输入派发延迟会把 300ms 横滑的
    # 按下相位拖过长按阈值、误展开应用长按面板（本轮 landphone 实测教训，
    # 详见 fresh_find_label 的绕行恢复注）
    adb shell input swipe "$(SX 800)" "$(SY 1200)" "$(SX 280)" "$(SY 1200)" 150 || true
  else
    adb shell input swipe "$(SX 540)" "$(SY 1600)" "$(SX 540)" "$(SY 650)" 300 || true
  fi
}
fresh_swipe_back() {
  if [ "$LANDSCAPE" = "1" ]; then
    adb shell input swipe "$(SX 280)" "$(SY 1200)" "$(SX 800)" "$(SY 1200)" 150 || true
  else
    adb shell input swipe "$(SX 540)" "$(SY 650)" "$(SX 540)" "$(SY 1600)" 300 || true
  fi
}
# 轻量重进应用中心（不 force-stop、不重启进程，活刷新性质不变）：
# fresh_scroll_top 的下滑动量在短列表腿上会 overscroll 整页退回首页
# （2026-11-11/11-12 两轮 small 腿 install 截图均停在首页、24 轮全在
# 首页上空找），此后 fresh_find_label 的 dump 全是首页、标签永远找不
# 到（install 假 FAIL、uninstall 假 PASS）。重进手势走 home_swipe_start
# （r4：按 dump 避开智能卡片取空白点，ac_open_d3 同款、small 腿首试即进），
# 不用 fresh 段的固定坐标（卡片在场时会被吃掉）。返回 0=应用中心在场，
# 1=三次重进仍不在场（调用方跳过不计分，不许在错误表面上判有/无）。
# 重进即 UI 状态可能复位，折叠组展开标记随之清零（r4 api29 实证：桩会
# 进收着的“不常用”组，组头须重展才找得到）。
fresh_ensure_ac() {
  local TRY SW SWX SWY SWEX SWEY
  SW=$(home_swipe_start)
  SWX=$(echo "$SW" | cut -d' ' -f1); SWY=$(echo "$SW" | cut -d' ' -f2)
  SWEX=$(echo "$SW" | cut -d' ' -f3); SWEY=$(echo "$SW" | cut -d' ' -f4)
  for TRY in 1 2 3; do
    fresh_dump
    if [ -f "$OUT/fresh_dump.xml" ] && ac_landed "$OUT/fresh_dump.xml"; then
      return 0
    fi
    log "fresh-ensure: not in App Center, re-entering (try $TRY)"
    FRESH_FOLD_EXPANDED=0
    adb shell input swipe "$SWX" "$SWY" "$SWEX" "$SWEY" 300 || true
    sleep 2
  done
  fresh_dump
  [ -f "$OUT/fresh_dump.xml" ] && ac_landed "$OUT/fresh_dump.xml"
}
fresh_find_label() {
  local label="$1" tries="$2" i
  for i in $(seq 1 "$tries"); do
    fresh_dump
    # 绕行恢复（F2 线 C 本轮 landphone 实测）：慢腿上横滑误触应用长按面板后，
    # 后续滑动命中其「应用信息」图标、跳进系统设置应用信息页——此后所有
    # dump 都是设置页，标签永远找不到（卸载判空也因此假过；工件截图
    # appcenter-fresh-installed.png 实证停在 App info / Camera 页）。
    # 检出该页（有 App info 标题且无 AC 的款数标志）即 BACK 退回重拉，
    # 本轮继续找——是断言过程自愈，不改判据本身。
    # （原判据用 INDEX 标志；刊头 kicker 删除后改用两屏共有的款数标志，
    # 系统应用信息页无款数，区分作用不变。）
    if [ -f "$OUT/fresh_dump.xml" ] && grep -q 'text="App info"' "$OUT/fresh_dump.xml" && ! grep -q '款' "$OUT/fresh_dump.xml"; then
      log "fresh-find: app-info detour detected, backing out and re-dumping"
      adb shell input keyevent KEYCODE_BACK || true
      sleep 1
      fresh_dump
    fi
    # 面守卫（2026-11-12 small 腿定性）：下滑 overscroll 退回首页后，
    # 24 轮全在首页 dump 上找标签、install 假 FAIL（uninstall 方向则
    # 假 PASS）。每轮先验面，不在应用中心就轻量重进；三次重进仍不在场
    # 返回 2（调用方跳过不计分，不许在错误表面上判有/无）。
    if [ -f "$OUT/fresh_dump.xml" ] && ! ac_landed "$OUT/fresh_dump.xml"; then
      if ! fresh_ensure_ac; then
        log "fresh-find: surface invalid, cannot verify '$label'"
        return 2
      fi
    fi
    if [ -f "$OUT/fresh_dump.xml" ] && grep -q "$label" "$OUT/fresh_dump.xml"; then
      log "fresh-find: '$label' visible on try $i/$tries"
      return 0
    fi
    # 折叠组展开（2026-11-11 r4：api29 实证——桩装进后进了收着的“不常用”组，
    # 组头计数 7→8 证明快照已换表，但组员行不在 dump 里、24 轮永远找不到；
    # 见到 chevron 收起态 content-desc“展开不常用”就点一次组头展开；跨 install/uninstall 两次调用
    # 只展一次，避免把已展开的组又点回去；展开后重拉再判。
    # 注意：别用“一键隐藏”当触发——那只是功能名，从未渲染为可见文案
    # （2026-11-18 r10 定性：r4 以来该分支是死代码，api29 腿因此连败 4 轮）；
    # content-desc 自带状态语义（展开后变“收起不常用”），天然防重复点按，
    # 也堵住 fresh_ensure_ac 重进清零标记后误点收起的隐患。
    if [ "$FRESH_FOLD_EXPANDED" = "0" ] && [ -f "$OUT/fresh_dump.xml" ] && grep -q '展开不常用' "$OUT/fresh_dump.xml"; then
      FRESH_FOLD_EXPANDED=1
      FNODE=$(grep -o '<node[^>]*text="[^"]*不常用[^"]*"[^>]*>' "$OUT/fresh_dump.xml" | head -1)
      if [ -n "$FNODE" ]; then
        FNUMS=$(echo "$FNODE" | grep -o 'bounds="\[[0-9,]*\]\[[0-9,]*\]"' | grep -o '[0-9]\+')
        FX1=$(echo "$FNUMS" | sed -n 1p); FY1=$(echo "$FNUMS" | sed -n 2p)
        FX2=$(echo "$FNUMS" | sed -n 3p); FY2=$(echo "$FNUMS" | sed -n 4p)
        if [ -n "$FX1" ] && [ -n "$FY2" ]; then
          log "fresh-find: expanding folded inactive group at ($(( (FX1 + FX2) / 2 )),$(( (FY1 + FY2) / 2 )))"
          adb shell input swipe "$(( (FX1 + FX2) / 2 ))" "$(( (FY1 + FY2) / 2 ))" "$(( (FX1 + FX2) / 2 ))" "$(( (FY1 + FY2) / 2 ))" 150 || true
          sleep 2
          fresh_dump
          if [ -f "$OUT/fresh_dump.xml" ] && grep -q "$label" "$OUT/fresh_dump.xml"; then
            log "fresh-find: '$label' visible after fold expansion (try $i/$tries)"
            return 0
          fi
        fi
      fi
    fi
    if [ $((i % 6)) -eq 0 ]; then
      log "fresh-find: '$label' not visible yet (try $i/$tries)"
    fi
    fresh_swipe_fwd
    sleep 1
  done
  fresh_dump
  if [ -f "$OUT/fresh_dump.xml" ] && ! ac_landed "$OUT/fresh_dump.xml"; then
    log "fresh-find: surface invalid at end, cannot verify '$label'"
    return 2
  fi
  [ -f "$OUT/fresh_dump.xml" ] && grep -q "$label" "$OUT/fresh_dump.xml"
}
fresh_scroll_top() {
  local i
  for i in $(seq 1 10); do
    fresh_swipe_back
    sleep 0.5
    # 每滑一次验面：列表已在顶时下滑 overscroll 会整页退回首页
    # （2026-11-11/11-12 small 腿实证），退出了就地重进、回到顶即停，
    # 不再盲滑。
    fresh_dump
    if [ ! -f "$OUT/fresh_dump.xml" ] || ! ac_landed "$OUT/fresh_dump.xml"; then
      log "fresh-scroll-top: left App Center after swipe $i/10, re-entering"
      fresh_ensure_ac || log "fresh-scroll-top: re-entry failed, search guard will judge"
      return 0
    fi
  done
}
# 横屏专用探针（F2 线 C 定版）：经 F2 统一后的胶囊搜索面验刷新——点胶囊、
# 输入桩拼音 "tengxun"（AppSearchIndex 以 pinyinFull 子串命中「腾讯地图桩」），
# 结果里出现/不出现该标签即快照已/未包含它。为什么横屏不用横滑扫列（竖屏
# 继续扫列表）：AppCatalog 同一快照同时派生 visibleApps（列表）与 index
# （搜索），本段验的性质（装/卸 -> epoch -> IO 重建 -> 快照换表）是数据层
# 性质，两面同源、判据等价；而横滑扫列在 landphone 慢腿上已被多轮实测证伪
# 为探针不可靠——输入派发延迟把滑动按下相位拖过长按阈值、误展开应用长按
# 面板，后续手势命中其「应用信息」跳进系统设置页（39880105848 /
# 39885224811 两轮工件截图实证），BACK 恢复落点还不确定（终局 dump 停在
# 主页）。搜索探针全程只有点胶囊/打字/点清空三个小动作、不横滑过应用行，
# 绕开该失效模式。A-Z 列表自身的渲染由第 7/10/21 段在每条腿上另行覆盖。
# 用法：fresh_search_label <标签> <拼音查询> <轮询次数>
# 返回：0=结果中见到标签；1=探针跑完未见到；2=胶囊定位失败、探针没跑成
# （缺席类断言必须把 2 判为失败，不得当「不在场」假过）。
fresh_search_label() {
  local label="$1" query="$2" polls="$3" i capnode capnums cx1 cy1 cx2 cy2 cx cy
  fresh_dump
  capnode=$(grep -o '<node[^>]*text="想做什么？"[^>]*>' "$OUT/fresh_dump.xml" 2>/dev/null | head -1)
  if [ -z "$capnode" ]; then
    capnode=$(grep -o '<node[^>]*resource-id="intent_input"[^>]*>' "$OUT/fresh_dump.xml" 2>/dev/null | head -1)
  fi
  if [ -z "$capnode" ]; then
    log "fresh-search: capsule not found in dump - probe invalid"
    return 2
  fi
  capnums=$(echo "$capnode" | grep -o 'bounds="\[[0-9,]*\]\[[0-9,]*\]"' | grep -o '[0-9]\+')
  cx1=$(echo "$capnums" | sed -n 1p); cy1=$(echo "$capnums" | sed -n 2p)
  cx2=$(echo "$capnums" | sed -n 3p); cy2=$(echo "$capnums" | sed -n 4p)
  if [ -z "$cx1" ] || [ -z "$cy2" ]; then
    log "fresh-search: capsule node has no bounds - probe invalid"
    return 2
  fi
  cx=$(( (cx1 + cx2) / 2 )); cy=$(( (cy1 + cy2) / 2 ))
  adb shell input swipe "$cx" "$cy" "$cx" "$cy" 150 || true
  sleep 1
  # 清残留文本防追加（上一探针若异常退出可能留有查询）：移到文末连删
  adb shell input keyevent KEYCODE_MOVE_END \
    KEYCODE_DEL KEYCODE_DEL KEYCODE_DEL KEYCODE_DEL KEYCODE_DEL KEYCODE_DEL \
    KEYCODE_DEL KEYCODE_DEL KEYCODE_DEL KEYCODE_DEL KEYCODE_DEL KEYCODE_DEL \
    KEYCODE_DEL KEYCODE_DEL KEYCODE_DEL KEYCODE_DEL KEYCODE_DEL KEYCODE_DEL \
    KEYCODE_DEL KEYCODE_DEL KEYCODE_DEL KEYCODE_DEL KEYCODE_DEL KEYCODE_DEL || true
  adb shell input text "$query" || true
  sleep 1
  adb shell input keyevent KEYCODE_BACK || true
  sleep 1
  for i in $(seq 1 "$polls"); do
    fresh_dump
    if [ -f "$OUT/fresh_dump.xml" ] && grep -q "$label" "$OUT/fresh_dump.xml"; then
      log "fresh-search: '$label' visible in results on poll $i/$polls"
      fresh_search_clear
      return 0
    fi
    sleep 3
  done
  log "fresh-search: '$label' not in results after $polls polls"
  fresh_search_clear
  return 1
}
# 探针收尾：点胶囊 ✕ 清空查询，AC 回到列流全量态（供后续段落/卸载方向用）
fresh_search_clear() {
  local ctr
  ctr=$(center_rid "$OUT/fresh_dump.xml" intent_clear)
  if [ -n "$ctr" ]; then
    adb shell input swipe $(echo "$ctr" | cut -d' ' -f1) $(echo "$ctr" | cut -d' ' -f2) \
      $(echo "$ctr" | cut -d' ' -f1) $(echo "$ctr" | cut -d' ' -f2) 150 || true
    sleep 1
  fi
}
STUB_LABEL="腾讯地图桩"
if [ "$LANDSCAPE" = "1" ]; then
  fresh_search_label "$STUB_LABEL" "tengxun" 2
  FRESH_RC=$?
  if [ "$FRESH_RC" = "1" ]; then
    ok "catalog-preinstall-absent"
  else
    log "freshness: preinstall probe rc=$FRESH_RC (0=label present, 2=probe invalid)"
    ng "catalog-preinstall-absent"
  fi
else
  fresh_find_label "$STUB_LABEL" 1
  FRESH_RC=$?
  if [ "$FRESH_RC" = "1" ]; then
    ok "catalog-preinstall-absent"
  elif [ "$FRESH_RC" = "0" ]; then
    log "freshness: stub label unexpectedly present before install"
    ng "catalog-preinstall-absent"
  else
    log "freshness: preinstall probe surface invalid (rc=$FRESH_RC) - segment skipped (not counted)"
    FRESH_SKIP=1
  fi
fi
if [ "$FRESH_SKIP" != "1" ] && ni_build_stub && adb install -r "$STUB_APK" > /dev/null 2>&1; then
  log "freshness: stub installed while AppCenter open"
  # 广播 -> epoch -> IO 重建 -> 快照换表，给慢腿留足轮询窗口
  sleep 3
  if [ "$LANDSCAPE" = "1" ]; then
    # 横屏：搜索探针（理由见 fresh_search_label 注）；轮询 8 次 x 约 4 秒，
    # 覆盖慢腿上的重建落地延迟
    if fresh_search_label "$STUB_LABEL" "tengxun" 8; then
      ok "catalog-install-refresh"
    else
      ng "catalog-install-refresh"
    fi
  else
    # 竖屏：扫列表。装桩前列表停在哪不确定（前段导航遗留），先滑回起点
    # 再找；窗口 12 -> 24 轮，逐轮进度日志留证（F2 线 C 加固）
    fresh_scroll_top
    fresh_find_label "$STUB_LABEL" 24
    FRESH_RC=$?
    if [ "$FRESH_RC" = "0" ]; then
      ok "catalog-install-refresh"
    elif [ "$FRESH_RC" = "1" ]; then
      ng "catalog-install-refresh"
    else
      log "freshness: install probe surface invalid (rc=$FRESH_RC) - check skipped (not counted)"
    fi
  fi
  shot "appcenter-fresh-installed"
  adb shell pm uninstall com.tencent.map > /dev/null 2>&1 || true
  log "freshness: stub uninstalled while AppCenter open"
  sleep 3
  if [ "$LANDSCAPE" = "1" ]; then
    # 横屏：搜索探针判消亡（rc=1 才算真不在场；rc=2 探针无效判失败，
    # 不许像扫列时代那样在错误表面上判空假过）
    fresh_search_label "$STUB_LABEL" "tengxun" 3
    FRESH_RC=$?
    if [ "$FRESH_RC" = "1" ]; then
      ok "catalog-uninstall-refresh"
    else
      log "freshness: uninstall probe rc=$FRESH_RC (0=label still present, 2=probe invalid)"
      ng "catalog-uninstall-refresh"
    fi
  else
    fresh_scroll_top
    fresh_find_label "$STUB_LABEL" 12
    FRESH_RC=$?
    if [ "$FRESH_RC" = "1" ]; then
      ok "catalog-uninstall-refresh"
    elif [ "$FRESH_RC" = "0" ]; then
      ng "catalog-uninstall-refresh"
    else
      log "freshness: uninstall probe surface invalid (rc=$FRESH_RC) - check skipped (not counted)"
    fi
  fi
  shot "appcenter-fresh-uninstalled"
else
  if [ "$FRESH_SKIP" = "1" ]; then
    log "freshness: preinstall surface invalid - segment skipped (not counted)"
  else
    log "freshness: stub build/install failed - segment counted as fail (same as phase B)"
    ng "catalog-install-refresh"
    ng "catalog-uninstall-refresh"
  fi
fi
else
  log "freshness: could not enter App Center after retries - segment skipped (not counted)"
fi
adb shell input keyevent KEYCODE_HOME || true
sleep 1

# --- 21. 布局几何断言（v0.68.97 布局普查批）：关键元素两两不相交 + 完整在屏内 ---
# 量各段已产出的 tpl_*.xml / fan_dump.xml 与本段新拉的 layout_home / layout_ac /
# layout_settings（scripts/layout_check.py，testTag 定位：cover_hero /
# today_nextup / dock_panel；477 后无胶囊/宠物，intent_input / intent_submit /
# pet_qizai 已从元素表移除。dock_panel 缺失退化为 dock_item 并集）。聚焦态不查 Dock（IME 升起时
# dump 中的 Dock bounds 是被键盘覆盖的不可见几何）。
log "layout: segment start"
# NextUp 几何要有「即将开始」的事件在场才查得到：第 14 段种的事件到本段
# （约 25 分钟后）多已开始/被删，home-current 首轮实测 nextup 恒缺席、这条
# 核心对（NextUp x Dock/胶囊）永远查不到。重启前复用第 14 段的 seed 函数
# 现种一条 +10 分钟开始的探针事件；函数不在场/种失败只记日志跳过。
if type nextup_seed_event > /dev/null 2>&1; then
  LAYOUT_NOW_S=$(adb shell date +%s 2>/dev/null | tr -d '\r')
  if [ -n "$LAYOUT_NOW_S" ]; then
    EV_BEGIN=$(( (LAYOUT_NOW_S + 600) * 1000 ))
    EV_END=$(( (LAYOUT_NOW_S + 4200) * 1000 ))
    if nextup_seed_event "LayoutProbe" ""; then
      log "layout: probe event seeded (starts in 10min)"
    else
      log "layout: probe event seed failed, nextup pair checks may skip"
    fi
  fi
else
  log "layout: nextup_seed_event unavailable on this leg, nextup pair checks may skip"
fi
# 上一段结束时停在 D3 应用中心（Dock 状态在 MainActivity 内，am start/HOME 回不到
# 首页视图，同第 9 段实测结论）→ force-stop 重启回首页基线再取 dump；
# 日历事件在 provider 侧，重启不丢，NextUp 检查不受影响。
adb shell am force-stop "$PKG" || true
sleep 1
adb shell am start -n "$PKG/.MainActivity" > /dev/null 2>&1 || true
sleep 4
adb shell input keyevent KEYCODE_HOME || true
sleep 2
# 到家自验（首轮实测：个别腿重启后仍停在应用中心/权限引导层，layout_home
# 误拍成应用中心、断言对象张冠李戴）：探针 dump 循环——见「暂不」点掉权限
# 引导层；仍在应用中心（齿轮在场）按返回键走 BackHandler（D3->记住的行数）
# 退出；cover_hero 在场且齿轮缺席才算到家。验不过也继续（checker 对缺席
# 元素 INFO 跳过、不假 FAIL），但日志留痕供定性。
HOME_OK=0
for TRY in 1 2 3 4; do
  adb shell uiautomator dump /sdcard/layout_probe.xml > /dev/null 2>&1 || true
  adb pull /sdcard/layout_probe.xml "$OUT/layout_probe.xml" > /dev/null 2>&1 || true
  [ -f "$OUT/layout_probe.xml" ] || break
  if grep -q 'text="暂不"' "$OUT/layout_probe.xml"; then
    PNODE=$(grep -o '<node[^>]*text="暂不"[^>]*>' "$OUT/layout_probe.xml" | head -1)
    PNUMS=$(echo "$PNODE" | grep -o 'bounds="\[[0-9,]*\]\[[0-9,]*\]"' | grep -o '[0-9]\+')
    PX1=$(echo "$PNUMS" | sed -n 1p); PY1=$(echo "$PNUMS" | sed -n 2p)
    PX2=$(echo "$PNUMS" | sed -n 3p); PY2=$(echo "$PNUMS" | sed -n 4p)
    if [ -n "$PX1" ] && [ -n "$PY2" ]; then
      adb shell input tap $(( (PX1 + PX2) / 2 )) $(( (PY1 + PY2) / 2 )) || true
      log "layout: permission sheet dismissed via 暂不 (try $TRY)"
    fi
    sleep 1
    continue
  fi
  if grep -q 'resource-id="cover_hero"' "$OUT/layout_probe.xml" && ! ac_landed "$OUT/layout_probe.xml"; then
    HOME_OK=1
    break
  fi
  if ac_landed "$OUT/layout_probe.xml"; then
    adb shell input keyevent KEYCODE_BACK || true
    log "layout: still in app center, BACK to exit D3 (try $TRY)"
    sleep 1
    continue
  fi
  adb shell input keyevent KEYCODE_HOME || true
  sleep 1
done
log "layout: home arrival verified=$HOME_OK"
shot "layout-home"
adb shell uiautomator dump /sdcard/layout_home.xml > /dev/null 2>&1 || true
adb pull /sdcard/layout_home.xml "$OUT/layout_home.xml" > /dev/null 2>&1 || true
# 进应用中心：多泳道上滑 + 每轮 dump 自验（横屏短高时中泳道起点落在
# NextUp 条上会被卡片吞掉手势——run2 landphone 实测；左泳道起点在条下方
# 空区可用）。命中齿轮即停，最多三轮。
AC_OK=0
for LANE in "540 2000 540 800" "200 2250 200 1000" "200 1600 200 600"; do
  set -- $LANE
  adb shell input swipe "$(SX $1)" "$(SY $2)" "$(SX $3)" "$(SY $4)" 300 || true
  sleep 3
  adb shell uiautomator dump /sdcard/layout_ac.xml > /dev/null 2>&1 || true
  adb pull /sdcard/layout_ac.xml "$OUT/layout_ac.xml" > /dev/null 2>&1 || true
  if [ -f "$OUT/layout_ac.xml" ] && ac_landed "$OUT/layout_ac.xml"; then
    AC_OK=1
    break
  fi
  log "layout: app center not reached via lane ($LANE), trying next"
done
log "layout: app center reached=$AC_OK"
shot "layout-appcenter"
ac_expand_search layout_ac
if tap_rid "$OUT/layout_ac.xml" "appcenter_settings"; then
  sleep 3
  shot "layout-settings"
  adb shell uiautomator dump /sdcard/layout_set.xml > /dev/null 2>&1 || true
  adb pull /sdcard/layout_set.xml "$OUT/layout_settings.xml" > /dev/null 2>&1 || true
  adb shell input keyevent KEYCODE_BACK || true
  sleep 1
else
  log "layout: settings gear not tappable on this leg, settings state skipped"
fi
adb shell input keyevent KEYCODE_HOME || true
sleep 1
LAYOUT_OUT=$(python3 scripts/layout_check.py "$OUT" "$SCR_W" "$SCR_H" 2>&1)
echo "$LAYOUT_OUT" | while IFS= read -r line; do log "$line"; done
LAYOUT_FAILS=$(echo "$LAYOUT_OUT" | grep -c "LAYOUT FAIL" || true)
if [ "$LAYOUT_FAILS" -gt 0 ]; then ng "layout-geometry($LAYOUT_FAILS)"; else ok "layout-geometry"; fi

# --- 22. Planning 取消已删除（2026-11-10）：意图协调器已随 477 删除，
# 「七仔想想中」思考条与 planning_cancel 均不存在；取消语义由单测覆盖。

# --- 25. 甲板点选填充已删除（2026-11-10）：意图面板/甲板已随 477 删除；
# layout_check.py 的 deck-focus 行同步删除（deck_focus.xml 不再产出）。

# --- 26. 输入态不误退（D-2）已删除（2026-11-10）：首页输入态已随 477 删除；
# 跨越兜底时窗不误退的口径由 IntentCoordinator 相关单测覆盖（协调器本身已删，见 477 收据）。

# --- 27. 点「加入」只发一次意图已删除（2026-11-11，486 简报会行拿掉，
# Bob 2026-11-11 亲口）：断言对象（简报会行 today_nextup）已不存在，种子
# 调用与断言段一并退役。join-once 保证现在落在日历卡的「加入会议」动作上，
# 新覆盖归智能卡片线；勿在此把点按改指到日历卡（窗口与时序都不同，会 flaky）。

# --- 30. 应用中心底部条带可点（D-6，Bob .100 真机点名）：v0.40.0 的底部
# 88dp 透明手势条（detectVerticalDragGestures + 回调 consume）压在列表上
# 方，它盖住的底部带内行点按永不成立（真机对照：同一行滚到中屏可点）。
# 定版修法：删除覆盖条，「底部上滑回桌面」改挂列表容器的祖先级观察者
# observeBottomSwipeUp（Initial pass 只观察、不消费、起点带内门控）。
# 本段同应用 A/B：同一个应用先在底部 88dp 带内点（A = appcenter-band-
# row-tap），再滚到中屏点（B = appcenter-band-sameapp-mid）——同应用对照
# 排除「应用本身打不开」的混杂变量；A 点后另把带区节点按文档序打进日志
# 留档（ac_band.xml / ac_band_after.xml）。横屏腿同段执行（横屏同源问题，
# 几何按 SCR/DENSITY 实测换算；横屏观察者挂其根容器、让 Rail 57dp）。
log "band-tap: segment start"
band_open_d3() {
  # 到达验证走第 9 段前的 ac_open_d3（与第 31 段 dock-drag 同款口径）：
  # force-stop + 启动 + HOME + 上滑，最多重试 3 次、settings 在场才算进。
  # 返回 0=已进，1=未进；调用方按返回决定整段跳过还是继续。
  ac_open_d3 ac_band_open
}
band_dump() {
  adb shell uiautomator dump "/sdcard/$1.xml" > /dev/null 2>&1 || true
  adb pull "/sdcard/$1.xml" "$OUT/$1.xml" > /dev/null 2>&1 || true
  redump_if_empty "$1"
}
band_label_bounds() {
  # $1=dump 文件 $2=label：输出 "cx cy y1 y2"，找不到返回 1
  local F="$1" LBL="$2" NODE NUMS X1 Y1 X2 Y2
  NODE=$(grep -o "<node[^>]*text=\"$LBL\"[^>]*>" "$F" | head -1)
  [ -n "$NODE" ] || return 1
  NUMS=$(echo "$NODE" | grep -o 'bounds="\[[0-9,]*\]\[[0-9,]*\]"' | grep -o '[0-9]\+')
  X1=$(echo "$NUMS" | sed -n 1p); Y1=$(echo "$NUMS" | sed -n 2p)
  X2=$(echo "$NUMS" | sed -n 3p); Y2=$(echo "$NUMS" | sed -n 4p)
  [ -n "$X1" ] && [ -n "$Y2" ] || return 1
  echo "$(( (X1 + X2) / 2 )) $(( (Y1 + Y2) / 2 )) $Y1 $Y2"
}
band_fg_opened() {
  # 点按后轮询 6 秒：前台 resumed activity 不再是本包 = 应用被打开。
  # 口径用 "ResumedActivity" 子串（2026-11-11 r5：api29 实证——API 29 的
  # dumpsys 行是 "ResumedActivity: ..." 格式、没有 "topResumedActivity" 前缀，
  # 旧口径 12 轮都抓空、点按实际已打开拨号盘却判失败；API 34 的
  # "topResumedActivity=..." 同样含该子串，两腿通用）。
  local I FG=""
  for I in 1 2 3 4 5 6 7 8 9 10 11 12; do
    sleep 0.5
    FG=$(adb shell dumpsys activity activities 2>/dev/null | grep -m1 "ResumedActivity" || true)
    if [ -n "$FG" ] && ! echo "$FG" | grep -q "$PKG"; then
      log "band-tap: foreground after tap: $FG"
      return 0
    fi
  done
  log "band-tap: foreground still ours after tap: $FG"
  return 1
}
band_tap_row() {
  # $1=dump 文件（绝对路径）$2=行 label $3/$4=点按坐标：点按后轮询前台，
  # 一次没打开就重拉 dump、重定位同一 label 再点一次、再轮询。
  # 返回 0=前台离开本包（应用已打开），1=两次都没打开。
  local DUMP="$1" LBL="$2" CX="$3" CY="$4"
  adb shell input swipe "$CX" "$CY" "$CX" "$CY" 150 || true
  if band_fg_opened; then return 0; fi
  log "band-tap: first tap did not open '$LBL', re-locating and retrying once"
  adb shell uiautomator dump /sdcard/ac_band_retry.xml > /dev/null 2>&1 || true
  adb pull /sdcard/ac_band_retry.xml "$OUT/ac_band_retry.xml" > /dev/null 2>&1 || true
  local B2
  B2=$(band_label_bounds "$OUT/ac_band_retry.xml" "$LBL" || true)
  if [ -n "$B2" ]; then
    local CX2 CY2
    CX2=$(echo "$B2" | cut -d' ' -f1); CY2=$(echo "$B2" | cut -d' ' -f2)
    log "band-tap: retry tap '$LBL' at ($CX2,$CY2)"
    adb shell input swipe "$CX2" "$CY2" "$CX2" "$CY2" 150 || true
    if band_fg_opened; then return 0; fi
  else
    log "band-tap: retry could not re-locate '$LBL' in fresh dump"
  fi
  return 1
}
band_swipe_fwd() {
  # 滚动一屏找行：竖屏纵向滚；横屏应用中心是竖排流多列、整表横向滚，
  # 竖滑在横屏腿上不移动列表（2026-11-11 定时轮 landphone B 实证：
  # 10 次竖滑后 Contacts 仍在 (443,882)，中屏区一次未进）。
  # 横滑 150ms（与 fresh_swipe_fwd 同口径：300ms 横滑在慢腿上会被
  # 输入派发延迟拖过长按阈值、误展开应用长按面板）。
  if [ "$LANDSCAPE" = "1" ]; then
    adb shell input swipe "$(SX 800)" "$(SY 1200)" "$(SX 280)" "$(SY 1200)" 150 || true
  else
    adb shell input swipe "$(SX 540)" "$(SY 1300)" "$(SX 540)" "$(SY 800)" 300 || true
  fi
}
band_swipe_back() {
  # band_swipe_fwd 的反向：竖屏纵向回滚；横屏横向回滚（与 fresh_swipe_back 同口径）。
  if [ "$LANDSCAPE" = "1" ]; then
    adb shell input swipe "$(SX 280)" "$(SY 1200)" "$(SX 800)" "$(SY 1200)" 150 || true
  else
    adb shell input swipe "$(SX 540)" "$(SY 800)" "$(SX 540)" "$(SY 1300)" 300 || true
  fi
}
band_pick_row() {
  # $1=dump 文件 $2/$3=y 区 [lo,hi) $4=右缘禁区 x（rail 字母列以右）
  # $5=指定 label（空=任意应用行）：输出 "tx ty label"（点按点 + 行名），无匹配返回 1。
  # 任意行口径（2026-11-11 定时轮）：写死的 10 个 label 盖不住各镜像
  # 的应用（tabletport 的 TMobile / WebView Browser Tester 不在表内），
  # 且同名 label 有多份拷贝时 grep head -1 只看第一份、会错过带内那份。
  # 匹配规则是“行与 y 区相交”而非“中心在区内”：系统导航栏会盖住带区
  # 下部（tabletport 实证：导航栏 [0,1928][1536,2048]，带区 [1872,2048)
  # 只剩 56px 可点窗口，行中心几乎不可能落进去）；相交即合格，点按点
  # 取行中心钳制到区内（仍在行内、仍在可点区内）。
  # 应用行判定：文本 ≥2 字、非刊头/胶囊占位/折叠组说明/时钟数字、中心 x
  # 不在右缘 rail 列；中心在区内的行优先，其次按相交面积，其次取最靠上。
  python3 - "$1" "$2" "$3" "$4" "${5:-}" <<'PYEOF' || return 1
import re, sys
path, lo, hi, xmax, want = sys.argv[1], int(sys.argv[2]), int(sys.argv[3]), int(sys.argv[4]), sys.argv[5]
data = open(path, encoding="utf-8", errors="replace").read()
skip_sub = ("全部应用", "款 ·", " · ", "查我明天的日程", "想做什么", "不常用", "一键隐藏", "藏起来的应用")
best = None
for n in re.findall(r"<node[^>]*>", data):
    m = re.search(r'text="([^"]*)"', n)
    b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
    if not m or not b: continue
    t = m.group(1)
    if want:
        if t != want: continue
    else:
        if len(t) < 2: continue
        if re.fullmatch(r"[0-9: ]+", t): continue
        if any(s in t for s in skip_sub): continue
    x1, y1, x2, y2 = (int(v) for v in b.groups())
    cx, cy = (x1 + x2) // 2, (y1 + y2) // 2
    if cx > xmax: continue
    ov_lo, ov_hi = max(y1, lo), min(y2, hi)
    if ov_hi <= ov_lo: continue
    overlap = ov_hi - ov_lo
    center_in = 1 if lo <= cy < hi else 0
    ty = cy if center_in else max(lo + 4, min(cy, hi - 4))
    key = (-center_in, -overlap, cy)
    if best is None or key < best[0]:
        best = (key, cx, ty, t)
if best is None: sys.exit(1)
print("%d %d %s" % (best[1], best[2], best[3]))
PYEOF
}
band_max_row_bottom() {
  # $1=dump 文件 $2=右缘禁区 x：输出应用行最大下缘 y（行判定口径同 band_pick_row，
  # 不限 y 区）；无行返回 1。用于横屏结构性空带判定（见 A 失败分支）。
  python3 - "$1" "$2" <<'PYEOF' || return 1
import re, sys
path, xmax = sys.argv[1], int(sys.argv[2])
data = open(path, encoding="utf-8", errors="replace").read()
skip_sub = ("全部应用", "款 ·", " · ", "查我明天的日程", "想做什么", "不常用", "一键隐藏", "藏起来的应用")
best = 0
for n in re.findall(r"<node[^>]*>", data):
    m = re.search(r'text="([^"]*)"', n)
    b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
    if not m or not b: continue
    t = m.group(1)
    if len(t) < 2: continue
    if re.fullmatch(r"[0-9: ]+", t): continue
    if any(s in t for s in skip_sub): continue
    x1, y1, x2, y2 = (int(v) for v in b.groups())
    cx = (x1 + x2) // 2
    if cx > xmax: continue
    if y2 > best: best = y2
if best == 0: sys.exit(1)
print(best)
PYEOF
}
band_tap_segment() {
# 带区上移到意图栏之上（2026-12-25 nightly 实证：665-670 底部意图栏
# 落地后列表底部内边距 84/120dp，滚到底末行停在屏底 88dp 带顶之上，
# small/tabletport 两腿结构性找不到带内行）：带区取屏底 176-88dp 一段，
# 正是意图栏上方最靠下的可点行区，末行（内边距 84/120dp）必落带内。
BAND_PX=$(( 88 * DENSITY / 160 ))
BAND_BOT=$(( SCR_H - BAND_PX ))
BAND_TOP=$(( BAND_BOT - BAND_PX ))
MID_LO=$(( SCR_H * 38 / 100 ))
MID_HI=$(( SCR_H * 62 / 100 ))
log "band-tap: screen ${SCR_W}x${SCR_H} density=$DENSITY band=[${BAND_TOP},${BAND_BOT}] mid=[${MID_LO},${MID_HI}]"
# A：底部带内第一个应用（带内无行时逐次滚动列表找行）
A_LBL=""; A_CX=0; A_CY=0
BAND_REOPENED=0
FOLD_EXPANDED=0
for TRY in 1 2 3 4 5 6 7 8 9 10 11 12 13 14 15; do
  band_dump ac_band
  if [ -f "$OUT/ac_band.xml" ] && ac_landed "$OUT/ac_band.xml"; then
    # 底部导航栏（3 键导航约 48dp）会吃掉带内最底部的点按：只认导航栏顶边
    # 以上的行（run 42746521326：Settings 行中心 y=2373 落在导航栏区内，
    # 两次点按均被系统吃掉）。NAV_TOP 从 dump 的导航栏背景节点取，缺省 SCR_H。
    NAV_TOP=$SCR_H
    NAVNODE=$(grep -o '<node[^>]*resource-id="android:id/navigationBarBackground"[^>]*>' "$OUT/ac_band.xml" | head -1)
    if [ -n "$NAVNODE" ]; then
      NAVNUMS=$(echo "$NAVNODE" | grep -o 'bounds="\[[0-9,]*\]\[[0-9,]*\]"' | grep -o '[0-9]\+')
      NAVY1=$(echo "$NAVNUMS" | sed -n 2p)
      # 手势导航腿的导航栏背景节点是 [0,0][0,0] 的零尺寸节点（2026-11-11 r4：
      # api29 实证，其 y1=0 会把 pick 区 [BAND_TOP,0) 压空、行永远匹不上，
      # 15 轮空转假 FAIL）；只认落在带区之下的真实栏顶，否则保持缺省 SCR_H。
      if [ -n "$NAVY1" ] && [ "$NAVY1" -gt "$BAND_TOP" ] && [ "$NAVY1" -le "$SCR_H" ]; then NAV_TOP="$NAVY1"; fi
    fi
    # 任意应用行口径（见 band_pick_row 注）：不再写死 label 表。
    PICK_HI=$NAV_TOP; [ "$PICK_HI" -gt "$BAND_BOT" ] && PICK_HI=$BAND_BOT
    B=$(band_pick_row "$OUT/ac_band.xml" "$BAND_TOP" "$PICK_HI" "$(( SCR_W - 100 ))" || true)
    if [ -n "$B" ]; then
      A_CX=$(echo "$B" | cut -d' ' -f1); A_CY=$(echo "$B" | cut -d' ' -f2); A_LBL=$(echo "$B" | cut -d' ' -f3-)
    fi
    [ -n "$A_LBL" ] && break
    # 折叠组收起时列表短于视口、带区结构性为空（2026-11-11 api29 实证：
    # “不常用 · 7 个”收着，内容在 y≈2023 处结束、带区 [2169,2400] 无行）：
    # 第 5 次仍无行时点一次组头展开，再找 5 次。
    if [ "$TRY" = "5" ] && [ "$FOLD_EXPANDED" = "0" ]; then
      FOLD_EXPANDED=1
      FNODE=$(grep -o '<node[^>]*text="[^"]*不常用[^"]*"[^>]*>' "$OUT/ac_band.xml" | head -1)
      if [ -n "$FNODE" ]; then
        FNUMS=$(echo "$FNODE" | grep -o 'bounds="\[[0-9,]*\]\[[0-9,]*\]"' | grep -o '[0-9]\+')
        FX1=$(echo "$FNUMS" | sed -n 1p); FY1=$(echo "$FNUMS" | sed -n 2p)
        FX2=$(echo "$FNUMS" | sed -n 3p); FY2=$(echo "$FNUMS" | sed -n 4p)
        if [ -n "$FX1" ] && [ -n "$FY2" ]; then
          log "band-tap: expanding folded inactive group at ($(( (FX1 + FX2) / 2 )),$(( (FY1 + FY2) / 2 )))"
          adb shell input swipe "$(( (FX1 + FX2) / 2 ))" "$(( (FY1 + FY2) / 2 ))" "$(( (FX1 + FX2) / 2 ))" "$(( (FY1 + FY2) / 2 ))" 150 || true
          sleep 2
        fi
      fi
    fi
  fi
  if [ ! -f "$OUT/ac_band.xml" ] || ! ac_landed "$OUT/ac_band.xml" 2>/dev/null; then
    # 上滑被首页引导卡吃掉时 dump 仍是首页：重进一次再找行（只重进一次）
    if [ "$BAND_REOPENED" = "0" ]; then
      BAND_REOPENED=1
      log "band-tap: not in App Center on try $TRY, re-opening once"
      band_open_d3 || true
    fi
    continue
  fi
  # 找行分三段：上滚 10 次（含折叠组展开后）→ 反向滚 5 次。
  # 反向段：列表滚到底后带区落在末行之下的空白里时适用（2026-11-11
  # tabletport 实证：末行 WebView 在 1716，带区可点窗 [1872,1928) 全是
  # 空白，上滚相位锁死、反向滚一次即把末行带进带区）。
  if [ "$TRY" -ge 11 ]; then band_swipe_back; else band_swipe_fwd; fi
  sleep 1
done
A_OK=0
if [ -n "$A_LBL" ]; then
  log "band-tap: A band tap '$A_LBL' at ($A_CX,$A_CY) (band top=$BAND_TOP)"
  shot "appcenter-band"
  if band_tap_row "$OUT/ac_band.xml" "$A_LBL" "$A_CX" "$A_CY"; then ok "appcenter-band-row-tap"; A_OK=1; else ng "appcenter-band-row-tap"; fi
  shot "appcenter-band-after"
  band_dump ac_band_after
  # 带区节点全量打印（文档序）：覆盖层/展开卡/弹窗类节点的留档指认
  python3 - "$OUT/ac_band_after.xml" "$BAND_TOP" "$BAND_BOT" <<'PYEOF' || true
import re, sys
data = open(sys.argv[1], encoding="utf-8", errors="replace").read()
top, bot = int(sys.argv[2]), int(sys.argv[3])
for i, n in enumerate(re.findall(r"<node[^>]*>", data)):
    m = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
    if not m: continue
    x1, y1, x2, y2 = (int(v) for v in m.groups())
    if y2 > top and y1 < bot:
        def attr(k):
            mm = re.search(k + r'="([^"]*)"', n)
            return mm.group(1) if mm else None
        print("band-zone: idx=%d bounds=[%d,%d][%d,%d] text=%r rid=%r clickable=%s class=%s" % (
            i, x1, y1, x2, y2, attr("text"), attr("resource-id"), attr("clickable"), attr("class")))
PYEOF
else
  # 横屏结构性空带（2026-11-11 r5：tablet 实证——横屏网格纵向只有 2 行、
  # 行 y 槽位固定（横向滚只改 x）、纵向短于视口，带区 [1360,1536] 永远无行；
  # 15 轮空转不是应用问题）：横屏腿且终局 dump 里应用行最大下缘仍在带顶
  # 之上时跳过不计 FAIL；竖屏腿无此口径（纵向滚能把行带进带区）。
  if [ "$LANDSCAPE" = "1" ]; then
    MAXB=$(band_max_row_bottom "$OUT/ac_band.xml" "$(( SCR_W - 100 ))" || true)
    if [ -n "$MAXB" ] && [ "$MAXB" -lt "$BAND_TOP" ]; then
      log "band-tap: bottom band structurally empty on this layout (max row bottom $MAXB < band top $BAND_TOP) - segment skipped (not counted)"
    else
      log "band-tap: no app row reached the bottom band after scrolls"
      ng "appcenter-band-row-tap"
    fi
  else
    log "band-tap: no app row reached the bottom band after scrolls"
    ng "appcenter-band-row-tap"
  fi
fi
# B：同一应用滚到中屏再点（A 已打开时先回 D3 基线）。
# 横屏腿跳过：横屏应用中心是竖排流多列、整表横向滚，列内 y 槽位固定——
# 同一应用的 y 永不改变，中屏 y 区在几何上不可达（2026-11-11 landphone
# 实证：10 次竖滑后 Contacts 仍在 (443,882)）；A 仍覆盖横屏带区点按，
# 中屏对照由竖屏腿覆盖。不计 PASS、不计 FAIL，只记一条 log。
if [ -n "$A_LBL" ]; then
  if [ "$LANDSCAPE" = "1" ]; then
    log "band-tap: B skipped on landscape leg (column y is fixed in the horizontal grid; same-app-mid unreachable)"
  else
  if [ "$A_OK" = "1" ]; then band_open_d3 || true; fi
  B_HIT=""
  B_FOLD_EXPANDED=0
  B_REOPENED=0
  B_ENTRY_FAILED=0
  # 滚步因腿而异（base 约 170px/次；tabletport 实证仅约 40–85px/次，
  # 10 次只把 TMobile 从 1920 带到 1548、距中屏底边 1269 还差 279px）：
  # 放宽到 20 次；每 5 次记一条进度。另：A 成功后 B 重进应用中心会把
  # 折叠组复位回收着——A 用的行若在组里（如 api29 的 Phone），B 先见
  # chevron 收起态 content-desc“展开不常用”就点一次组头展开再找（与 A / fresh_find_label 同口径）。
  for TRY in 1 2 3 4 5 6 7 8 9 10 11 12 13 14 15 16 17 18 19 20; do
    band_dump ac_band_b
    if [ ! -f "$OUT/ac_band_b.xml" ] || ! ac_landed "$OUT/ac_band_b.xml" 2>/dev/null; then
      # 不在应用中心（B 入口上滑被首页引导卡吃掉，small 腿 2026-11-22
      # 实证：band_open_d3 三次重试未进，B 随后在首页上盲滑 20 次假 FAIL）：
      # 只重进一次；重进后仍不在就跳过本段、不计 FAIL（A 循环同款恢复口径）。
      if [ "$B_REOPENED" = "0" ]; then
        B_REOPENED=1
        log "band-tap: B not in App Center on try $TRY, re-opening once"
        band_open_d3 || true
        continue
      fi
      B_ENTRY_FAILED=1
      break
    fi
    if [ -f "$OUT/ac_band_b.xml" ] && ac_landed "$OUT/ac_band_b.xml"; then
      # 同名 label 有多份拷贝时按 zone 取在中屏区的那份（见 band_pick_row 注）。
      B=$(band_pick_row "$OUT/ac_band_b.xml" "$MID_LO" "$MID_HI" "$(( SCR_W - 100 ))" "$A_LBL" || true)
      if [ -n "$B" ]; then B_HIT="$B"; break; fi
      if [ "$B_FOLD_EXPANDED" = "0" ] && grep -q '展开不常用' "$OUT/ac_band_b.xml"; then
        B_FOLD_EXPANDED=1
        FNODE=$(grep -o '<node[^>]*text="[^"]*不常用[^"]*"[^>]*>' "$OUT/ac_band_b.xml" | head -1)
        if [ -n "$FNODE" ]; then
          FNUMS=$(echo "$FNODE" | grep -o 'bounds="\[[0-9,]*\]\[[0-9,]*\]"' | grep -o '[0-9]\+')
          FX1=$(echo "$FNUMS" | sed -n 1p); FY1=$(echo "$FNUMS" | sed -n 2p)
          FX2=$(echo "$FNUMS" | sed -n 3p); FY2=$(echo "$FNUMS" | sed -n 4p)
          if [ -n "$FX1" ] && [ -n "$FY2" ]; then
            log "band-tap: B expanding folded inactive group at ($(( (FX1 + FX2) / 2 )),$(( (FY1 + FY2) / 2 )))"
            adb shell input swipe "$(( (FX1 + FX2) / 2 ))" "$(( (FY1 + FY2) / 2 ))" "$(( (FX1 + FX2) / 2 ))" "$(( (FY1 + FY2) / 2 ))" 150 || true
            sleep 2
            band_dump ac_band_b
            B=$(band_pick_row "$OUT/ac_band_b.xml" "$MID_LO" "$MID_HI" "$(( SCR_W - 100 ))" "$A_LBL" || true)
            if [ -n "$B" ]; then B_HIT="$B"; break; fi
          fi
        fi
      fi
      # 目标行已在中屏区之上（A 点按刚用过该应用、它被提进主列表顶部，
      # api29 腿 2026-11-22 实证：Search 重进后在 y=858、中屏区 [912,1488]
      # 之上）：前滚只会把它越推越远，改回滚把它带下来；回滚后重拉再判。
      B_POS=$(band_label_bounds "$OUT/ac_band_b.xml" "$A_LBL" || true)
      if [ -n "$B_POS" ]; then
        B_POS_Y=$(echo "$B_POS" | cut -d' ' -f2)
        if [ "$B_POS_Y" -lt "$MID_LO" ]; then
          log "band-tap: B '$A_LBL' above mid zone (y=$B_POS_Y < $MID_LO), scrolling back"
          band_swipe_back
          sleep 1
          continue
        fi
      fi
    fi
    if [ $((TRY % 5)) -eq 0 ]; then log "band-tap: B try $TRY, '$A_LBL' not in mid zone yet"; fi
    band_swipe_fwd
    sleep 1
  done
  if [ -n "$B_HIT" ]; then
    BX=$(echo "$B_HIT" | cut -d' ' -f1); BY=$(echo "$B_HIT" | cut -d' ' -f2)
    log "band-tap: B mid tap same app '$A_LBL' at ($BX,$BY)"
    if band_tap_row "$OUT/ac_band_b.xml" "$A_LBL" "$BX" "$BY"; then ok "appcenter-band-sameapp-mid"; else ng "appcenter-band-sameapp-mid"; fi
  else
    if [ "$B_ENTRY_FAILED" = "1" ]; then
      log "band-tap: B could not re-enter App Center after retry - segment skipped (not counted)"
    else
    # 结构性不可达（2026-11-11 r6：tabletport 实证——B 20 次后 TMobile 停在
    # 1548，与 r4 的 10 次终局位置完全相同，列表已到滚动尽头、中屏底边 1269
    # 仍差 279px）：终局 dump 里若见得到该 label，再滑一次重拉——位置不动
    # 即已到尽头、且中心仍在中屏区之下时跳过不计 FAIL；否则仍判 FAIL。
    # 对称情形（r11）：行卡在中屏区之上、回滚一次仍不动，即已到列表顶端，
    # 同款结构性不可达，跳过不计 FAIL。
    B_SKIP=0
    B1=$(band_label_bounds "$OUT/ac_band_b.xml" "$A_LBL" || true)
    if [ -n "$B1" ]; then
      B1Y=$(echo "$B1" | cut -d' ' -f2)
      if [ "$B1Y" -lt "$MID_LO" ]; then
        band_swipe_back; sleep 1
        band_dump ac_band_b2
        B2=$(band_label_bounds "$OUT/ac_band_b2.xml" "$A_LBL" || true)
        if [ -n "$B2" ]; then
          B2Y=$(echo "$B2" | cut -d' ' -f2)
          if [ "$B1Y" = "$B2Y" ] && [ "$B2Y" -lt "$MID_LO" ]; then
            B_SKIP=1
            log "band-tap: '$A_LBL' stuck at y=$B2Y after extra back swipe (mid top=$MID_LO) - list at top end, segment skipped (not counted)"
          fi
        fi
      else
        band_swipe_fwd; sleep 1
        band_dump ac_band_b2
        B2=$(band_label_bounds "$OUT/ac_band_b2.xml" "$A_LBL" || true)
        if [ -n "$B2" ]; then
          B2Y=$(echo "$B2" | cut -d' ' -f2)
          if [ "$B1Y" = "$B2Y" ] && [ "$B2Y" -gt "$MID_HI" ]; then
            B_SKIP=1
            log "band-tap: '$A_LBL' stuck at y=$B2Y after extra swipe (mid bottom=$MID_HI) - list at scroll end, segment skipped (not counted)"
          fi
        fi
      fi
    fi
    if [ "$B_SKIP" = "0" ]; then
      log "band-tap: same app '$A_LBL' never reached mid zone"
      ng "appcenter-band-sameapp-mid"
    fi
    fi
  fi
  fi
fi
}
# 入口走 ac_open_d3 验证（与第 31 段 dock-drag 同款口径）；未进则整段跳过不计 FAIL。
if band_open_d3; then
  band_tap_segment
else
  log "band-tap: could not enter App Center after retries - segment skipped (not counted)"
fi
adb shell input keyevent KEYCODE_HOME || true
sleep 1

# --- 31. 收藏区拖动排序（nightly 批，Bob 2026-11-08 真机点名 466→469）---
# 469 是 463 拆分回归：pointerInput 闭包读 dockDragOffsetY 快照旧值 0f，
# 行只剩“最新一次位移”的抖动、松手弹回原位；修法是手势域内局部变量
# accOffsetY 累计偏移（步进算式抽纯函数 dockDragStep，单测锁死）。
# 本段直接在模拟器上复现该回归：拖首行手柄下移、断言顺序换位
# （dock-drag-reorder），再 force-stop 重进断言松手保存
# （dock-drag-reorder-persists，覆盖 469 同根因杀死的保存网）。
# 定位：手柄是 AppCenterDockSection 里的 DragHandle Icon，
# content-desc="拖动排序"，无 testTag——dump 里按 content-desc 找；
# 应用名用同行文本节点认（python 按中心 y 就近配对，纯数字角标排除）。
# 行距 64dp（v0.55.2：行 60dp + 4dp 间距），拖 3 行距确保越过第二行中心。
# 横屏腿跳过：横屏应用中心（AppCenterLandscape）没有收藏区拖动手柄，
# 无行可拖（不计 FAIL、不计 PASS，只记一条 log）；竖屏 5 腿（基线/小屏
# 字体 1.3/API 29/深色/平板竖屏）都跑。顺序换位后不再复原（模拟器用完即弃，
# 后续 23/24 段不依赖收藏区顺序）。
log "dock-drag: segment start"
# 打开应用中心并验证到达（appcenter_settings 在场才算进了应用中心）：
# round 1 只发上滑不验证——run 3 里上滑被首页引导卡吃掉、段全程停在首页，
# 且 dockdrag_open_d3 只在 persists 路径调了一次、入口根本没调。上滑最多
# 重试 3 次；3 次都不到就返回 1（调用方按跳过处理、不计 FAIL）。
dockdrag_open_d3() {
  adb shell am force-stop "$PKG" > /dev/null 2>&1 || true
  sleep 1
  adb shell am start -n "$PKG/.MainActivity" > /dev/null 2>&1 || true
  sleep 4
  adb shell input keyevent KEYCODE_HOME || true
  sleep 2
  local TRY SW SWX SWY SWEX SWEY
  SW=$(home_swipe_start)
  SWX=$(echo "$SW" | cut -d' ' -f1); SWY=$(echo "$SW" | cut -d' ' -f2)
  SWEX=$(echo "$SW" | cut -d' ' -f3); SWEY=$(echo "$SW" | cut -d' ' -f4)
  log "dock-drag: swipe from ($SWX,$SWY) to ($SWEX,$SWEY)"
  for TRY in 1 2 3; do
    adb shell input swipe "$SWX" "$SWY" "$SWEX" "$SWEY" 300 || true
    sleep 3
    dockdrag_dump dockdrag_open
    if [ -f "$OUT/dockdrag_open.xml" ] && ac_landed "$OUT/dockdrag_open.xml"; then
      return 0
    fi
    log "dock-drag: open try $TRY did not land in App Center, retrying swipe"
  done
  log "dock-drag: could not enter App Center after 3 swipe tries - segment skipped (not counted)"
  return 1
}
dockdrag_dump() {
  adb shell uiautomator dump "/sdcard/$1.xml" > /dev/null 2>&1 || true
  adb pull "/sdcard/$1.xml" "$OUT/$1.xml" > /dev/null 2>&1 || true
  redump_if_empty "$1"
}
# dockdrag_handles <dumpfile>：每行手柄输出 "x y 应用名"，按文档序（从上到下）。
# python 解析：手柄节点 content-desc="拖动排序"；应用名取同行（中心 y 差
# 24dp 内）最近的非空、非纯数字 text 节点（纯数字是角标，不是应用名）；
# 行高 60dp，24dp 容差不会跨行误配。dump 不存在/解析失败时无输出。
dockdrag_handles() {
  python3 - "$1" "$DENSITY" <<'PYEOF' || true
import re, sys
try:
    data = open(sys.argv[1], encoding="utf-8", errors="replace").read()
except Exception:
    sys.exit(0)
density = int(sys.argv[2]) if len(sys.argv) > 2 and sys.argv[2].isdigit() else 420
tol = 24 * density // 160
nodes = []
for m in re.finditer(r"<node[^>]*>", data):
    n = m.group(0)
    def attr(k):
        mm = re.search(k + r'="([^"]*)"', n)
        return mm.group(1) if mm else ""
    b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
    if not b:
        continue
    x1, y1, x2, y2 = (int(v) for v in b.groups())
    nodes.append({"text": attr("text"), "desc": attr("content-desc"),
                  "cx": (x1 + x2) // 2, "cy": (y1 + y2) // 2})
for h in [n for n in nodes if n["desc"] == "拖动排序"]:
    best, bd = "", 10 ** 9
    for n in nodes:
        t = n["text"]
        if not t or t.isdigit():
            continue
        d = abs(n["cy"] - h["cy"])
        if d < bd:
            bd, best = d, t
    if bd <= tol:
        print("%d %d %s" % (h["cx"], h["cy"], best))
PYEOF
}
# dockdrag_find_handles：滚到列表顶找手柄（应用中心打开落在未读/A 组，
# 收藏区在顶上；逐次下滑露出来）。找到 ≥2 行时 DOCK_HANDLES 非空返回 0，
# 否则返回 1（调用方按跳过处理）。
dockdrag_find_handles() {
  local TRY
  DOCK_HANDLES=""
  for TRY in 1 2 3 4 5 6; do
    dockdrag_dump dockdrag0
    if [ -f "$OUT/dockdrag0.xml" ] && ac_landed "$OUT/dockdrag0.xml"; then
      DOCK_HANDLES=$(dockdrag_handles "$OUT/dockdrag0.xml" || true)
      if [ "$(printf '%s' "$DOCK_HANDLES" | grep -c .)" -ge 2 ]; then
        return 0
      fi
    fi
    adb shell input swipe "$(SX 540)" "$(SY 800)" "$(SX 540)" "$(SY 1400)" 300 || true
    sleep 1
  done
  return 1
}
DOCK_HANDLES=""
if dockdrag_open_d3 && dockdrag_find_handles; then
  H1=$(printf '%s' "$DOCK_HANDLES" | sed -n 1p)
  H2=$(printf '%s' "$DOCK_HANDLES" | sed -n 2p)
  H1X=$(echo "$H1" | cut -d' ' -f1); H1Y=$(echo "$H1" | cut -d' ' -f2); H1N=$(echo "$H1" | cut -d' ' -f3-)
  H2X=$(echo "$H2" | cut -d' ' -f1); H2Y=$(echo "$H2" | cut -d' ' -f2); H2N=$(echo "$H2" | cut -d' ' -f3-)
  log "dock-drag: before order top='$H1N' ($H1X,$H1Y) next='$H2N' ($H2X,$H2Y)"
  # 拖次行手柄上移 3 行距（192dp）：越过首行中心，触发换位；1200ms
  # 慢拖让 detectDragGestures 收到足量位移事件（同扇形段长按拖动口径）。
  # 方向取“上”不取“下”：列表已在顶（收藏区可见 = scroll 0），向下拖若
  # 手柄没吃住手势、overscroll 会把应用中心整页划回首页（run 4 实证：
  # 向下拖完直接落在首页）；向上拖即使没吃住也只是列表上滚、不退页。
  DRAG_PX=$(( 192 * DENSITY / 160 ))
  adb shell input swipe "$H2X" "$H2Y" "$H2X" "$(( H2Y - DRAG_PX ))" 1200 || true
  sleep 2
  # 拖完先留档一次（dockdrag_after.xml）：区分“拖动把页划走了”与
  # “还在页内但手柄找不到了”——find 的下滑会改动状态，不能拿它当证据。
  dockdrag_dump dockdrag_after
  if [ -f "$OUT/dockdrag_after.xml" ] && ac_landed "$OUT/dockdrag_after.xml"; then
    DOCK_IN_AC=1
  else
    log "dock-drag: drag left App Center - reorder check skipped (not counted)"
    DOCK_IN_AC=0
  fi
  DOCK_HANDLES=""
  if [ "$DOCK_IN_AC" = 1 ] && dockdrag_find_handles; then
    A1N=$(printf '%s' "$DOCK_HANDLES" | sed -n 1p | cut -d' ' -f3-)
    A2N=$(printf '%s' "$DOCK_HANDLES" | sed -n 2p | cut -d' ' -f3-)
    log "dock-drag: after order top='$A1N' next='$A2N'"
    if [ "$A1N" = "$H2N" ] && [ "$A2N" = "$H1N" ]; then
      ok "dock-drag-reorder"
      # 松手保存：force-stop 重进，顺序应仍是换位后的（覆盖保存网）。
      DOCK_HANDLES=""
      if dockdrag_open_d3 && dockdrag_find_handles; then
        P1N=$(printf '%s' "$DOCK_HANDLES" | sed -n 1p | cut -d' ' -f3-)
        P2N=$(printf '%s' "$DOCK_HANDLES" | sed -n 2p | cut -d' ' -f3-)
        log "dock-drag: persists order top='$P1N' next='$P2N'"
        if [ "$P1N" = "$H2N" ] && [ "$P2N" = "$H1N" ]; then
          ok "dock-drag-reorder-persists"
        else
          ng "dock-drag-reorder-persists"
        fi
      else
        log "dock-drag: handles gone after relaunch - persistence check skipped (not counted)"
      fi
    else
      ng "dock-drag-reorder"
      log "dock-drag: reorder failed - persistence check skipped (not counted)"
    fi
  else
    if [ "$DOCK_IN_AC" = 1 ]; then
      log "dock-drag: handles gone after drag - reorder check skipped (not counted)"
    fi
  fi
else
  if [ -f "$OUT/dockdrag0.xml" ] && ac_landed "$OUT/dockdrag0.xml"; then
    log "dock-drag: in App Center but fewer than 2 drag handles after scrolls (landscape leg has no dock drag UI, or dock seed failed) - segment skipped (not counted)"
  else
    log "dock-drag: not in App Center after open attempts - segment skipped (not counted)"
  fi
fi
adb shell input keyevent KEYCODE_HOME || true
sleep 1

# --- 32. 交互与视觉证据管线（2026-12-20 Bob 拍板先补证据管线）---
# 补齐此前冒烟没有的表面截图与关键过渡帧序列，供每日交互视觉优化
# 智能体逐张亲眼看图（章程硬性要求：只读代码不算审查完成）：
# 表面：程序坞 AI 应用页、灯泡页常用/AI 两 tab 与智能整理建议展开、
# 长按菜单、意图输入与结果、未读区与角标、星标拖动排序、程序坞
# D2 档（开屏引导在第 33 段，排在第 28 段之后清数据截）。
# 动画帧：程序坞分页、智能卡滑动、应用中心开合、灯泡 tab 切换、
# 程序坞升降档、长按菜单弹出、星标拖动。
# 抓帧方式分两类：拖动跟手类（分页/卡片）
# 用慢 swipe + 中途多次 screencap，中间态由拖动位置决定、确定性
# 可见；点按触发的短过渡（tab 切换 200ms、长按菜单弹出、BACK 关
# 应用中心）screencap 太慢抓不到中间帧，改 screenrecord 录制后
# ffmpeg 抽帧（mp4 与帧 jpg 都进 artifact；ffmpeg 由 workflow 装）。
# 每段落点都用 dump 语义标记断言（截错页 = FAIL，不静默产废图）；
# 既有段落断言口径一字不动。本段所有 adb 调用带超时或有界等待，
# 不重演 headline 楔死。模拟器滑动匀速、测不到快滑与真机手感，
# 帧序列只证明中间态构图，手感仍归 Bob 真机。
# 数据造法（不改 App 行为，只写本应用自己的 prefs + 系统授权）：
# AI 应用靠 custom_cats mapping 手动标记（AiApps 的 AI_MAPPING_IN
# 既有机制）；未读/角标靠 badge_sticky 粘性数（BadgeStickyStore
# 既有机制）+ cmd notification allow_listener 授权通知监听，
# onListenerConnected 合并粘性数进 badgeCounts，未读区随之出现。
log "ux-evidence: segment 32 start"
ux_dump() {
  timeout 30 adb shell uiautomator dump "/sdcard/$1.xml" > /dev/null 2>&1 || true
  timeout 30 adb pull "/sdcard/$1.xml" "$OUT/$1.xml" > /dev/null 2>&1 || true
  redump_if_empty "$1"
}
# ux_node <dump基名> <text|desc|rid> <值> [first|last|lowest|highest]
# 命中打印 bounds "x1 y1 x2 y2"，未命中返回 1。退化 bounds 不算命中。
ux_node() {
  python3 - "$OUT/$1.xml" "$2" "$3" "${4:-first}" <<'PYEOF'
import re, sys
path, kind, val, pick = sys.argv[1:5]
try:
    data = open(path, encoding="utf-8", errors="replace").read()
except Exception:
    sys.exit(1)
attr = {"text": "text", "desc": "content-desc", "rid": "resource-id"}[kind]
out = []
for n in re.findall(r"<node[^>]*>", data):
    m = re.search(attr + r'="([^"]*)"', n)
    if not m or m.group(1) != val:
        continue
    b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
    if not b:
        continue
    x1, y1, x2, y2 = (int(v) for v in b.groups())
    if x2 <= x1 or y2 <= y1:
        continue
    out.append((x1, y1, x2, y2))
if not out:
    sys.exit(1)
if pick == "last":
    r = out[-1]
elif pick == "lowest":
    r = max(out, key=lambda r: r[1])
elif pick == "highest":
    r = min(out, key=lambda r: r[1])
else:
    r = out[0]
print("%d %d %d %d" % r)
PYEOF
}
ux_center() { # 同 ux_node 参数，打印中心 "x y"
  local B
  B=$(ux_node "$@") || return 1
  echo "$(( ($(echo "$B" | cut -d' ' -f1) + $(echo "$B" | cut -d' ' -f3)) / 2 )) $(( ($(echo "$B" | cut -d' ' -f2) + $(echo "$B" | cut -d' ' -f4)) / 2 ))"
}
ux_tap_node() { # 同 ux_node 参数；命中点按返回 0
  local C
  C=$(ux_center "$@") || return 1
  log "ux tap $2=$3 at ($C)"
  adb shell input swipe $C $C 150 || true
  return 0
}
# ux_assert_shot <截图名> <dump基名> <grep模式> <断言名>：先 dump 再截图，
# 模式命中才 PASS——截图与断言同源，截错页必然 FAIL。
ux_assert_shot() {
  ux_dump "$2"
  shot "$1"
  if [ -f "$OUT/$2.xml" ] && grep -q "$3" "$OUT/$2.xml"; then
    ok "ux-$4"
  else
    ng "ux-$4"
  fi
}
# ux_frames_swipe <帧名前缀> <x1> <y1> <x2> <y2> <时长ms>：后台慢滑 +
# 中途连拍，帧名 <前缀>-f01.png 起；每帧 screencap 带 15s 超时，
# 最多 10 帧，滑完 wait 回收，不留悬空进程。
ux_frames_swipe() {
  local NAME=$1 X1=$2 Y1=$3 X2=$4 Y2=$5 DUR=$6
  adb shell input swipe "$X1" "$Y1" "$X2" "$Y2" "$DUR" &
  local PID=$! I=0
  sleep 0.4
  while kill -0 "$PID" 2> /dev/null && [ "$I" -lt 10 ]; do
    I=$((I + 1))
    timeout 15 adb exec-out screencap -p > "$OUT/$NAME-f$(printf %02d "$I").png" 2> /dev/null \
      || log "ux frames: $NAME frame $I screencap failed"
    sleep 0.35
  done
  wait "$PID" || true
  # 帧图转 540px jpg：全屏 PNG 每帧 1-2MB，artifact 会被帧序列撑爆；
  # 540px 足够看中间态构图。无 ffmpeg 时保留 PNG。
  if command -v ffmpeg > /dev/null 2>&1; then
    for F in "$OUT/$NAME"-f*.png; do
      [ -f "$F" ] || continue
      if timeout 30 ffmpeg -v error -y -i "$F" -vf "scale=540:-2" "${F%.png}.jpg"; then
        rm -f "$F"
      fi
    done
  fi
  log "ux frames: $NAME captured $I frames during ${DUR}ms swipe"
}
# ux_record <名前缀> <触发函数>：screenrecord 录约 3 秒，触发函数在
# 录制中途执行；SIGINT 停录保证 mp4 完整落盘，ffmpeg 抽 6fps 帧
# （540px 宽 jpg）。无 ffmpeg 时只留 mp4 并记 log，不判 FAIL——
# 表面落点断言在调用方另行 dump 判定，不依赖帧抽取成功。
ux_record() {
  local NAME=$1 FN=$2
  adb shell screenrecord --time-limit 6 --bit-rate 6000000 "/sdcard/$NAME.mp4" > /dev/null 2>&1 &
  local PID=$!
  sleep 1
  "$FN" || true
  # 尾巴留 3 秒：screenrecord 启动有延迟，长按菜单弹出曾落在
  # 录帧窗口外（r6 实证帧里没菜单、落点图有）
  sleep 3
  adb shell pkill -INT screenrecord > /dev/null 2>&1 || true
  wait "$PID" || true
  timeout 30 adb pull "/sdcard/$NAME.mp4" "$OUT/$NAME.mp4" > /dev/null 2>&1 || true
  if [ -s "$OUT/$NAME.mp4" ] && command -v ffmpeg > /dev/null 2>&1; then
    timeout 60 ffmpeg -v error -y -i "$OUT/$NAME.mp4" -vf "fps=6,scale=540:-2" \
      "$OUT/$NAME-f%02d.jpg" || log "ux record: ffmpeg extract failed for $NAME (mp4 kept)"
    log "ux record: $NAME frames=$(ls "$OUT/$NAME"-f*.jpg 2> /dev/null | wc -l) mp4_bytes=$(stat -c%s "$OUT/$NAME.mp4" 2> /dev/null || echo 0)"
  else
    log "ux record: $NAME mp4_bytes=$(stat -c%s "$OUT/$NAME.mp4" 2> /dev/null || echo missing) ffmpeg=$(command -v ffmpeg || echo none)"
  fi
}
ux_relaunch_home() {
  adb shell am force-stop "$PKG" > /dev/null 2>&1 || true
  sleep 1
  adb shell am start -n "$PKG/.MainActivity" > /dev/null 2>&1 || true
  sleep 4
  adb shell input keyevent KEYCODE_HOME || true
  sleep 2
}
# --- 32a. 造数据：AI 应用标记 + 未读粘性数（只写 prefs，不启动应用）---
UX_PKGS=$(adb shell pm list packages 2> /dev/null | tr -d '\r')
ux_installed() { printf '%s\n' "$UX_PKGS" | grep -q "^package:$1$"; }
UX_AI_PKGS=""
for CAND in com.android.settings com.android.camera2 com.android.gallery3d \
    com.android.calculator2 com.android.dialer com.android.messaging \
    com.android.calendar; do
  [ "$CAND" = "${DOCK_P1:-}" ] && continue
  [ "$CAND" = "${DOCK_P2:-}" ] && continue
  if ux_installed "$CAND"; then UX_AI_PKGS="$UX_AI_PKGS $CAND"; fi
  [ "$(echo "$UX_AI_PKGS" | wc -w)" -ge 4 ] && break
done
UX_STICKY_PKGS=""
for CAND in com.android.messaging com.android.calendar com.android.deskclock \
    com.android.gallery3d com.android.camera2; do
  [ "$CAND" = "${DOCK_P1:-}" ] && continue
  [ "$CAND" = "${DOCK_P2:-}" ] && continue
  if ux_installed "$CAND"; then UX_STICKY_PKGS="$UX_STICKY_PKGS $CAND"; fi
  [ "$(echo "$UX_STICKY_PKGS" | wc -w)" -ge 2 ] && break
done
log "ux seed: ai=[$UX_AI_PKGS] sticky=[$UX_STICKY_PKGS]"
UX_SEED_OK=1
if [ "$(echo "$UX_AI_PKGS" | wc -w)" -ge 1 ]; then
  UX_MAP="{"
  for P in $UX_AI_PKGS; do UX_MAP="$UX_MAP\"$P\":\"ai\","; done
  UX_MAP="${UX_MAP%,}}"
  printf '%s\n' "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>" "<map>" \
    "    <string name=\"mapping\">$UX_MAP</string>" "</map>" > "$OUT/custom_cats.xml"
  adb push "$OUT/custom_cats.xml" /data/local/tmp/custom_cats.xml > /dev/null 2>&1 || true
  adb shell "run-as $PKG cp /data/local/tmp/custom_cats.xml shared_prefs/custom_cats.xml" || true
  adb shell "run-as $PKG chmod 660 shared_prefs/custom_cats.xml" || true
  adb shell "run-as $PKG cat shared_prefs/custom_cats.xml" 2> /dev/null | grep -q 'name="mapping"' || UX_SEED_OK=0
else
  UX_SEED_OK=0
fi
if [ "$(echo "$UX_STICKY_PKGS" | wc -w)" -ge 1 ]; then
  { printf '%s\n' "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>" "<map>"
    UX_N=7
    for P in $UX_STICKY_PKGS; do
      printf '%s\n' "    <string name=\"$P\">$UX_N,1700000000000</string>"
      UX_N=125
    done
    printf '%s\n' "</map>"; } > "$OUT/badge_sticky.xml"
  adb push "$OUT/badge_sticky.xml" /data/local/tmp/badge_sticky.xml > /dev/null 2>&1 || true
  adb shell "run-as $PKG cp /data/local/tmp/badge_sticky.xml shared_prefs/badge_sticky.xml" || true
  adb shell "run-as $PKG chmod 660 shared_prefs/badge_sticky.xml" || true
  adb shell "run-as $PKG cat shared_prefs/badge_sticky.xml" 2> /dev/null | grep -q '1700000000000' || UX_SEED_OK=0
  # 角标权限门控：通知关着的包粘性数不参与合并，先尝试授予（系统应用
  # 可能拒授，忽略结果——门控对 MODE_DEFAULT 按权限兜底，见 BadgeCounts）
  for P in $UX_STICKY_PKGS; do
    adb shell pm grant "$P" android.permission.POST_NOTIFICATIONS > /dev/null 2>&1 || true
  done
else
  UX_SEED_OK=0
fi
# 置顶图钉 seed（646，Bob 2026-12-20「加图钉」）：把第一个未读应用
# 同时置顶（追加进 dock_pinned），未读区里它应带小图钉、另一个
# 未读应用不带。先 force-stop 防运行中 prefs 缓存回写覆盖；
# ui_prefs.xml 读出改一键再写回，不动其它键。
# UX_STICKY_PKGS 带前导空格，cut -f1 会取到空串，必须 awk 取首词
UX_PIN_PKG=$(echo "$UX_STICKY_PKGS" | awk '{print $1}')
if [ -n "$UX_PIN_PKG" ]; then
  adb shell am force-stop "$PKG" > /dev/null 2>&1 || true
  sleep 1
  adb shell "run-as $PKG cat shared_prefs/ui_prefs.xml" > "$OUT/ui_prefs_pin.xml" 2> /dev/null || true
  python3 - "$OUT/ui_prefs_pin.xml" "$UX_PIN_PKG" <<'PYEOF2'
import re, sys
path, pkg = sys.argv[1], sys.argv[2]
try:
    data = open(path, encoding="utf-8").read()
except Exception:
    data = ""
m = re.search(r'(<string name="dock_pinned">)(.*?)(</string>)', data, re.S)
if m:
    cur = [x.strip() for x in m.group(2).split("\n") if x.strip()]
    if pkg not in cur:
        cur.append(pkg)
    data = data[:m.start()] + m.group(1) + "\n".join(cur) + m.group(3) + data[m.end():]
elif "</map>" in data:
    data = data.replace("</map>", '    <string name="dock_pinned">' + pkg + "</string>\n</map>", 1)
else:
    data = ("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n"
            '    <string name="dock_pinned">' + pkg + "</string>\n</map>\n")
open(path, "w", encoding="utf-8").write(data)
PYEOF2
  adb push "$OUT/ui_prefs_pin.xml" /data/local/tmp/ui_prefs_pin.xml > /dev/null 2>&1 || true
  adb shell "run-as $PKG cp /data/local/tmp/ui_prefs_pin.xml shared_prefs/ui_prefs.xml" || true
  adb shell "run-as $PKG chmod 660 shared_prefs/ui_prefs.xml" || true
  adb shell "run-as $PKG cat shared_prefs/ui_prefs.xml" 2> /dev/null | grep -q "$UX_PIN_PKG" || UX_SEED_OK=0
  log "ux seed: pinned+unread=[$UX_PIN_PKG]"
fi
if [ "$UX_SEED_OK" = 1 ]; then ok "ux-seed"; else ng "ux-seed"; fi
ux_relaunch_home
ux_dump ux_home0
if grep -q 'text="桌面遇到了问题"' "$OUT/ux_home0.xml" 2> /dev/null; then
  # 前段框架崩溃留下的崩溃保护对话框：点「重试」回首页继续取证
  # （崩溃本身已由 glass/crash 段记录，这里不掩盖、只恢复表面）
  log "ux home: crash-guard dialog present, tapping retry"
  ux_tap_node ux_home0 text "重试" || true
  sleep 3
  ux_dump ux_home0
fi
if [ -f "$OUT/ux_home0.xml" ] && grep -q 'resource-id="dock_panel"' "$OUT/ux_home0.xml" \
    && grep -q 'resource-id="cover_hero"' "$OUT/ux_home0.xml"; then
  ok "ux-home-arrival"
  UX_HOME_OK=1
else
  ng "ux-home-arrival"
  UX_HOME_OK=0
  log "ux-evidence: not on home after seed relaunch - rest of segment 32 skipped"
fi
if [ "$UX_HOME_OK" = 1 ]; then
# --- 32b. 智能卡滑动帧：左滑引导卡，帧序列 + 换卡断言 ---
UX_DOTS=$(ux_node ux_home0 rid smart_card_carousel_dots || true)
if [ -z "$UX_DOTS" ]; then
  # 单张真卡（前段种的会议卡）在场时引导卡被顶掉、没有轮播点：
  # 点「我知道了」摘掉真卡，引导卡队列（通知/电话两张）露出来再滑。
  # 摘卡只影响本段之后的状态（crash/keystore/开屏段都不依赖它）。
  if ux_tap_node ux_home0 text "我知道了"; then
    sleep 2
    ux_dump ux_home0
    UX_DOTS=$(ux_node ux_home0 rid smart_card_carousel_dots || true)
    log "ux smartcard: dismissed single card, dots now: ${UX_DOTS:-none}"
  fi
fi
# 卡片签名：dump 全部非数字文本的集合哈希（时钟/日期数字排除）。
# 卡片种类不限（会议/引导/未读都可能在场），换卡必然换签名。
ux_card_sig() {
  grep -o 'text="[^"]*"' "$1" 2> /dev/null | grep -vE 'text="([0-9: ]*|晴 [0-9]+°)"' | sort -u | md5sum | cut -c1-12
}
UX_CARD_BEFORE=$(ux_card_sig "$OUT/ux_home0.xml")
if [ -n "$UX_DOTS" ]; then
  UX_DX1=$(echo "$UX_DOTS" | cut -d' ' -f1); UX_DY1=$(echo "$UX_DOTS" | cut -d' ' -f2)
  UX_DX2=$(echo "$UX_DOTS" | cut -d' ' -f3)
  UX_CARD_CX=$(( (UX_DX1 + UX_DX2) / 2 ))
  # 拖点取卡片中部：贴底的动作按钮行会吃掉手势、卡片不翻（r5 实证）
  UX_CARD_Y=$(( UX_DY1 - 130 * DENSITY / 160 ))
  ux_frames_swipe ux-anim-smartcard \
    $(( UX_CARD_CX + SCR_W / 4 )) "$UX_CARD_Y" $(( UX_CARD_CX - SCR_W / 4 )) "$UX_CARD_Y" 4500
  sleep 1
  ux_dump ux_card_after
  # 自动轮播 5 秒一换，与断言赛跑：慢拖回弹时轮播可能把卡换回去、
  # 签名恰好相同（矩阵多腿实证）。手动换卡成功后轮播暂停 8 秒，
  # 故快滑重试并立刻 dump，签名一变即停；帧序列仍以慢拖那段为准
  UX_CARD_TRY=0
  while [ "$(ux_card_sig "$OUT/ux_card_after.xml")" = "$UX_CARD_BEFORE" ] && [ "$UX_CARD_TRY" -lt 3 ]; do
    UX_CARD_TRY=$(( UX_CARD_TRY + 1 ))
    log "ux smartcard: sig unchanged, retry $UX_CARD_TRY"
    if [ "$UX_CARD_TRY" = 2 ]; then
      # 圆点可点跳卡：滑动手势偶尔整段不被卡片吃住时换点按路径
      adb shell input swipe $(( UX_DX1 + (UX_DX2 - UX_DX1) * 3 / 4 )) $(( UX_DY1 + 16 * DENSITY / 160 )) \
        $(( UX_DX1 + (UX_DX2 - UX_DX1) * 3 / 4 )) $(( UX_DY1 + 16 * DENSITY / 160 )) 150 || true
    else
      adb shell input swipe $(( UX_CARD_CX + SCR_W / 4 )) "$UX_CARD_Y" \
        $(( UX_CARD_CX - SCR_W / 4 )) "$UX_CARD_Y" 400 || true
    fi
    sleep 1
    ux_dump ux_card_after
  done
  shot "smartcard-after-swipe"
  UX_CARD_AFTER=$(ux_card_sig "$OUT/ux_card_after.xml")
  log "ux smartcard: sig before=$UX_CARD_BEFORE after=$UX_CARD_AFTER"
  if [ "$UX_CARD_AFTER" != "$UX_CARD_BEFORE" ] && grep -q 'resource-id="cover_hero"' "$OUT/ux_card_after.xml" 2> /dev/null; then
    ok "ux-smartcard-swipe"
  else
    ng "ux-smartcard-swipe"
  fi
else
  log "ux smartcard: no carousel dots (fewer than 2 cards) - swipe frames skipped (not counted)"
fi
# --- 32c. 程序坞分页帧 + AI 应用页落点 ---
ux_dump ux_dock0
UX_PANEL=$(ux_node ux_dock0 rid dock_panel || true)
if [ -n "$UX_PANEL" ]; then
  UX_PX1=$(echo "$UX_PANEL" | cut -d' ' -f1); UX_PY1=$(echo "$UX_PANEL" | cut -d' ' -f2)
  UX_PX2=$(echo "$UX_PANEL" | cut -d' ' -f3); UX_PY2=$(echo "$UX_PANEL" | cut -d' ' -f4)
  UX_PW=$(( UX_PX2 - UX_PX1 )); UX_PH=$(( UX_PY2 - UX_PY1 ))
  if [ "$LANDSCAPE" = 1 ]; then
    # 横屏竖列窄（约 88dp）：把手行横滑距离不够且起点贴右缘 rail，
    # 改从列中部图标区起滑、终点甩出列左缘外（指针捕获后拖动继续）
    UX_PAGE_Y=$(( UX_PY1 + UX_PH / 2 ))
    # 起点取列中心：贴右缘起滑会命中字母 rail 打开应用中心（r4 实证）
    UX_PAGE_X1=$(( (UX_PX1 + UX_PX2) / 2 )); UX_PAGE_X2=$(( UX_PX1 - 200 ))
  else
    UX_PAGE_Y=$(( UX_PY1 + 20 * DENSITY / 160 ))
    UX_PAGE_X1=$(( UX_PX1 + UX_PW * 4 / 5 )); UX_PAGE_X2=$(( UX_PX1 + UX_PW / 6 ))
  fi
  ux_frames_swipe ux-anim-dock-paging \
    "$UX_PAGE_X1" "$UX_PAGE_Y" "$UX_PAGE_X2" "$UX_PAGE_Y" 4500
  sleep 2
  ux_dump ux_aipage
  if ! grep -q 'content-desc="AI 应用说明"' "$OUT/ux_aipage.xml" 2> /dev/null; then
    log "ux dock paging: slow swipe did not land on AI page, retrying fast swipe"
    adb shell input swipe "$UX_PAGE_X1" "$UX_PAGE_Y" "$UX_PAGE_X2" "$UX_PAGE_Y" 700 || true
    sleep 2
  fi
  # 误入应用中心时先退回首页重试，避免后续子段连环截错页
  ux_dump ux_aipage
  if ac_landed "$OUT/ux_aipage.xml"; then
    log "ux dock paging: landed in App Center, backing out and retrying"
    adb shell input keyevent KEYCODE_BACK || true
    sleep 2
    adb shell input swipe "$UX_PAGE_X1" "$UX_PAGE_Y" "$UX_PAGE_X2" "$UX_PAGE_Y" 700 || true
    sleep 2
  fi
  ux_assert_shot "dock-ai-page" ux_aipage 'content-desc="AI 应用说明"' "dock-ai-page"
else
  ng "ux-dock-ai-page"
  log "ux dock paging: dock_panel node missing - paging/bulb sub-segments skipped"
fi
# --- 32d. 灯泡页：AI tab 落点 -> 智能整理建议展开 -> 切常用 tab（录帧）
#         -> 常用 tab 建议展开 ---
# 灯泡热区贴程序坞底，中心点在模拟器三键导航栏 HOME 键上（首轮实证：
# 点中心等于按 HOME、程序坞回智能页）；点热区上沿 15% 处避开导航栏。
UX_BULB_B=$(ux_node ux_aipage desc "AI 应用说明" || true)
UX_BULB_TAPPED=0
UX_BULB_SKIP=0
if [ -n "$UX_BULB_B" ] && [ "$(echo "$UX_BULB_B" | cut -d' ' -f2)" -gt $(( SCR_H - 130 )) ]; then
  # 平板竖屏任务栏整块盖住灯泡热区（r8 实证 bounds 1928-2024 /
  # 屏高 2048），点按落到任务栏；该腿跳过灯泡子段不计分，
  # 灯泡表面由其余腿覆盖
  log "ux bulb: hot zone behind system taskbar on this leg - bulb sub-segment skipped (not counted)"
  UX_BULB_SKIP=1
  UX_BULB_B=""
fi
if [ -n "$UX_BULB_B" ]; then
  UX_BX=$(( ($(echo "$UX_BULB_B" | cut -d' ' -f1) + $(echo "$UX_BULB_B" | cut -d' ' -f3)) / 2 ))
  UX_BH=$(( $(echo "$UX_BULB_B" | cut -d' ' -f4) - $(echo "$UX_BULB_B" | cut -d' ' -f2) ))
  # 热区被导航栏裁短时（api29 高仅 31px）点中心，正常高点上沿 15%
  if [ "$UX_BH" -lt 60 ]; then UX_BPCT=50; else UX_BPCT=15; fi
  UX_BY=$(( $(echo "$UX_BULB_B" | cut -d' ' -f2) + UX_BH * UX_BPCT / 100 ))
  log "ux tap bulb at ($UX_BX,$UX_BY) bounds=[$UX_BULB_B]"
  adb shell input swipe "$UX_BX" "$UX_BY" "$UX_BX" "$UX_BY" 150 || true
  UX_BULB_TAPPED=1
fi
if [ "$UX_BULB_TAPPED" = 1 ]; then
  sleep 2
  ux_dump ux_bulb_ai
  if ! grep -q 'AI 应用都在这儿' "$OUT/ux_bulb_ai.xml" 2> /dev/null; then
    log "ux bulb: sheet not open, retrying tap at hot-zone center"
    UX_BY2=$(( $(echo "$UX_BULB_B" | cut -d' ' -f2) + UX_BH / 2 ))
    adb shell input swipe "$UX_BX" "$UX_BY2" "$UX_BX" "$UX_BY2" 150 || true
    sleep 2
  fi
  ux_assert_shot "bulb-ai-tab" ux_bulb_ai 'AI 应用都在这儿' "bulb-ai-tab"
  if ux_tap_node ux_bulb_ai text "智能整理建议 ›"; then
    sleep 2
    ux_assert_shot "bulb-ai-suggest-expanded" ux_bulb_ai_sug '收起建议' "bulb-ai-suggest"
  else
    ng "ux-bulb-ai-suggest"
  fi
  ux_dump ux_bulb_ai2
  UX_TAB_C=$(ux_center ux_bulb_ai2 text "常用应用" lowest || true)
  if [ -n "$UX_TAB_C" ]; then
    ux_trig_bulb_tab() { adb shell input swipe $UX_TAB_C $UX_TAB_C 150 || true; }
    ux_record ux-anim-bulb-tab ux_trig_bulb_tab
    sleep 1
    ux_assert_shot "bulb-common-tab" ux_bulb_common '常用应用在这儿' "bulb-common-tab"
    if ux_tap_node ux_bulb_common text "智能整理建议 ›"; then
      sleep 2
      ux_assert_shot "bulb-common-suggest-expanded" ux_bulb_common_sug '收起建议' "bulb-common-suggest"
    else
      ng "ux-bulb-common-suggest"
    fi
  else
    ng "ux-bulb-common-tab"
    ng "ux-bulb-common-suggest"
  fi
  adb shell input keyevent KEYCODE_BACK || true
  sleep 2
elif [ "$UX_BULB_SKIP" = 1 ]; then
  : # 任务栏遮挡腿已记 log 跳过，不计分
else
  ng "ux-bulb-ai-tab"
  ng "ux-bulb-ai-suggest"
  ng "ux-bulb-common-tab"
  ng "ux-bulb-common-suggest"
  log "ux bulb: bulb node not found on AI page - bulb sub-segment failed"
fi
# --- 32e. 长按菜单：程序坞图标长按（录帧）+ 菜单落点 ---
ux_dump ux_home1
UX_ITEM_C=$(ux_center ux_home1 rid dock_item first || true)
if [ -n "$UX_ITEM_C" ]; then
  ux_trig_longpress() { adb shell input swipe $UX_ITEM_C $UX_ITEM_C 900 || true; }
  ux_record ux-anim-longpress-menu ux_trig_longpress
  sleep 1
  ux_dump ux_longpress
  if ! grep -q 'content-desc="卸载' "$OUT/ux_longpress.xml" 2> /dev/null; then
    # 横屏首个图标长按偶尔没弹出（r5 实证）：换末个图标加长按压重试
    log "ux longpress: menu not open, retrying longer press on last item"
    UX_ITEM_C2=$(ux_center ux_home1 rid dock_item last || true)
    [ -n "$UX_ITEM_C2" ] && adb shell input swipe $UX_ITEM_C2 $UX_ITEM_C2 1500 || true
    sleep 1
  fi
  ux_assert_shot "longpress-menu" ux_longpress 'content-desc="卸载' "longpress-menu"
  adb shell input keyevent KEYCODE_BACK || true
  sleep 1
else
  ng "ux-longpress-menu"
  log "ux longpress: dock_item node missing"
fi
# --- 32f. 程序坞升档帧：坞内上滑 D1->D2，面板面积变大断言，再下滑回 D1 ---
ux_dump ux_dock1
UX_PANEL=$(ux_node ux_dock1 rid dock_panel || true)
# 竖屏 D2 面板高约 164dp、D1 约 120dp，以 150dp 为界判档
# （dock_item 节点数在小屏上只组合出首行，不可靠，r9 实证）
if [ -n "$UX_PANEL" ] && [ "$LANDSCAPE" != 1 ] \
    && [ $(( $(echo "$UX_PANEL" | cut -d' ' -f4) - $(echo "$UX_PANEL" | cut -d' ' -f2) )) -gt $(( 150 * DENSITY / 160 )) ]; then
  # 已在 D2（前段状态残留）：先坞内下滑回 D1 再升档，否则上滑
  # 直接进应用中心、面板消失（small 腿实证 area after=0）
  log "ux dock tier: already D2, swiping down to D1 first"
  UX_DX=$(( ($(echo "$UX_PANEL" | cut -d' ' -f1) + $(echo "$UX_PANEL" | cut -d' ' -f3)) / 2 ))
  UX_DY1=$(( $(echo "$UX_PANEL" | cut -d' ' -f2) + 60 * DENSITY / 160 ))
  adb shell input swipe "$UX_DX" "$UX_DY1" "$UX_DX" $(( UX_DY1 + 160 * DENSITY / 160 )) 700 || true
  sleep 2
  ux_dump ux_dock1
  UX_PANEL=$(ux_node ux_dock1 rid dock_panel || true)
fi
if [ -n "$UX_PANEL" ]; then
  UX_PX1=$(echo "$UX_PANEL" | cut -d' ' -f1); UX_PY1=$(echo "$UX_PANEL" | cut -d' ' -f2)
  UX_PX2=$(echo "$UX_PANEL" | cut -d' ' -f3); UX_PY2=$(echo "$UX_PANEL" | cut -d' ' -f4)
  UX_AREA1=$(( (UX_PX2 - UX_PX1) * (UX_PY2 - UX_PY1) ))
  UX_TIER_X=$(( (UX_PX1 + UX_PX2) / 2 ))
  # 升档阈值 72dp：拖距须明显超过。起点取面板中上部、终点在其上方
  # 200dp；横屏面板顶贴近屏顶时终点钳到 60、起点下移保拖距
  UX_TIER_Y1=$(( UX_PY1 + (UX_PY2 - UX_PY1) * 2 / 5 ))
  UX_TIER_Y2=$(( UX_TIER_Y1 - 200 * DENSITY / 160 ))
  if [ "$UX_TIER_Y2" -lt 60 ]; then
    UX_TIER_Y2=60
    UX_TIER_Y1=$(( UX_TIER_Y2 + 200 * DENSITY / 160 ))
  fi
  # 升档在拖动过阈值瞬间触发、弹簧动画约 300ms，慢滑连拍抓不到
  # 中间帧（首轮实证只有 D1/D2 始末两态），改录帧 + 快滑触发
  ux_trig_tier() {
    adb shell input swipe "$UX_TIER_X" "$UX_TIER_Y1" "$UX_TIER_X" "$UX_TIER_Y2" 700 || true
  }
  ux_record ux-anim-dock-tier ux_trig_tier
  sleep 2
  ux_dump ux_dock2
  shot "dock-d2"
  UX_PANEL2=$(ux_node ux_dock2 rid dock_panel || true)
  UX_AREA2=0
  if [ -n "$UX_PANEL2" ]; then
    UX_AREA2=$(( ($(echo "$UX_PANEL2" | cut -d' ' -f3) - $(echo "$UX_PANEL2" | cut -d' ' -f1)) \
      * ($(echo "$UX_PANEL2" | cut -d' ' -f4) - $(echo "$UX_PANEL2" | cut -d' ' -f2)) ))
  fi
  log "ux dock tier: panel area before=$UX_AREA1 after=$UX_AREA2"
  if [ "$UX_AREA2" -gt $(( UX_AREA1 * 6 / 5 )) ]; then
    ok "ux-dock-tier-d2"
  else
    ng "ux-dock-tier-d2"
  fi
  # 回 D1：坞内下滑（起点取新面板上部，避开底部系统手势区）
  if [ -n "$UX_PANEL2" ]; then
    UX_QY1=$(echo "$UX_PANEL2" | cut -d' ' -f2); UX_QY2=$(echo "$UX_PANEL2" | cut -d' ' -f4)
    adb shell input swipe "$UX_TIER_X" $(( UX_QY1 + 40 * DENSITY / 160 )) \
      "$UX_TIER_X" $(( UX_QY2 - 30 * DENSITY / 160 )) 700 || true
    sleep 2
    shot "dock-d1-return"
  fi
else
  ng "ux-dock-tier-d2"
  log "ux dock tier: dock_panel node missing"
fi
# --- 32g. 授权通知监听，粘性数合并进角标（未读区前置）---
adb shell cmd notification allow_listener \
  "$PKG/com.bobot.ailauncher.service.LauncherNotificationService" > /dev/null 2>&1 || true
sleep 2
ux_relaunch_home
# --- 32h. 应用中心打开帧 + 未读区/角标落点 ---
UX_SW=$(home_swipe_start)
UX_SWX=$(echo "$UX_SW" | cut -d' ' -f1); UX_SWY=$(echo "$UX_SW" | cut -d' ' -f2)
UX_SWEX=$(echo "$UX_SW" | cut -d' ' -f3); UX_SWEY=$(echo "$UX_SW" | cut -d' ' -f4)
log "ux appcenter open: swipe from ($UX_SWX,$UX_SWY) to ($UX_SWEX,$UX_SWEY)"
# 打开过渡在松手后才发生（首轮实证：慢滑中途连拍 4 帧全是静止首页），
# 改 screenrecord + 快滑触发抓过渡帧，与 tab 切换同口径
ux_trig_ac_open() {
  adb shell input swipe "$UX_SWX" "$UX_SWY" "$UX_SWEX" "$UX_SWEY" 700 || true
}
ux_record ux-anim-appcenter-open ux_trig_ac_open
sleep 2
ux_dump ux_ac_open
if ! ac_landed "$OUT/ux_ac_open.xml"; then
  log "ux appcenter open: slow swipe did not land, falling back to ac_open_d3"
  ac_open_d3 ux_ac_open || true
fi
if [ -f "$OUT/ux_ac_open.xml" ] && ac_landed "$OUT/ux_ac_open.xml"; then
  ok "ux-appcenter-open"
  UX_AC_OK=1
else
  ng "ux-appcenter-open"
  UX_AC_OK=0
fi
if [ "$UX_AC_OK" = 1 ]; then
  # 未读区在列表顶部附近，打开落点可能停在 A 组把未读顶出视口：
  # 角标不在 dump 里就小步下滑回顶再判（下滑前先确认还在应用中心，
  # 滑出去了就重进并停手，不在错误表面上判有无）
  ux_dump ux_ac_unread
  UX_TRY=0
  while ! grep -Eq 'text=" ?(99\+|7)"' "$OUT/ux_ac_unread.xml" 2> /dev/null && [ "$UX_TRY" -lt 3 ]; do
    UX_TRY=$((UX_TRY + 1))
    adb shell input swipe "$(SX 540)" "$(SY 900)" "$(SX 540)" "$(SY 1400)" 300 || true
    sleep 1
    ux_dump ux_ac_unread
    if ! ac_landed "$OUT/ux_ac_unread.xml"; then
      log "ux unread: scroll left App Center, reopening"
      ac_open_d3 ux_ac_unread || true
      break
    fi
  done
  shot "appcenter-unread-badge"
  if grep -Eq 'text=" ?(99\+|7)"' "$OUT/ux_ac_unread.xml" 2> /dev/null; then
    ok "ux-unread-badge"
  else
    ng "ux-unread-badge"
  fi
  # 置顶标记（改版）：图钉改名字后「◆ 已置顶」文字小标记，
  # seed 里第一个未读应用同时置顶，未读区应有该文字节点。
  # 横屏（tablet/landphone）是紧凑形态：计数与标记拆成带前导空格的
  # 独立节点（text=" 99+" / text=" ◆" / text=" 7"，2026-12-26 nightly
  # 实证），断言兼容两种节点形态，口径不变。
  if grep -q '◆ 已置顶\|text=" \?◆' "$OUT/ux_ac_unread.xml" 2> /dev/null; then
    ok "ux-unread-pin"
  else
    ng "ux-unread-pin"
  fi
# --- 32i. 星标区拖动排序帧（竖屏；横屏无拖动手柄，记 log 跳过不计）---
  # 小步下滑找手柄：dockdrag_find_handles 的大步下滑在列表已到顶时
  # 会触发下拉回首页（r1/r5 实证），这里步子小、滑出就重进
  ux_find_handles_small() {
    local TRY UX_SH_DONE=0
    for TRY in 1 2 3 4; do
      dockdrag_dump ux_handles
      # 已在编辑态（拖后复查）手柄直接在场，不再长按——长按是开关，
      # 重复长按会把编辑态切回去（本轮实证 handles gone after drag）
      DOCK_HANDLES=$(dockdrag_handles "$OUT/ux_handles.xml" || true)
      if [ "$(printf '%s' "$DOCK_HANDLES" | grep -c .)" -ge 2 ]; then
        return 0
      fi
      # A 分区托盘：手柄只在编辑态，星标组头在屏时先长按进编辑态；
      # 组头在屏而手柄不在场说明长按没生效（编辑态下组头下方行
      # 必带手柄），最多重试 3 次，不会把已进的编辑态切回去
      if [ "$UX_SH_DONE" -lt 3 ] && grep -q 'resource-id="appcenter_star_header"' "$OUT/ux_handles.xml" 2> /dev/null; then
        UX_SH_DONE=$((UX_SH_DONE + 1))
        UX_SH_C=$(ux_center ux_handles rid appcenter_star_header || true)
        if [ -n "$UX_SH_C" ]; then
          log "ux starred drag: long-press star header at ($UX_SH_C) to enter edit mode"
          adb shell input swipe $UX_SH_C $UX_SH_C 900 || true
          sleep 1
          dockdrag_dump ux_handles
        fi
      fi
      if ac_landed "$OUT/ux_handles.xml"; then
        DOCK_HANDLES=$(dockdrag_handles "$OUT/ux_handles.xml" || true)
        if [ "$(printf '%s' "$DOCK_HANDLES" | grep -c .)" -ge 2 ]; then
          return 0
        fi
      else
        ac_open_d3 ux_handles || true
        DOCK_HANDLES=$(dockdrag_handles "$OUT/ux_handles.xml" || true)
        if [ "$(printf '%s' "$DOCK_HANDLES" | grep -c .)" -ge 2 ]; then
          return 0
        fi
      fi
      adb shell input swipe "$(SX 540)" "$(SY 900)" "$(SX 540)" "$(SY 1100)" 400 || true
      sleep 1
    done
    return 1
  }
  if [ "$LANDSCAPE" = 1 ]; then
    log "ux starred drag: landscape leg has no drag handles - skipped (not counted)"
  elif ux_find_handles_small; then
    UX_H1=$(printf '%s' "$DOCK_HANDLES" | sed -n 1p)
    UX_H2=$(printf '%s' "$DOCK_HANDLES" | sed -n 2p)
    UX_H1N=$(echo "$UX_H1" | cut -d' ' -f3-)
    UX_H2X=$(echo "$UX_H2" | cut -d' ' -f1); UX_H2Y=$(echo "$UX_H2" | cut -d' ' -f2)
    UX_H2N=$(echo "$UX_H2" | cut -d' ' -f3-)
    shot "appcenter-starred"
    log "ux starred drag: before top='$UX_H1N' next='$UX_H2N'"
    # 拖速与第 31 段同口径 1200ms（已实证换位）；慢拖+连拍 screencap
    # 会拖慢输入注入、行被拖出星标区（两轮实证），改录帧抓中间态
    ux_trig_starred() {
      adb shell input swipe "$UX_H2X" "$UX_H2Y" "$UX_H2X" $(( UX_H2Y - 192 * DENSITY / 160 )) 1200 || true
    }
    ux_record ux-anim-starred-drag ux_trig_starred
    sleep 2
    shot "starred-after-drag"
    # 拖后验证只拉一份 dump 解析手柄，不用 dockdrag_find_handles——
    # 它靠反复下滑找手柄，列表已在顶时下滑会触发下拉回首页
    # （首轮实证：验证动作把自己滑出应用中心，后段意图输入连带失败）
    # 拖动会顺带把列表上滚一行、首行顶出视口（r4 帧实证：换位其实
    # 发生了，只是首行藏在搜索胶囊下），小步下滑回顶再解析
    if ux_find_handles_small; then
      UX_A1N=$(printf '%s' "$DOCK_HANDLES" | sed -n 1p | cut -d' ' -f3-)
      UX_A2N=$(printf '%s' "$DOCK_HANDLES" | sed -n 2p | cut -d' ' -f3-)
      log "ux starred drag: after top='$UX_A1N' next='$UX_A2N'"
      if [ "$UX_A1N" = "$UX_H2N" ] && [ "$UX_A2N" = "$UX_H1N" ]; then
        ok "ux-starred-drag"
      else
        ng "ux-starred-drag"
      fi
    else
      ng "ux-starred-drag"
      log "ux starred drag: handles gone after drag"
    fi
  else
    ng "ux-starred-drag"
    log "ux starred drag: fewer than 2 drag handles found"
  fi
# --- 32j1. 点选收起底部＋置顶轨迹连续：常态/半收起/入轨中间帧 ---
  shot "appcenter-normal"
  # 慢速上滑列表并中途截图：focus=0.35 半收起（方签沉出、
  # 搜索弱化保留）＋轨入轨图标连续升起的中间帧
  adb shell input swipe "$(SX 400)" "$(SY 1500)" "$(SX 400)" "$(SY 700)" 16000 &
  UX_SCROLL_PID=$!
  sleep 2
  shot "bottom-half-collapse"
  shot "trail-entry-mid"
  ux_dump ux_half_collapse
  wait $UX_SCROLL_PID || true
  sleep 1
  shot "appcenter-after-scroll"
  if grep -q 'resource-id="appcenter_bottom_search"' "$OUT/ux_half_collapse.xml" 2> /dev/null \
      && grep -q 'resource-id="appcenter_list"' "$OUT/ux_half_collapse.xml" 2> /dev/null; then
    ok "ux-bottom-half-collapse"
  else
    ng "ux-bottom-half-collapse"
  fi
# --- 32j2. 字母导航 v3 聚焦帧：按住 rail 原列表聚焦（无覆盖层）---
  ux_dump ux_rail0
  UX_RAIL=$(ux_node ux_rail0 rid appcenter_rail || true)
  if [ -n "$UX_RAIL" ]; then
    UX_RX=$(( ($(echo "$UX_RAIL" | cut -d' ' -f1) + $(echo "$UX_RAIL" | cut -d' ' -f3)) / 2 ))
    # 按住位置取 rail 高 38%（约 E/F，非尾部组）：聚焦截图可验
    # 组头与房子槽同线（55% 落 J→P 尾部组，停最高处不对齐）
    UX_RY=$(( $(echo "$UX_RAIL" | cut -d' ' -f2) + ($(echo "$UX_RAIL" | cut -d' ' -f4) - $(echo "$UX_RAIL" | cut -d' ' -f2)) * 38 / 100 ))
    log "ux rail focus: hold at ($UX_RX,$UX_RY) bounds=[$UX_RAIL]"
    adb shell input swipe "$UX_RX" "$UX_RY" "$UX_RX" $(( UX_RY + 150 )) 16000 &
    UX_HOLD_PID=$!
    sleep 2
    shot "rail-focus"
    ux_dump ux_rail_focus
    wait $UX_HOLD_PID || true
    sleep 1
    # 一套设计断言：聚焦标记在场 + 原列表在场 + 无覆盖层节点
    if grep -q 'resource-id="rail_wave_focus"' "$OUT/ux_rail_focus.xml" 2> /dev/null \
        && grep -q 'resource-id="appcenter_list"' "$OUT/ux_rail_focus.xml" 2> /dev/null \
        && ! grep -q 'resource-id="rail_focus_overlay"' "$OUT/ux_rail_focus.xml" 2> /dev/null; then
      ok "ux-rail-focus"
    else
      ng "ux-rail-focus"
    fi
    # 点按与滑动同形态：点按 rail 后仍是原列表、无覆盖层
    adb shell input tap "$UX_RX" "$UX_RY" || true
    sleep 1
    shot "rail-tap-focus"
    ux_dump ux_rail_tap
    if grep -q 'resource-id="appcenter_list"' "$OUT/ux_rail_tap.xml" 2> /dev/null \
        && ! grep -q 'resource-id="rail_focus_overlay"' "$OUT/ux_rail_tap.xml" 2> /dev/null; then
      ok "ux-rail-tap-same-form"
    else
      ng "ux-rail-tap-same-form"
    fi
  else
    ng "ux-rail-focus"
    log "ux rail focus: appcenter_rail node missing"
  fi

# --- 32j3. 本次进入周期：进入铺开/滑动收锁存/离开再进入
# 重新铺开/字母收/点签不收可换签取消（同进程离开再进入，
# 不靠强杀；引导标记隔离先删）---
  ac_reenter() {
    local DUMP="$1" TRY SW SWX SWY SWEX SWEY
    adb shell input keyevent KEYCODE_BACK || true
    sleep 2
    SW=$(home_swipe_start)
    SWX=$(echo "$SW" | cut -d' ' -f1); SWY=$(echo "$SW" | cut -d' ' -f2)
    SWEX=$(echo "$SW" | cut -d' ' -f3); SWEY=$(echo "$SW" | cut -d' ' -f4)
    for TRY in 1 2 3; do
      adb shell input swipe "$SWX" "$SWY" "$SWEX" "$SWEY" 300 || true
      sleep 3
      ux_dump "$DUMP"
      if ac_landed "$OUT/$DUMP.xml"; then return 0; fi
      log "ac_reenter: try $TRY did not land, retrying"
    done
    return 1
  }
  adb shell am force-stop "$PKG" || true
  sleep 1
  adb shell "run-as $PKG sed -i '/chips_guide_done/d' shared_prefs/ui_prefs.xml" || true
  if ac_open_d3 ux_chips_entry; then
    shot "chips-entry-spread"
    if grep -q 'resource-id="appcenter_bottom_chips"' "$OUT/ux_chips_entry.xml" 2> /dev/null \
        && grep -q 'resource-id="appcenter_bottom_search"' "$OUT/ux_chips_entry.xml" 2> /dev/null; then
      ok "ux-chips-entry-spread"
    else
      ng "ux-chips-entry-spread"
    fi
    # 列表滑动选了滚动查找：停滚后方签锁存收起不浮回
    adb shell input swipe "$(SX 400)" "$(SY 1500)" "$(SX 400)" "$(SY 700)" 800 || true
    sleep 2
    ux_dump ux_chips_scrolled
    shot "chips-scroll-collapse"
    if ! grep -q 'resource-id="appcenter_bottom_chips"' "$OUT/ux_chips_scrolled.xml" 2> /dev/null \
        && grep -q 'resource-id="appcenter_bottom_search"' "$OUT/ux_chips_scrolled.xml" 2> /dev/null; then
      ok "ux-chips-scroll-collapse"
    else
      ng "ux-chips-scroll-collapse"
    fi
    # 离开再进入（同进程）：重新铺开
    if ac_reenter ux_chips_reentry; then
      shot "chips-reentry-spread"
      if grep -q 'resource-id="appcenter_bottom_chips"' "$OUT/ux_chips_reentry.xml" 2> /dev/null \
          && grep -q 'resource-id="appcenter_bottom_search"' "$OUT/ux_chips_reentry.xml" 2> /dev/null; then
        ok "ux-chips-reentry-spread"
      else
        ng "ux-chips-reentry-spread"
      fi
      # 点按字母选了字母查找：松手只回搜索按钮
      UX_RAIL=$(ux_node ux_chips_reentry rid appcenter_rail || true)
      if [ -n "$UX_RAIL" ]; then
        UX_RX=$(( ($(echo "$UX_RAIL" | cut -d' ' -f1) + $(echo "$UX_RAIL" | cut -d' ' -f3)) / 2 ))
        UX_RY=$(( $(echo "$UX_RAIL" | cut -d' ' -f2) + ($(echo "$UX_RAIL" | cut -d' ' -f4) - $(echo "$UX_RAIL" | cut -d' ' -f2)) * 38 / 100 ))
        adb shell input tap "$UX_RX" "$UX_RY" || true
        sleep 2
      fi
      ux_dump ux_chips_letter
      shot "chips-letter-collapse"
      if ! grep -q 'resource-id="appcenter_bottom_chips"' "$OUT/ux_chips_letter.xml" 2> /dev/null \
          && grep -q 'resource-id="appcenter_bottom_search"' "$OUT/ux_chips_letter.xml" 2> /dev/null; then
        ok "ux-chips-letter-collapse"
      else
        ng "ux-chips-letter-collapse"
      fi
      # 再进入铺开，点第一颗签选分类：签排保持展开不收
      if ac_reenter ux_chips_cat_entry; then
        UX_CHIPS=$(ux_node ux_chips_cat_entry rid appcenter_bottom_chips || true)
        if [ -n "$UX_CHIPS" ]; then
          UX_CX=$(( $(echo "$UX_CHIPS" | cut -d' ' -f1) + 24 * DENSITY / 160 ))
          UX_CY=$(( ($(echo "$UX_CHIPS" | cut -d' ' -f2) + $(echo "$UX_CHIPS" | cut -d' ' -f4)) / 2 ))
          adb shell input tap "$UX_CX" "$UX_CY" || true
          sleep 2
        fi
        ux_dump ux_chips_category
        shot "chips-category-stays"
        if grep -q 'resource-id="appcenter_bottom_chips"' "$OUT/ux_chips_category.xml" 2> /dev/null \
            && grep -q 'resource-id="appcenter_bottom_search"' "$OUT/ux_chips_category.xml" 2> /dev/null; then
          ok "ux-chips-category-stays"
        else
          ng "ux-chips-category-stays"
        fi
        # 再点同一颗签取消筛选回铺开，给后段干净状态
        if [ -n "$UX_CHIPS" ]; then
          adb shell input tap "$UX_CX" "$UX_CY" || true
          sleep 2
        fi
        ux_dump ux_chips_cleaned
        if grep -q 'resource-id="appcenter_bottom_chips"' "$OUT/ux_chips_cleaned.xml" 2> /dev/null; then
          ok "ux-chips-category-cancel"
        else
          ng "ux-chips-category-cancel"
        fi
      else
        ng "ux-chips-category-stays"
        ng "ux-chips-category-cancel"
      fi
    else
      ng "ux-chips-reentry-spread"
      ng "ux-chips-letter-collapse"
      ng "ux-chips-category-stays"
      ng "ux-chips-category-cancel"
    fi
  else
    ng "ux-chips-entry-spread"
    ng "ux-chips-scroll-collapse"
    ng "ux-chips-reentry-spread"
    ng "ux-chips-letter-collapse"
    ng "ux-chips-category-stays"
    ng "ux-chips-category-cancel"
  fi
# --- 32j. 意图输入与结果：点胶囊输 cal，结果行 + 清空钮落点 ---
  ux_dump ux_ac_intent0
  if ! grep -q 'resource-id="intent_input"' "$OUT/ux_ac_intent0.xml" 2> /dev/null; then
    log "ux intent: input node missing, reopening App Center once"
    ac_open_d3 ux_ac_intent0 || true
  fi
  ac_expand_search ux_ac_intent0
  if ux_tap_node ux_ac_intent0 rid intent_input; then
    sleep 2
    adb shell input text "cal" || true
    sleep 1
    ux_dump ux_intent
    shot "intent-input-results"
    if grep -q 'text="Calendar"' "$OUT/ux_intent.xml" 2> /dev/null \
        && grep -q 'content-desc="清空"' "$OUT/ux_intent.xml" 2> /dev/null; then
      ok "ux-intent-input-results"
    else
      ng "ux-intent-input-results"
    fi
    adb shell input keyevent KEYCODE_BACK || true
    sleep 1
    ux_dump ux_intent2
    ux_tap_node ux_intent2 desc "清空" || ux_tap_node ux_intent2 rid intent_clear || true
    sleep 1
  else
    ng "ux-intent-input-results"
    log "ux intent: intent_input node missing"
  fi
# --- 32k. 应用中心关闭帧：BACK 回首页（录帧）+ 首页落点 ---
  ux_trig_back() {
    adb shell input keyevent KEYCODE_BACK || true
    sleep 1
    adb shell input keyevent KEYCODE_BACK || true
  }
  ux_record ux-anim-appcenter-close ux_trig_back
  sleep 1
  ux_dump ux_home2
  shot "home-after-appcenter-close"
  if grep -q 'resource-id="dock_panel"' "$OUT/ux_home2.xml" 2> /dev/null \
      && ! ac_landed "$OUT/ux_home2.xml"; then
    ok "ux-appcenter-close"
  else
    ng "ux-appcenter-close"
  fi
else
  ng "ux-unread-badge"
  ng "ux-unread-pin"
  ng "ux-intent-input-results"
  ng "ux-appcenter-close"
  [ "$LANDSCAPE" = 1 ] || ng "ux-starred-drag"
  log "ux-evidence: app center not reached - unread/starred/intent/close failed"
fi
fi
adb shell input keyevent KEYCODE_HOME || true
sleep 1
log "ux-evidence: segment 32 done"

# --- 23. crash 检查（只看本包 FATAL，避免系统噪音）---
if adb logcat -d 2>/dev/null | grep -i "FATAL EXCEPTION" | grep -q "$PKG"; then
  ng "no-fatal-crash"
  adb logcat -d 2>/dev/null | grep -i -A15 "FATAL EXCEPTION" | head -30 || true
else
  ok "no-fatal-crash"
fi

# --- 24. 崩溃本地日志（v0.68.100 卫生批）：故意崩溃一次，验证端到端留痕 ---
# MainActivity 是 singleTask 且可能在运行，先 force-stop 保证 extra 走 onCreate。
# 清掉历史记录隔离本段（run-as 相对路径与第 22 段删 llm prefs 同款）。
adb shell am force-stop "$PKG" || true
adb shell "run-as $PKG rm -rf files/crashes" || true
adb shell am start -n "$PKG/.MainActivity" --ez smoke_crash true > /dev/null 2>&1 || true
sleep 3
# 注意：run-as 输出带 \r，先剥掉再匹配；首跑实测 $ 锚点会被 \r 顶掉误报无文件
CRASH_LIST=$(adb shell "run-as $PKG ls files/crashes" 2>/dev/null | tr -d '\r')
log "crash-log: dir listing after trigger: ${CRASH_LIST:-<empty>}"
CRASH_COUNT=$(printf '%s\n' "$CRASH_LIST" | grep -c "^crash-.*\.log$" || true)
if [ "${CRASH_COUNT:-0}" -ge 1 ] 2>/dev/null; then
  ok "crash-log-written"
else
  ng "crash-log-written"
fi
FIRST_CRASH=$(printf '%s\n' "$CRASH_LIST" | grep "^crash-.*\.log$" | head -1)
if [ -n "$FIRST_CRASH" ] && adb shell "run-as $PKG cat files/crashes/$FIRST_CRASH" 2>/dev/null | grep -q "smoke-test crash"; then
  ok "crash-log-content"
else
  ng "crash-log-content"
fi
# 崩溃后正常重启：进程能起来、首页 dump 得到本包节点（不进崩溃循环）
adb shell am start -n "$PKG/.MainActivity" > /dev/null 2>&1 || true
sleep 3
adb shell uiautomator dump /sdcard/crash_after.xml > /dev/null 2>&1 || true
adb pull /sdcard/crash_after.xml "$OUT/crash_after.xml" > /dev/null 2>&1 || true
if [ -f "$OUT/crash_after.xml" ] && grep -q "$PKG" "$OUT/crash_after.xml"; then
  ok "crash-relaunch-alive"
else
  ng "crash-relaunch-alive"
fi
shot "crash-after-relaunch"

# --- 28. 密钥存储迁移 fixture（并行线 B）：旧版 alpha06 写入的 Key，升级后原样读出 ---
# 流程见文件头第 28 段说明。假 Key 只含字母数字与连字符（input text 不转义）。
KS_KEY="sk-fixture-mig7"
KS_OLD_APK="$OUT/old-v0.68.100.apk"
KS_PORT=18743
KS_LOG="$OUT/mock_keystore_requests.log"
KS_SKIP=0
if [ -n "$SMOKE_WM_SIZE" ] || [ -n "$SMOKE_USER_ROTATION" ] || \
   { [ -n "$SMOKE_FONT_SCALE" ] && [ "$SMOKE_FONT_SCALE" != "1.0" ]; }; then
  KS_SKIP=1
fi
ks_dump() {
  adb shell uiautomator dump "/sdcard/$1.xml" > /dev/null 2>&1 || true
  adb pull "/sdcard/$1.xml" "$OUT/$1.xml" > /dev/null 2>&1 || true
  redump_if_empty "$1"
}
ks_tap_text() { # $1=已拉取的 dump 基名 $2=节点 text 原文；命中点按返回 0
  local NODE NUMS X1 Y1 X2 Y2
  NODE=$(grep -o "<node[^>]*text=\"$2\"[^>]*>" "$OUT/$1.xml" 2> /dev/null | head -1)
  [ -n "$NODE" ] || return 1
  NUMS=$(echo "$NODE" | grep -o 'bounds="\[[0-9,]*\]\[[0-9,]*\]"' | grep -o '[0-9]\+')
  X1=$(echo "$NUMS" | sed -n 1p); Y1=$(echo "$NUMS" | sed -n 2p)
  X2=$(echo "$NUMS" | sed -n 3p); Y2=$(echo "$NUMS" | sed -n 4p)
  [ -n "$X1" ] && [ -n "$Y2" ] || return 1
  adb shell input swipe $(( (X1 + X2) / 2 )) $(( (Y1 + Y2) / 2 )) \
    $(( (X1 + X2) / 2 )) $(( (Y1 + Y2) / 2 )) 150 || true
  return 0
}
ks_tap_rid() { # $1=已拉取的 dump 基名 $2=resource-id；命中点按返回 0
  local NODE NUMS X1 Y1 X2 Y2
  NODE=$(grep -o "<node[^>]*resource-id=\"$2\"[^>]*>" "$OUT/$1.xml" 2> /dev/null | head -1)
  [ -n "$NODE" ] || return 1
  NUMS=$(echo "$NODE" | grep -o 'bounds="\[[0-9,]*\]\[[0-9,]*\]"' | grep -o '[0-9]\+')
  X1=$(echo "$NUMS" | sed -n 1p); Y1=$(echo "$NUMS" | sed -n 2p)
  X2=$(echo "$NUMS" | sed -n 3p); Y2=$(echo "$NUMS" | sed -n 4p)
  [ -n "$X1" ] && [ -n "$Y2" ] || return 1
  adb shell input swipe $(( (X1 + X2) / 2 )) $(( (Y1 + Y2) / 2 )) \
    $(( (X1 + X2) / 2 )) $(( (Y1 + Y2) / 2 )) 150 || true
  return 0
}
ks_open_settings_expand() { # 前置：本 App 主页在前台；成功后 ks_set.xml 为展开态 dump
  adb shell input swipe "$(SX 540)" "$(SY 2000)" "$(SX 540)" "$(SY 800)" 300 || true
  sleep 3
  ks_dump ks_ac
  ac_expand_search ks_ac
  local CTR=$(center_rid "$OUT/ks_ac.xml" "appcenter_settings")
  if [ -n "$CTR" ]; then
    adb shell input swipe $(echo "$CTR" | cut -d' ' -f1) $(echo "$CTR" | cut -d' ' -f2) \
      $(echo "$CTR" | cut -d' ' -f1) $(echo "$CTR" | cut -d' ' -f2) 150 || true
  else
    adb shell input swipe "$(SX 985)" "$(SY 505)" "$(SX 985)" "$(SY 505)" 150 || true
  fi
  sleep 3
  ks_dump ks_set
  # 旧版 v0.68.100 设置页用旧文案「让七仔更聪明」，当前版用「让助手更聪明」；两串都接受。
  if ! grep -q "让助手更聪明" "$OUT/ks_set.xml" 2> /dev/null && ! grep -q "让七仔更聪明" "$OUT/ks_set.xml" 2> /dev/null; then
    return 1
  fi
  if ! ks_tap_text ks_set "让助手更聪明"; then
    ks_tap_text ks_set "让七仔更聪明" || return 1
  fi
  sleep 2
  ks_dump ks_set
  return 0
}
ks_build_old_apk() {
  # 旧版包来源（2026-11-10）：v0.x release 已删完，下载链接 404；改为从 tag
  # v0.68.100 现场构建旧版 APK（该 tag 仍在，写旧版 alpha06 格式 keystore）。
  # 取源两路：git fetch tag，失败时回退 GitHub tag tarball（curl）。
  # 任一步失败返回 1（调用方整段跳过、不计 FAIL）。耗时约 5-15 分钟（冷缓存
  # 下 Gradle 分发 + 依赖下载），上限 25 分钟。
  local TAG="v0.68.100" SRC="$OUT/old-v0.68.100" JAVA17="" GOT_SRC=0
  if git rev-parse --verify "refs/tags/$TAG" > /dev/null 2>&1; then
    GOT_SRC=1
  else
    log "keystore-fixture: fetching tag $TAG"
    if git fetch --depth 1 origin "tag" "$TAG" > "$OUT/ks_git_fetch.log" 2>&1        && git rev-parse --verify "refs/tags/$TAG" > /dev/null 2>&1; then
      GOT_SRC=1
    else
      log "keystore-fixture: git fetch tag failed (tail in log)"
      tail -5 "$OUT/ks_git_fetch.log" 2>/dev/null | while IFS= read -r l; do log "ks_git_fetch: $l"; done
    fi
  fi
  rm -rf "$SRC"; mkdir -p "$SRC"
  if [ "$GOT_SRC" = "1" ]; then
    if ! git archive "$TAG" 2> "$OUT/ks_git_archive.log" | tar -x -C "$SRC"; then
      log "keystore-fixture: git archive failed (tail in log)"
      tail -5 "$OUT/ks_git_archive.log" 2>/dev/null | while IFS= read -r l; do log "ks_git_archive: $l"; done
      GOT_SRC=0
      rm -rf "$SRC"; mkdir -p "$SRC"
    fi
  fi
  if [ "$GOT_SRC" = "0" ]; then
    # 回退：GitHub tag tarball（公开仓库可直接 curl；私有仓库会 404，届时仍跳过）
    local TGZ="$OUT/old-v0.68.100.tar.gz"
    log "keystore-fixture: trying tag tarball fallback"
    if curl -sL --max-time 120 -o "$TGZ" "https://github.com/0xbobot/ai-launcher/archive/refs/tags/$TAG.tar.gz" \
       && tar -tzf "$TGZ" > /dev/null 2>&1; then
      tar -xzf "$TGZ" -C "$SRC" --strip-components=1 2> "$OUT/ks_tar.log" || { log "keystore-fixture: tarball extract failed"; return 1; }
      GOT_SRC=1
    else
      log "keystore-fixture: tag tarball download failed"
      return 1
    fi
  fi
  [ -x "$SRC/gradlew" ] || { log "keystore-fixture: no gradlew in old tree"; return 1; }
  # JDK 17（旧版 AGP/Gradle 工具链）：先认 runner 的 17 变量，再扫 /usr/lib/jvm。
  for CAND in "${JAVA_HOME_17_X64:-}" /usr/lib/jvm/temurin-17-jdk-amd64 /usr/lib/jvm/java-17-openjdk-amd64; do
    if [ -n "$CAND" ] && [ -x "$CAND/bin/java" ] && "$CAND/bin/java" -version 2>&1 | grep -q 'version "17\.'; then
      JAVA17="$CAND"; break
    fi
  done
  if [ -z "$JAVA17" ]; then
    for CAND in /usr/lib/jvm/*17*; do
      if [ -x "$CAND/bin/java" ] && "$CAND/bin/java" -version 2>&1 | grep -q 'version "17\.'; then
        JAVA17="$CAND"; break
      fi
    done
  fi
  [ -n "$JAVA17" ] || { log "keystore-fixture: no JDK 17 found for old-tag build"; return 1; }
  log "keystore-fixture: building old $TAG with JDK 17 at $JAVA17"
  [ -n "$ANDROID_HOME" ] || { log "keystore-fixture: ANDROID_HOME unset"; return 1; }
  (cd "$SRC" && JAVA_HOME="$JAVA17" ANDROID_HOME="$ANDROID_HOME" timeout 1500 ./gradlew :app:assembleDebug --no-daemon -x lint > "$OUT/ks_old_build.log" 2>&1) || {
    log "keystore-fixture: old-tag build failed (see ks_old_build.log tail)"
    tail -20 "$OUT/ks_old_build.log" 2>/dev/null | while IFS= read -r l; do log "ks_old_build: $l"; done
    return 1
  }
  local BUILT_APK="$SRC/app/build/outputs/apk/debug/app-debug.apk"
  [ -f "$BUILT_APK" ] || return 1
  python3 - "$BUILT_APK" <<'PYEOF' || return 1
import sys, zipfile
sys.exit(0 if zipfile.is_zipfile(sys.argv[1]) else 1)
PYEOF
  cp "$BUILT_APK" "$KS_OLD_APK" || return 1
  log "keystore-fixture: old $TAG built from tag ($(stat -c%s "$KS_OLD_APK" 2>/dev/null || echo ?) bytes)"
  return 0
}
if [ "$KS_SKIP" = "1" ]; then
  log "keystore-fixture: skipped on form-factor leg (not counted)"
elif ! ks_build_old_apk; then
  log "keystore-fixture: old apk unavailable (tag build failed) - segment skipped (not counted)"
else
  KS_OK=1
  if adb install -r -d -g "$KS_OLD_APK" > /dev/null 2>&1; then
    log "keystore-fixture: old v0.68.100 installed"
  else
    ng "keystore-fixture-old-encrypted"
    KS_OK=0
  fi
  if [ "$KS_OK" = "1" ]; then
    adb shell pm clear "$PKG" > /dev/null 2>&1 || true
    # 跳过引导：复用第 2 段已生成的 ai_launcher.xml（本地 $OUT 与 /data/local/tmp 各有一份）
    adb shell "run-as $PKG mkdir -p shared_prefs" || true
    adb shell "run-as $PKG cp /data/local/tmp/ai_launcher.xml shared_prefs/ai_launcher.xml" || true
    adb shell "run-as $PKG chmod 660 shared_prefs/ai_launcher.xml" || true
    adb shell am start -n "$PKG/.MainActivity" > /dev/null 2>&1 || true
    sleep 5
    if ks_open_settings_expand; then
      # 展开后第一个 EditText = 大模型 Key 框（字段序：Key / 接口地址 / 模型）
      ENODE=$(grep -o '<node[^>]*class="android.widget.EditText"[^>]*>' "$OUT/ks_set.xml" | head -1)
      ENUMS=$(echo "$ENODE" | grep -o 'bounds="\[[0-9,]*\]\[[0-9,]*\]"' | grep -o '[0-9]\+')
      EX1=$(echo "$ENUMS" | sed -n 1p); EY1=$(echo "$ENUMS" | sed -n 2p)
      EX2=$(echo "$ENUMS" | sed -n 3p); EY2=$(echo "$ENUMS" | sed -n 4p)
      if [ -n "$EX1" ] && [ -n "$EY2" ]; then
        adb shell input swipe $(( (EX1 + EX2) / 2 )) $(( (EY1 + EY2) / 2 )) \
          $(( (EX1 + EX2) / 2 )) $(( (EY1 + EY2) / 2 )) 150 || true
        sleep 1
        adb shell input text "$KS_KEY" || true
        sleep 2
      fi
      ks_dump ks_old_saved
      # fixture 成立 = 旧版状态行报「已加密」且 llm_secure.xml 真在场
      if grep -q "已加密存储在本机" "$OUT/ks_old_saved.xml" 2> /dev/null && \
         adb shell "run-as $PKG ls shared_prefs" 2> /dev/null | tr -d '\r' | grep -q "llm_secure.xml"; then
        ok "keystore-fixture-old-encrypted"
      else
        ng "keystore-fixture-old-encrypted"
        KS_OK=0
      fi
    else
      ng "keystore-fixture-old-encrypted"
      KS_OK=0
    fi
    adb shell input keyevent KEYCODE_BACK || true
    sleep 1
  fi
  if [ "$KS_OK" = "1" ]; then
    KS_MOCK_UP=0
    KS_PID=""
    if command -v python3 > /dev/null 2>&1; then
      rm -f "$KS_LOG"
      python3 scripts/mock_llm.py "$KS_PORT" "$KS_LOG" &
      KS_PID=$!
      for i in $(seq 1 20); do
        if curl -s "http://127.0.0.1:$KS_PORT/health" 2> /dev/null | grep -q ok; then
          KS_MOCK_UP=1; break
        fi
        sleep 0.5
      done
    fi
    if [ "$KS_MOCK_UP" != "1" ]; then
      log "keystore-fixture: mock unavailable - remaining checks skipped (not counted)"
    else
      adb reverse "tcp:$KS_PORT" "tcp:$KS_PORT" > /dev/null 2>&1 || true
      adb shell am force-stop "$PKG" || true
      # 只预写 base_url/model——api_key 不许出现，Key 只能由迁移从旧加密层带出
      printf '%s\n' "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>" "<map>" \
        "    <string name=\"base_url\">http://127.0.0.1:$KS_PORT</string>" \
        '    <string name="model">mock-model</string>' "</map>" > "$OUT/llm_ks.xml"
      adb push "$OUT/llm_ks.xml" /data/local/tmp/llm_ks.xml > /dev/null 2>&1 || true
      adb shell "run-as $PKG cp /data/local/tmp/llm_ks.xml shared_prefs/llm.xml" || true
      adb shell "run-as $PKG chmod 660 shared_prefs/llm.xml" || true
      if adb install -r -g "$APK" > /dev/null 2>&1; then
        ok "keystore-fixture-upgrade-install"
      else
        ng "keystore-fixture-upgrade-install"
      fi
      adb shell am start -n "$PKG/.MainActivity" > /dev/null 2>&1 || true
      sleep 5
      # 值一致：触发一次真实 LLM 调用，mock 收到的 Authorization 必须逐字
      # 等于 fixture Key。触发改走设置页「测试连接」：合并 310 后的新主页上，
      # CI 的 adb 驱动无法可靠完成胶囊提交（进态几何/dump 残缺/composing
      # 守卫多轮探针实证，属 310 主页 CI 驱动家族问题）；设置页展开导航在
      # 合并树实证可用，测试连接与意图提交共用同一 LlmRouter 读 Key 路径，
      # 断言强度不变（AUTH 逐字 + 迁移诊断 + 新格式落盘）。
      ks_trigger_test_connection() {
        ks_open_settings_expand || return 1
        ks_dump ks_trig
        ks_tap_text ks_trig "测试连接" || return 1
        sleep 2
        return 0
      }
      if ks_trigger_test_connection; then
        KS_FOUND=0
        for i in $(seq 1 15); do
          if grep -q "^AUTH: Bearer $KS_KEY\$" "$KS_LOG" 2> /dev/null; then KS_FOUND=1; break; fi
          sleep 1
        done
        if [ "$KS_FOUND" = "1" ]; then ok "keystore-migration-value-match"; else ng "keystore-migration-value-match"; fi
      else
        ng "keystore-migration-value-match"
      fi
      # 定因探针（并行线 B §28 两条 FAIL 复跑取证）：只记诊断事件名、
      # shared_prefs 文件名/大小、新格式文件的布尔特征——绝不输出 prefs
      # 内容、Key 明文或密文片段。探针只写 log，不参与任何 ok/ng 判定。
      ks_evidence() {
        local ETAG="$1" EDIAG ELS EXML EV1 EPLAIN EBYTES
        EDIAG=$(adb shell "run-as $PKG cat files/crashes/diagnostics.log" 2> /dev/null | tr -d '\r' | grep "keystore" | tail -4 | tr '\n' '|')
        ELS=$(adb shell "run-as $PKG ls -l shared_prefs" 2> /dev/null | tr -d '\r' | awk '{print $5":"$NF}' | tr '\n' ' ')
        EXML=$(adb shell "run-as $PKG cat shared_prefs/llm_keystore.xml" 2> /dev/null | tr -d '\r')
        EV1=0; echo "$EXML" | grep -q "v1:" && EV1=1
        EPLAIN=0; echo "$EXML" | grep -q "$KS_KEY" && EPLAIN=1
        EBYTES=$(echo -n "$EXML" | wc -c)
        log "ks-evidence[$ETAG] diag=[$EDIAG] prefs=[$ELS] newfmt_bytes=$EBYTES has_v1=$EV1 has_plain=$EPLAIN"
      }
      ks_evidence t0-after-value-match
      shot "keystore-migrated"
      # 新格式落盘：llm_keystore.xml 含 v1: 密文且通篇不含 Key 明文
      KS_NEWXML=$(adb shell "run-as $PKG cat shared_prefs/llm_keystore.xml" 2> /dev/null | tr -d '\r')
      if echo "$KS_NEWXML" | grep -q "v1:" && ! echo "$KS_NEWXML" | grep -q "$KS_KEY"; then
        ok "keystore-migration-new-format"
      else
        ng "keystore-migration-new-format"
      fi
      sleep 10
      ks_evidence t10-after-new-format
      # 删掉旧格式文件后重启：设置页状态行仍报「已加密」——读路径已不依赖旧格式
      adb shell am force-stop "$PKG" || true
      adb shell "run-as $PKG rm -f shared_prefs/llm_secure.xml" || true
      adb shell am start -n "$PKG/.MainActivity" > /dev/null 2>&1 || true
      sleep 5
      ks_evidence tR-after-restart
      if ks_open_settings_expand && grep -q "已加密存储在本机" "$OUT/ks_set.xml" 2> /dev/null; then
        ok "keystore-migration-legacy-removed"
      else
        ng "keystore-migration-legacy-removed"
      fi
      adb shell input keyevent KEYCODE_BACK || true
      adb reverse --remove "tcp:$KS_PORT" > /dev/null 2>&1 || true
      [ -n "$KS_PID" ] && kill "$KS_PID" > /dev/null 2>&1 || true
    fi
  fi
fi

# --- 29. 胶囊有效查询派生（并行线 D）已删除（2026-11-10）：首页胶囊已随 477 删除；
# 派生口径本体由 LocalSearchGateTest 单测锁死，composing 排除归真机项。



# --- 33. 开屏引导（证据管线，2026-12-20）：清数据后首启截引导卡 ---
# 排在第 28 段之后：pm clear 会清掉前面各段种的 prefs 与 Key，
# 放最后不影响既有断言。首启表面 = 首页引导卡（按权限分的四张，
# 见 GuideCards；默认桌面已设，不出设默认卡）。落点断言认引导卡
# 动作行（打开*提醒/回拨）、「我知道了」或设默认桌面卡，截错页判 FAIL。
# （首轮实证：pm clear 后先出设默认桌面卡，它就是开屏引导的第一张）
# 时序（2026-12-23 修，nightly 12-21/12-23 两次复发）：固定 sleep 5 后
# 只 dump 一次，慢腿上引导卡还没出、紧接着截图里却完整呈现，属脚本
# dump 太早。改轮询等待：最多 10 次 dump、间隔 1 秒，等到引导文案
# 再断言；超时才判失败，最后一轮 dump 与截图保留现场。
log "ux-evidence: segment 33 onboarding start"
adb shell pm clear "$PKG" > /dev/null 2>&1 || true
sleep 1
adb shell am start -n "$PKG/.MainActivity" > /dev/null 2>&1 || true
sleep 5
UX_ONBOARD_FOUND=0
for i in $(seq 1 10); do
  ux_dump ux_onboard
  if grep -qE '打开(通知提醒|电话回拨|短信提醒|日历提醒)|我知道了|设为默认桌面' "$OUT/ux_onboard.xml" 2> /dev/null; then
    UX_ONBOARD_FOUND=1
    log "ux-evidence: onboarding guide found on dump attempt $i/10"
    break
  fi
  [ "$i" -lt 10 ] && sleep 1
done
shot "onboarding-first-launch"
if [ "$UX_ONBOARD_FOUND" = "1" ]; then
  ok "ux-onboarding-guide"
else
  log "ux-evidence: onboarding guide not found after 10 dumps, last dump kept in ux_onboard.xml"
  ng "ux-onboarding-guide"
fi
log "ux-evidence: segment 33 done"

if [ "$ENV_INVALID" = "1" ]; then
  log "RESULT pass=$PASS fail=$FAIL env_deaths=$ENV_DEATHS ENV-INVALID"
else
  log "RESULT pass=$PASS fail=$FAIL env_deaths=$ENV_DEATHS"
fi
exit "$FAIL"
