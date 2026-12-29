#!/usr/bin/env python3
# 升版 versionCode 断言（2026-12-29 Bob 批准，历史 bug→CI 检查对照审计第 4 项）：
# 603 升版首提交只改 versionName 漏改 versionCode、2026-10-19 v0.68.71/72
# 同类，漏升要到 dispatch 才暴露。断言三条，任一不符 fail：
#  1. app/build.gradle.kts 的 versionCode/versionName 与 CHANGELOG.md
#     顶部条目一致（升版约定两处同改，漏改任一处即拦）；
#  2. CHANGELOG 顶部条目 versionCode 严格大于上一条（漏升/倒退/重号即拦）；
#  3. 顶部 versionName 与上一条不同（同名重发即拦）。
# 对照 CHANGELOG 而非远端 update.json：无网络依赖，分支构建用自己的
# CHANGELOG 自洽校验，不会因基线旧于已发布版本误报。
import re
import sys


def main():
    gradle = open("app/build.gradle.kts", encoding="utf-8").read()
    m_code = re.search(r"versionCode\s*=\s*(\d+)", gradle)
    m_name = re.search(r'versionName\s*=\s*"([^"]+)"', gradle)
    if not m_code or not m_name:
        print("::error file=app/build.gradle.kts::解析不到 versionCode/versionName")
        return 1
    code, name = int(m_code.group(1)), m_name.group(1)

    changelog = open("CHANGELOG.md", encoding="utf-8").read()
    entries = re.findall(r"^## v(\S+?)（versionCode (\d+)）", changelog, re.M)
    if len(entries) < 2:
        print("::error file=CHANGELOG.md::条目不足两条，无法断言 versionCode 递增")
        return 1
    (top_name, top_code), (prev_name, prev_code) = entries[0], entries[1]
    top_code, prev_code = int(top_code), int(prev_code)

    fail = 0
    if code != top_code or name != top_name:
        print(f"::error::升版不一致：build.gradle.kts 是 {code}/v{name}，"
              f"CHANGELOG 顶部条目是 {top_code}/v{top_name}——升版须两处同改，"
              f"漏改 versionCode 是 603 的老 bug")
        fail = 1
    if top_code <= prev_code:
        print(f"::error file=CHANGELOG.md::versionCode 未严格递增：顶部 {top_code}"
              f" <= 上一条 {prev_code}（漏升/倒退/重号）")
        fail = 1
    if top_name == prev_name:
        print(f"::error file=CHANGELOG.md::versionName 与上一条相同（v{top_name}），同名重发")
        fail = 1
    if not fail:
        print(f"version-code check: 通过（{code}/v{name}，上一版 {prev_code}/v{prev_name}）")
    return fail


if __name__ == "__main__":
    sys.exit(main())
