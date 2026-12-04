package io.github.nakulov.standards.task.github

import io.github.nakulov.standards.task.cli.TaskError
import io.github.nakulov.standards.task.pause.Pause
import io.github.nakulov.standards.task.shell.Shell
import jakarta.inject.Inject
import java.net.URLEncoder

private const val GH = "gh"
private const val RETRY_PAUSE_MS = 1000L
private const val PAGE = "per_page=100"
private const val PAGINATE = "--paginate"
private const val NOT_FOUND = "HTTP 404"
private const val PLAN_LIMITED = "Upgrade to GitHub Pro"
private val TRANSIENT = Regex(
    pattern = "HTTP 5\\d\\d|timeout|timed out|connection reset|unexpected EOF|TLS handshake",
    option = RegexOption.IGNORE_CASE,
)

/**
 * Вызовы `gh`. Чтение при временном сбое (`5xx`, сеть) повторяется один раз, запись — нет: она могла пройти. Списки
 * читаются только [listRest] и [listGraphql] — целиком, постранично: доска бывает больше 100 элементов, а у
 * `gh … list` по умолчанию 30.
 */
class GitHub
@Inject constructor(
    private val shell: Shell,
    private val pause: Pause,
) {

    companion object {

        /** Подкоманда `gh api`. */
        const val API = "api"

        /** Путь текущего репозитория в `gh api`: владельца и имя подставляет `gh`. */
        const val REPOSITORY = "repos/{owner}/{repo}"

        /** Метки текущего репозитория в `gh api`. */
        const val LABELS = "$REPOSITORY/labels"

        /**
         * [value] — для пути или параметра запроса `gh api`: «:» и пробел кодируются. URLEncoder пишет пробел «+», а
         * GitHub ждёт %20.
         */
        fun encodeUrlPart(value: String): String {
            return URLEncoder.encode(value, Charsets.UTF_8)
                .replace(oldValue = "+", newValue = "%20")
        }
    }

    fun read(args: List<String>): String {
        val first = shell.run(command = listOf(GH) + args)
        val result = if (first.code != 0 && isTransient(err = first.err)) {
            pause.sleep(RETRY_PAUSE_MS)
            shell.run(command = listOf(GH) + args)
        } else {
            first
        }
        return output(code = result.code, out = result.out, err = result.err)
    }

    /**
     * Чтение, где «нет» — ответ, а не сбой: 404 → `null`, прочие ошибки — как у [read]. Текст ошибки `gh` на 404
     * разбирается только здесь.
     */
    fun findOrNull(args: List<String>): String? {
        return try {
            read(args)
        } catch (error: TaskError.Failure) {
            if (NOT_FOUND !in error.message.orEmpty()) throw error
            null
        }
    }

    /**
     * Чтение, где «недоступно на плане» — ответ, а не сбой: 403 «Upgrade to GitHub Pro» (приватный репозиторий на
     * бесплатном плане) → `null`, прочие ошибки — как у [read]. Не [findOrNull]: там `null` значит «нет».
     */
    fun readUnlessPlanLimited(args: List<String>): String? {
        return try {
            read(args)
        } catch (error: TaskError.Failure) {
            if (PLAN_LIMITED !in error.message.orEmpty()) throw error
            null
        }
    }

    /** [input] — тело запроса в stdin `gh`: в [args] для него — `--input -`. */
    fun write(args: List<String>, input: String? = null): String {
        val result = shell.run(command = listOf(GH) + args, input = input)
        return output(code = result.code, out = result.out, err = result.err)
    }

    /**
     * Все страницы REST-списка [path] одним JSON — массив страниц (`--paginate --slurp`), для разбора в DTO. `--jq` с
     * `--slurp` `gh` не сочетает: построчный список — [listRest].
     */
    fun readPages(path: String): String {
        val separator = if ("?" in path) "&" else "?"
        val args = listOf(
            API,
            PAGINATE,
            "--slurp",
            "$path$separator$PAGE",
        )
        return read(args)
    }

    /**
     * Все страницы REST-списка [path], как [readPages], где «недоступно на плане» — ответ, а не сбой: 403 «Upgrade to
     * GitHub Pro» → `null`, прочие ошибки — как у [read]. Список ruleset'ов приватного репозитория на бесплатном плане.
     */
    fun readPagesUnlessPlanLimited(path: String): String? {
        return try {
            readPages(path)
        } catch (error: TaskError.Failure) {
            if (PLAN_LIMITED !in error.message.orEmpty()) throw error
            null
        }
    }

    /** Строки `--jq` по всем страницам REST-списка [path]. */
    fun listRest(path: String, jq: String): List<String> {
        val separator = if ("?" in path) "&" else "?"
        return lines(
            text = read(
                args = listOf(
                    API,
                    PAGINATE,
                    "$path$separator$PAGE",
                    "--jq",
                    jq,
                ),
            ),
        )
    }

    /**
     * Строки `--jq` по всем страницам GraphQL-списка. [query] обязан принимать `$endCursor` и запрашивать `pageInfo`:
     * иначе `--paginate` прочитает только первую страницу.
     */
    fun listGraphql(
        query: String,
        jq: String,
        variables: Map<String, String>,
    ): List<String> {
        require("\$endCursor" in query && "pageInfo" in query) {
            "GraphQL-список без \$endCursor и pageInfo читает только первую страницу"
        }
        val fields = variables.flatMap { (name, value) -> listOf("-F", "$name=$value") }
        val queryArgs = listOf(
            API,
            "graphql",
            PAGINATE,
            "-f",
            "query=$query",
        )
        val args = queryArgs + fields + listOf("--jq", jq)
        return lines(text = read(args))
    }

    private fun output(
        code: Int,
        out: String,
        err: String,
    ): String {
        if (code != 0) {
            val hint = if (isTransient(err)) " — повторите позже" else ""
            val reason = err.trim()
                .lineSequence()
                .first()
            throw TaskError.Failure(message = "gh: $reason$hint")
        }
        return out.trim()
    }

    private fun isTransient(err: String): Boolean {
        return TRANSIENT.containsMatchIn(input = err)
    }

    private fun lines(text: String): List<String> {
        return text.lines()
            .filter { line -> line.isNotBlank() }
    }
}
