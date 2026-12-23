# engineering-standards

Общие инженерные стандарты для всех наших проектов: процесс работы, правила кода, шаблоны нового репозитория и плагин
Claude Code, который их доставляет.

## Цель

Репозиторий задаёт общие правила, которые соблюдаются в любом нашем проекте, и даёт область гибкости под особенности
конкретного проекта.

Без него правила живут внутри одного проекта, и в каждом новом проекте их проходят заново: настраивают репозиторий и
доску, копируют и адаптируют скиллы, заново объясняют ассистенту кодстайл, правила коммитов и структуру проекта.

## Для кого

- **Люди** — читают стандарты и работают по ним.
- **Claude** — получает правила и скиллы через плагин и следует им в каждой сессии.

## Состав

- **Процесс:** цикл работы ([docs/workflow.md](docs/workflow.md)) и скиллы этапов.
- **Новый репозиторий:** настройки (защита основной ветки и прочее), доска и работа с ней, шаблоны задач и PR,
  заготовки workflow, roadmap и README.
- **Правила кода по языкам** — Kotlin, JSON, Python: кодстайл, гайдлайны, структура проекта (пакеты, имена классов).
- **Правила коммитов.**
- **Конфиги линтеров.**
- **Плагин Claude Code**, через который всё это доставляется в проекты.

## Границы

Особенностей конкретных проектов здесь нет. Они лежат в самих проектах.

Правила наших библиотек, общие для всех проектов на них, сюда входят: например, раскладка экрана на Strata —
[docs/architecture/strata/](docs/architecture/strata/README.md). Проект без такой библиотеки эти правила не читает.

## Общее и проектное

- Общие правила и скиллы лежат в плагине.
- Особенности проекта лежат в самом проекте: оглавление — `docs/project/README.md`, разделы — рядом с ним.
- Правила проекта **дополняют, сужают и уточняют** общие; о чём проект молчит — решают общие правила.
- Отступление от общего правила действует, только если оно названо: в `docs/project/` стоят ID правила и причина либо
  ты прямо согласился на него в обсуждении задачи. Не названо — действует общее правило, а Claude спросит о расхождении
  или сообщит о нём строкой в итоге.

Оглавление — таблица «делаешь → читай → запусти». Claude читает строки своей работы на груминге, в плане и при проверке
кода, а команды вписывает в план. В колонке «Запусти» стоит момент запуска: «после правки» — команда меняет файлы,
порождённые файлы идут в том же коммите; «до коммита» — проверка; «после слияния» — запускает пользователь, Claude
вписывает команду в раздел плана «После завершения».

Пример того, как может выглядеть `docs/project/README.md` в подключённом проекте (в этом репозитории такого файла нет):

| Делаешь | Читай | Запусти |
|---------|-------|---------|
| меняешь контракт (`contracts/*.json`) | `docs/project/contracts.md` | после правки: `python3 tools/generate.py`; до коммита: `python3 tools/validate.py` — `OK` |
| создаёшь пакет или модуль | `docs/project/packages.md` — отступление от `COM-PKG-2`: в корне модуля лежат файлы конфигурации, потому что сборка их требует | — |
| меняешь публичный API | `docs/project/api.md` | после слияния: `python3 tools/publish_docs.py` |

Своих правил у проекта нет — файл не нужен.

## Подключение

Проект подключает плагин Claude Code из этого репозитория. Правила не копируются в проект, поэтому изменения стандартов
доходят до всех проектов без ручной синхронизации.

Подключение — шесть шагов по порядку, одинаковых для нового и существующего проекта; шестой — если проект выпускает версии.

1. **Машина.** `task` — программа на машине, одна на пользователя: `~/.local/share/engineering-standards/task`. Нужны
   JDK 21 (`brew install openjdk@21`) и токен GitHub с правом `read:packages`: `gpr.key` в `~/.gradle/gradle.properties`
   (его же берёт сборка Gradle), иначе `gh` (`gh auth refresh -s read:packages`).

   Первая установка — один раз на машине: сборка в клоне этого репозитория, первый запуск — по полному пути в папке
   проекта. Этот запуск и есть шаг 2. `task` уже на машине — сразу шаг 2.

       # в клоне engineering-standards
       ./gradlew :app:installDist
       # в папке проекта
       ~/.local/share/engineering-standards/task/bin/task setup

2. **Проект.** `task setup` в папке проекта:
   - `.claude/settings.json` — маркетплейс `engineering-standards`, включённый плагин и разрешения `Bash(task:*)` и
     `Edit(/plans/journal/**)` (журналы и сообщение коммита — без запроса доступа). Остальные ключи проекта не меняются.
   - `~/.local/bin/task` — ссылка на установленный `task`, одна на машину; дальше — просто `task`. Если `~/.local/bin`
     нет в PATH, `task setup` подскажет строку для `~/.zshrc`.

   PR с `.claude/settings.json` слейте в `dev`.

3. **Плагин.** Сам не ставится: маркетплейс из `settings.json` добавляется, плагин — нет. После слияния PR — в Claude
   Code в папке проекта, область project:

       /plugin install engineering-standards@engineering-standards

   Установка переставляет ключи в `.claude/settings.json` — откатите правку:

       git restore .claude/settings.json

4. **CI.** Обязательная проверка веток — задание `check`. Workflow проекта:

       on:
         pull_request:
           branches: [dev, 'long/**']
         push:
           branches: [dev]
       jobs:
         check:
           …

   - задание `check` (ключ или `name`) — иначе обязательная проверка не находит прогон и PR в `dev` не сливается;
   - `long/**` — иначе PR блока long-плана ждёт `check`, который не запускается;
   - `push` в `dev` — прогон на последнем коммите `dev`: по нему `task setup` включает обязательную проверку (шаг 5).

5. **Защита.** После первого прогона `check` на `dev` — снова `task setup` в папке проекта. Без прогона он создаёт
   ruleset'ы `standards/dev` и `standards/long` без обязательной проверки и пишет «обязательной проверки нет: CI не
   настроен» или «workflow есть, а прогона check на dev нет»; второй запуск добавляет проверку. Чего не хватает —
   показывает `task setup --check`.

6. **Выпуск.** Если проект выпускает версии: `/release` ставит тег `vX.Y.Z`, а публикует по нему workflow проекта
   `.github/workflows/release.yml`. Его проект пишет сам — по договору и образцу из
   [docs/commands/release.md](docs/commands/release.md#общее-и-проектное); `task setup` его не ставит. Без него в
   `origin/dev` `task release` отказывает: тегу нечего запускать.

Дальше `task` обновляется сам: хук сессии Claude вызывает `task update`, и тот ставит последнюю версию из GitHub
Packages. CI публикует её при слиянии в `dev`, если изменились `scripts/`, `templates/` или сборка.

Обновление плагина — `/plugin update` в Claude Code; новая версия действует со следующей сессии.

В этом репозитории плагин не устанавливается: сессия запускается с рабочей копией, правка скилла видна новой сессии
без переустановки.

    alias claude-std='claude --plugin-dir .'

Скиллы вызываются как `/groom`. В копии задачи (`.worktrees/…`) правка видна только новой сессии, запущенной из
папки копии.

### Плагин Gradle `standards.kotlin`

Проект на Kotlin проверяет правила банка знаний сборкой: detekt с конфигом стандарта и своими правилами, ktlint, порог
покрытия Kover. CI публикует плагин в GitHub Packages при слиянии в `dev`, если изменились `gradle-plugin/` или `gradle/`.
Версия — выпуск `X.Y.Z` по тегу `vX.Y.Z`, последний — в «Releases» репозитория. Сборки `dev` (`X.Y.Z-dev.N`) — для
разработки стандарта, проекту не подходят.

`settings.gradle.kts` проекта:

    pluginManagement {
        repositories {
            gradlePluginPortal()
            mavenCentral()
            maven {
                url = uri(/* path = */ "https://maven.pkg.github.com/Nakulov/engineering-standards")
                credentials {
                    username = providers.gradleProperty(/* propertyName = */ "gpr.user")
                        .orNull
                    password = providers.gradleProperty(/* propertyName = */ "gpr.key")
                        .orNull
                }
            }
        }
    }

`build.gradle.kts` модуля на JVM:

    plugins {
        id("org.jetbrains.kotlin.jvm") version "<версия Kotlin>"
        id("standards.kotlin") version "<версия выпуска>"
    }

Модуль Kotlin Multiplatform — с целью JVM или Android, без неё ошибка конфигурации:

    plugins {
        id("org.jetbrains.kotlin.multiplatform") version "<версия Kotlin>"
        id("com.android.kotlin.multiplatform.library") version "<версия AGP>"
        id("standards.kotlin") version "<версия выпуска>"
    }

    kotlin {
        jvm("desktop")
        android {
            namespace = "<пакет>"
            compileSdk = <версия SDK>
        }
    }

В KMP detekt с анализом типов работает на каждой компиляции целей JVM и Android: `check` зависит от
`detektMainDesktop`, `detektTestDesktop`, `detektMainAndroid`, с host-тестами Android — ещё `detektHostTestAndroid`.
Бейзлайн — свой у каждой задачи: `detekt-baseline-mainDesktop.xml`, `-testDesktop.xml`, `-mainAndroid.xml`,
`-hostTestAndroid.xml`; в общем `detekt-baseline-main.xml` цели перезаписывали бы находки друг друга. Нарушение в
`commonMain` попадает в отчёт и бейзлайн каждой цели. Порог покрытия — общий `koverVerify` по всем целям:
непокрытый код `androidMain` снижает замер.

Модуль Android на AGP 9 — `com.android.application` или `com.android.library` со встроенным Kotlin, без плагина Kotlin:

    plugins {
        id("com.android.library") version "<версия AGP>"
        id("standards.kotlin") version "<версия выпуска>"
    }

`check` зависит от `detektMain` и `detektTest` — в них все варианты сборки: `detektDebug`, `detektRelease` и их тесты.
Бейзлайн — свой у каждого варианта: `detekt-baseline-debug.xml`, `detekt-baseline-release.xml`; нарушение в `src/main`
попадает в оба. Порог покрытия — общий `koverVerify` по всем вариантам. С `android.builtInKotlin=false` — ошибка
конфигурации; `kotlin("android")` на AGP 8 не проверялся.

Gradle проекта запускается на JDK 21+: плагин собран под JVM 21. Код может собираться под более раннюю версию —
`kotlin { jvmToolchain(17) }`. В CI проекта — обе версии, Gradle запускается на последней из списка:

    - uses: actions/setup-java@v6
      with:
        distribution: corretto
        java-version: |
          17
          21

Токен — тот же, что у `task`: `gpr.user` и `gpr.key` с правом `read:packages` в `~/.gradle/gradle.properties`. GitHub
Packages требует токен и для публичных пакетов. В CI проекта — `-Pgpr.user` и `-Pgpr.key` из секрета репозитория с
токеном `read:packages`.

В этом репозитории плагин собирается из исходников: `includeBuild("gradle-plugin")` в `settings.gradle.kts`.

Тесты плагина собирают образцы Android и KMP с целью Android: нужен Android SDK с платформой 36 — путь в
`ANDROID_HOME`. В CI (`ubuntu-latest`) SDK уже установлен.

Как работать дальше — [docs/workflow.md](docs/workflow.md).

## Изменение стандартов

Стандарты меняются только задачей в этом репозитории: issue → ветка → PR. В целевых проектах общие правила не правятся.
Если правило мешает в проекте, заведите задачу здесь.

## Язык

Основной язык — русский: README, документы, задачи, коммиты и PR. Английский — только в названиях веток.

Репозиторий публичный: примеры только абстрактные, без названий продуктов.
