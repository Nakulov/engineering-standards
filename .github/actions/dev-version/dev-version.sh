#!/usr/bin/env bash
# Номер сборки dev: <patch+1 после последнего тега v*>-dev.<число коммитов>; тегов нет — 1.1.0-dev.<число коммитов>
# (первый выпуск — v1.1.0, ReleaseVersion.FIRST). Прошлый выпуск — наибольший тег v* в истории HEAD, как у task release.
# Тег не по формату vX.Y.Z — ошибка с подсказкой, как у task release. Папка репозитория — первый аргумент, по умолчанию
# текущая.
set -eu
dir=${1:-.}
tag=$(git -C "$dir" tag --list --merged HEAD --sort=-v:refname 'v[0-9]*' | head -n 1)
count=$(git -C "$dir" rev-list --count HEAD)
if [ -z "$tag" ]; then
  base=1.1.0
elif [[ "$tag" =~ ^v([0-9]+)\.([0-9]+)\.([0-9]+)$ ]]; then
  base="${BASH_REMATCH[1]}.${BASH_REMATCH[2]}.$((BASH_REMATCH[3] + 1))"
else
  echo "тег $tag не в формате vX.Y.Z — уберите его: git push origin --delete $tag" >&2
  exit 1
fi
echo "$base-dev.$count"
