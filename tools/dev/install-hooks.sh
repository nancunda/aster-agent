#!/usr/bin/env sh
# Install versioned Git hooks for this repository.
set -eu

script_dir=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
repo_root=$(git -C "$script_dir" rev-parse --show-toplevel 2>/dev/null) || {
  echo "install-hooks: 无法定位 Git 仓库。" >&2
  exit 1
}

cd "$repo_root"

git config core.hooksPath .githooks

for hook in pre-commit commit-msg pre-push; do
  relative=".githooks/$hook"
  if [ ! -f "$relative" ]; then
    echo "install-hooks: 缺少 $relative" >&2
    exit 1
  fi

  if git ls-files --error-unmatch -- "$relative" >/dev/null 2>&1; then
    git update-index --chmod=+x -- "$relative"
    chmod +x "$relative" 2>/dev/null || true
    echo "已设置可执行位：$relative"
  else
    echo "警告：$relative 尚未被 Git 跟踪；提交时请使用 git add --chmod=+x。" >&2
  fi
done

printf '\ncore.hooksPath = %s\n' "$(git config --get core.hooksPath)"
printf '已安装：pre-commit / commit-msg / pre-push\n'
printf '临时跳过 pre-push：SKIP_GRADLE_HOOK=1 git push\n'
