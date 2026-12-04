package io.github.nakulov.standards.task.shell

/**
 * Узкий слой внешних команд (`git`, `gh`): в спеках подменяется, логика тестируется без сети и репозитория.
 */
interface Shell {

    /** [input] — текст в stdin процесса, например тело запроса `gh api --input -`; `null` — stdin не пишется. */
    fun run(command: List<String>, input: String? = null): ShellResult
}
