# Устройство scripts/

Код программы `task` — модули Gradle по слоям, каждый в папке `scripts/<модуль>`, путь Gradle — `:<модуль>`. Граница
слоёв держится сборкой: модуль видит только то, от чего зависит в своём `build.gradle.kts`.

## Модули

| Модуль | Назначение | Модули | Библиотеки |
|--------|------------|--------|------------|
| `:core` | чистое ядро: решения команд, setup, правил, цикла задачи и действий, куски фактов — пакеты `task/`, `setup/`, `rules/`, `lifecycle/`, `action/`, `fact/` | — | — |
| `:adapters` | внешний мир: файлы, процессы, git, GitHub, доска, исполнитель, сбор фактов; тестовые реализации — в `testFixtures` | `:core` | `libs.jakarta.inject`, `libs.kotlinx.serialization.json` |
| `:app` | команды, точка входа `task` с подкомандой `setup`, сборка объектов; установка и публикация архива | `:core`, `:adapters`, `:scripts` | `libs.dagger`, `libs.dagger.compiler`, `libs.clikt.core` |
| `:repo-checks` | спеки содержимого репозитория: банк, скиллы, эта таблица | — | — |
| `:scripts` | прежний код до переноса по слоям; уходит, когда код перенесён | `:core`, `:adapters` | `libs.jakarta.inject` |

«Модули» и «Библиотеки» — зависимости `implementation`, `api` и `ksp` из `build.gradle.kts` модуля; тестовые
(`testImplementation`) не пишутся. Таблицу сверяет со сборкой `FindArchitectureErrorsSpec` (`:repo-checks`): модуль
или зависимость без строки роняют `./gradlew build` — новая зависимость пишется сюда в том же PR.

## Правила

- `:core` — только Kotlin: ни модулей, ни библиотек. Ядро не читает диск, не запускает процессы и не знает git —
  это интерфейсы, их реализует `:adapters`.
- `:adapters` зависит только от `:core`, `jakarta.inject` и `kotlinx.serialization.json`: JSON-файлы проекта
  разбираются деревом kotlinx, без своего парсера.
- Dagger 2 — только в `:app`. Адаптер подключается `@Inject constructor` (`jakarta.inject.Inject`, не `javax`) и
  `@Binds` к интерфейсу ядра в `:app`; классы `:core` — без аннотаций, через `@Provides`; команды — `@IntoSet`.
  Фасад `Git` из `:scripts` — тоже `@Inject constructor`, как адаптер: ради него `:scripts` берёт `jakarta.inject`.
- Внешний мир — только в `:adapters` и точке входа: `scripts/detekt.yml` поверх конфига стандарта запрещает в `:core`,
  `:adapters`, `:app` `File(…)`, `Path.of`, `Paths.get`, `FileSystems.getDefault`, `Path(…)`, `System.getenv`,
  `System.getProperty`, `Thread.sleep`. Файлы — `FileSystem` из конструктора, окружение — `Launch` ядра, пауза — `Pause`;
  исключения — `readLaunch()` точки входа, настоящие реализации (`ThreadPause`) и папка процесса в
  `ProcessShellSpecData` — `@Suppress` с причиной.
- Новый модуль — без файла бейзлайна detekt: долг не переезжает в новый код.
- Порог покрытия (KT-TEST-7): `:core` — 100; `:adapters` — 98, замер 98.9977 упал ниже прежних 99, порог снижен
  с согласия пользователя (#227); `:app` — 82, замер после перевода `stage` и `update`; поднимается переводом команд;
  `:repo-checks` — 0, рабочего кода нет.
