#!/usr/bin/env python3
# 组合函数规模门禁（2026-12-29 Bob 批准，历史 bug→CI 检查对照审计第 1 项）：
# 687/692 两次 AppCenterContent 堆到约 1708 行，ART VerifyError 寄存器溢出，
# 打开应用中心即崩，且拆完一天就复发——靠人工纪律拦不住，改机器检查。
#
# 规则（棘轮，只许缩不许涨）：
#  - 新组合函数上限 CAP 行，超线 fail；
#  - 现存超 CAP 的函数登记在 BASELINE（2026-12-29 实测行数），
#    超过登记值 fail（再往里堆东西先拆分，或在提交里说明理由并调高登记值）；
#  - 函数拆小/消失后登记值过期只警告，提醒顺手调低/删行，棘轮单向收紧。
# 行数口径：函数体（含嵌套 lambda）物理行数，注释/字符串先剥离再数花括号。
# 放在 build job 里跑（阻塞）：design-lint job 是 continue-on-error 非阻塞
# 报告，放那里等于没门禁；publish-ota 只认 build job 结论。
import glob
import re
import sys

CAP = 600
# (相对路径, 函数名) -> 2026-12-29 实测行数（main 698）
BASELINE = {
    ("app/src/main/java/com/bobot/ailauncher/ui/apps/PullUpDock.kt", "PullUpDock"): 1533,
    ("app/src/main/java/com/bobot/ailauncher/ui/apps/AppCenterLandscape.kt", "AppCenterLandscape"): 806,
    ("app/src/main/java/com/bobot/ailauncher/ui/apps/AppCenter.kt", "AppCenterContent"): 682,
    ("app/src/main/java/com/bobot/ailauncher/ui/apps/WaveRail.kt", "WaveRail"): 648,
    ("app/src/main/java/com/bobot/ailauncher/ui/home/BlindCapture.kt", "BlindCaptureFan"): 609,
}

FUN_RE = re.compile(r"\bfun\s+(?:<[^>]*>\s*)?(?:[\w.]+\.)?(\w+|`[^`]+`)\s*\(")


def strip(src):
    """剥注释与字符串/字符字面量，保留换行（行号才准）。"""
    out = []
    i, n = 0, len(src)
    while i < n:
        c = src[i]
        if src.startswith("//", i):
            j = src.find("\n", i)
            if j == -1:
                break
            out.append("\n")
            i = j + 1
        elif src.startswith("/*", i):
            depth, j = 1, i + 2
            while j < n and depth:
                if src.startswith("/*", j):
                    depth += 1
                    j += 2
                elif src.startswith("*/", j):
                    depth -= 1
                    j += 2
                else:
                    j += 1
            out.append("\n" * src[i:j].count("\n"))
            i = j
        elif src.startswith('"""', i):
            j = src.find('"""', i + 3)
            j = n if j == -1 else j + 3
            out.append('""' + "\n" * src[i:j].count("\n"))
            i = j
        elif c == '"':
            j = i + 1
            while j < n:
                if src[j] == "\\":
                    j += 2
                    continue
                if src[j] == '"':
                    j += 1
                    break
                if src[j] == "\n":
                    break
                j += 1
            out.append('""')
            i = j
        elif c == "'":
            m = re.match(r"'(?:\\.|[^'\\])'", src[i:])
            if m:
                out.append("''")
                i += m.end()
            else:
                out.append(c)
                i += 1
        else:
            out.append(c)
            i += 1
    return "".join(out)


def composable_functions(path):
    """yield (函数名, 起始行, 函数体行数)，只数 @Composable 函数。"""
    src = strip(open(path, encoding="utf-8").read())
    n = len(src)
    for m in FUN_RE.finditer(src):
        window = src[max(0, m.start() - 500):m.start()]
        idx = window.rfind("@Composable")
        if idx == -1:
            continue
        between = window[idx:]
        if re.search(r"[};]|\bfun\b|\bval\b|\bvar\b|\bclass\b|\bobject\b", between):
            continue
        # 跳过参数表
        i, depth = m.end() - 1, 0
        while i < n:
            if src[i] == "(":
                depth += 1
            elif src[i] == ")":
                depth -= 1
                if depth == 0:
                    break
            i += 1
        # 参数表后找函数体 '{'；'=' 是表达式体（短，不查），
        # 下一行是新声明则无函数体（接口/抽象）
        j, body = i + 1, None
        while j < n:
            c = src[j]
            if c == "{":
                body = j
                break
            if c == "=":
                break
            if c == "\n":
                k = j + 1
                while k < n and src[k] in " \t":
                    k += 1
                if re.match(r"(@|fun\b|val\b|var\b|class\b|object\b|interface\b|})", src[k:k + 12]):
                    break
            j += 1
        if body is None:
            continue
        depth, k = 0, body
        while k < n:
            if src[k] == "{":
                depth += 1
            elif src[k] == "}":
                depth -= 1
                if depth == 0:
                    break
            k += 1
        lines = src[body:k + 1].count("\n") + 1
        yield m.group(1), src[:m.start()].count("\n") + 1, lines


def main():
    fail = 0
    seen = {}
    rows = []
    for path in sorted(glob.glob("app/src/main/java/**/*.kt", recursive=True)):
        for name, line_no, lines in composable_functions(path):
            rows.append((lines, name, path, line_no))
            key = (path, name)
            seen[key] = max(seen.get(key, 0), lines)
            limit = BASELINE.get(key, CAP)
            if lines > limit:
                print(f"::error file={path},line={line_no}::组合函数 {name} {lines} 行，"
                      f"超过上限 {limit} 行——巨型组合函数会 ART VerifyError 崩溃"
                      f"（687/692 两次），请拆分；确需放宽在 scripts/lint-function-size.py "
                      f"BASELINE 调高登记值并在提交说明理由")
                fail = 1
    for (path, name), limit in BASELINE.items():
        actual = seen.get((path, name))
        if actual is None:
            print(f"::warning file={path}::BASELINE 登记的 {name} 已不存在，"
                  f"请删掉 scripts/lint-function-size.py 里这一行")
        elif actual < limit * 0.9:
            print(f"::warning file={path}::组合函数 {name} 已缩到 {actual} 行"
                  f"（登记 {limit}），请把 BASELINE 调低到 {actual}，棘轮单向收紧")
    rows.sort(reverse=True)
    print("最大组合函数（前 5）：")
    for lines, name, path, line_no in rows[:5]:
        print(f"  {lines} 行 {name} {path}:{line_no}")
    if not fail:
        print(f"function-size lint: 通过（上限 {CAP} 行，基线 {len(BASELINE)} 个）")
    return fail


if __name__ == "__main__":
    sys.exit(main())
