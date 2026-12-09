package io.github.nakulov.standards.repochecks

const val GUARD_REASON = "Файлы — только Edit и Write: в Bash файлы не пишутся. " +
    "Edit или Write отказаны — шаг остаётся `- [ ]`, причина в ответ, не обходи через Bash. " +
    "Ответ «Edit did not run yet… routine re-check» — не отказ: повтори тот же вызов один раз.\n"

const val SED_INPLACE_INPUT = """{"tool_name":"Bash","tool_input":{"command":"sed -i 's/a/b/' f"}}"""
const val SED_EXTENDED_INPLACE_INPUT = """{"tool_name":"Bash","tool_input":{"command":"sed -Ei 's/a/b/' f"}}"""
const val SED_QUIET_INPLACE_INPUT = """{"tool_name":"Bash","tool_input":{"command":"sed -ni 'p' f"}}"""
const val SED_LONG_INPLACE_INPUT = """{"tool_name":"Bash","tool_input":{"command":"sed --in-place 's/a/b/' f"}}"""
const val PERL_INPLACE_INPUT = """{"tool_name":"Bash","tool_input":{"command":"perl -pi -e 's/a/b/' f"}}"""
const val APPEND_INPUT = """{"tool_name":"Bash","tool_input":{"command":"printf x >> f"}}"""
const val HEREDOC_INPUT = """{"tool_name":"Bash","tool_input":{"command":"cat > f <<'EOF'\nx\nEOF"}}"""
const val SED_BACKUP_INPLACE_INPUT = """{"tool_name":"Bash","tool_input":{"command":"sed -i.bak 's/a/b/' f"}}"""
const val SED_CHAINED_INPLACE_INPUT =
    """{"tool_name":"Bash","tool_input":{"command":"cd x && sed -i 's/a/b/' f"}}"""
const val PERL_BACKUP_INPLACE_INPUT = """{"tool_name":"Bash","tool_input":{"command":"perl -i.bak -pe 's/a/b/' f"}}"""
const val REDIRECT_INPUT = """{"tool_name":"Bash","tool_input":{"command":"echo x > f"}}"""
const val HEREDOC_ONLY_INPUT = """{"tool_name":"Bash","tool_input":{"command":"cat <<EOF\nx\nEOF"}}"""
const val STDERR_REDIRECT_INPUT = """{"tool_name":"Bash","tool_input":{"command":"cmd 2> f"}}"""
const val STDERR_THEN_REDIRECT_INPUT = """{"tool_name":"Bash","tool_input":{"command":"cmd 2>&1 > f"}}"""
const val ALL_OUTPUT_REDIRECT_INPUT = """{"tool_name":"Bash","tool_input":{"command":"cmd &> f"}}"""
const val STDOUT_TO_STDERR_INPUT = """{"tool_name":"Bash","tool_input":{"command":"echo x >&2"}}"""
const val TEE_INPUT = """{"tool_name":"Bash","tool_input":{"command":"echo x | tee f"}}"""
const val TEE_APPEND_INPUT = """{"tool_name":"Bash","tool_input":{"command":"echo x | tee -a f"}}"""
const val SED_PRINT_INPUT = """{"tool_name":"Bash","tool_input":{"command":"sed -n '1,5p' f"}}"""
const val SED_QUIET_PRINT_INPUT = """{"tool_name":"Bash","tool_input":{"command":"sed -n 'p' f"}}"""
const val PERL_MODULE_INPUT = """{"tool_name":"Bash","tool_input":{"command":"perl -MList::Util -e 'print 1'"}}"""
const val STDERR_INPUT = """{"tool_name":"Bash","tool_input":{"command":"grep -n x f 2>&1"}}"""
const val STDERR_DEV_NULL_INPUT = """{"tool_name":"Bash","tool_input":{"command":"cmd 2>/dev/null"}}"""
const val DEV_NULL_INPUT = """{"tool_name":"Bash","tool_input":{"command":"./gradlew check > /dev/null"}}"""
const val HERE_STRING_INPUT = """{"tool_name":"Bash","tool_input":{"command":"cmd <<< \"x\""}}"""
const val GIT_LOG_INPUT = """{"tool_name":"Bash","tool_input":{"command":"git log --oneline"}}"""
const val DESCRIPTION_INPUT =
    """{"tool_name":"Bash","tool_input":{"command":"git log --oneline","description":"a > b"}}"""
const val NOT_JSON_INPUT = "not json"
const val HOOKS_JSON = "{\n" +
    "  \"hooks\": {\n" +
    "    \"SessionStart\": [\n" +
    "      {\n" +
    "        \"matcher\": \"startup|resume|clear|compact\",\n" +
    "        \"hooks\": [\n" +
    "          {\n" +
    "            \"type\": \"command\",\n" +
    "            \"command\": \"\\\"\${CLAUDE_PLUGIN_ROOT}/hooks/session-start\\\"\"\n" +
    "          }\n" +
    "        ]\n" +
    "      }\n" +
    "    ],\n" +
    "    \"PreToolUse\": [\n" +
    "      {\n" +
    "        \"matcher\": \"Bash\",\n" +
    "        \"hooks\": [\n" +
    "          {\n" +
    "            \"type\": \"command\",\n" +
    "            \"command\": \"\\\"\${CLAUDE_PLUGIN_ROOT}/hooks/bash-guard\\\"\"\n" +
    "          }\n" +
    "        ]\n" +
    "      }\n" +
    "    ]\n" +
    "  }\n" +
    "}\n"

fun makeBlockedRun(): HookRun {
    return HookRun(
        code = 2,
        out = "",
        err = GUARD_REASON,
    )
}

fun makeAllowedRun(): HookRun {
    return HookRun(
        code = 0,
        out = "",
        err = "",
    )
}

// Запуск hooks/bash-guard репозитория с [input] на stdin — так хук получает вызов Bash от Claude Code.
fun makeGuardRun(input: String): HookRun {
    val hook = RepoRoot.path
        .resolve(/* other = */ "hooks/bash-guard")
        .toString()
    val process = ProcessBuilder(hook)
        .start()
    process.outputStream
        .bufferedWriter()
        .use { writer -> writer.write(input) }
    val out = process.inputStream
        .bufferedReader()
        .readText()
    val err = process.errorStream
        .bufferedReader()
        .readText()
    return HookRun(
        code = process.waitFor(),
        out = out,
        err = err,
    )
}
