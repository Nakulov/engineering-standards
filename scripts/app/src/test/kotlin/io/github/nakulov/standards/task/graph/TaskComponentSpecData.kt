package io.github.nakulov.standards.task.graph

// Полная справка task: команда без регистрации в графе или лишняя — расхождение со строкой Commands.
const val TASK_HELP = """Usage: task [<options>] <command> [<args>]...

  механика процесса: ветки, PR, доска

Options:
  -C=<папка>  работать в указанной папке, как git -C
  -h, --help  Show this message and exit

Commands:
  commit   --message-file <файл> — коммит по шаблону задачи плана: файлы — из раздела «Файлы:»
  done     — после слияния PR: свежий dev, ветка удалена, статус Done
  final    <N> --title «…» --body-file <файл> [--check «команда»]… — итоговый PR task/<N>-final → dev из long/<N>-…
  groomed  <N> — задача из Backlog в Groomed: груминг закончен
  new      <тип> --title «…» --body-file <файл> [--parent N] [--blocked-by N,N] — задача по шаблону типа в Backlog
  plan     <N> <slug> [--long] --issue-parts <файл> — план plans/<slug>.md в ветку задачи; задача из Backlog — в Groomed
  pr       --title «…» --body-file <файл> [--check «команда»]… [--part] | --ready — черновик PR по шаблону; --ready — к ревью
  release  --draft | <версия> --notes-file <файл> — черновик выпуска или тег vX.Y.Z с заметками
  setup    [--check | --confirm] — настройка репозитория по стандарту; --check — только сверить: 0 — соответствует, 1 — отклонения
  stage    create --title «…» --body-file <файл> [--due ГГГГ-ММ-ДД] — веха этапа по шаблону
  start    <N> <slug> [--long | --from long/<M>-…] [--worktree | --with-changes] — ветка task/<N>-<slug> от origin/dev, статус In progress; --worktree — в копии .worktrees/<slug>; --with-changes — с правками рабочей папки
  update   — поставить последнюю версию task из GitHub Packages"""
