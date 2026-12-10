package io.github.nakulov.standards.repochecks

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

// Вне стандарта: спека проверяет не класс, а bash-хук `hooks/bash-guard` — запускает его процессом с JSON вызова
// Bash на stdin. Запуск — в BashGuardHookSpecData.
class BashGuardHookSpec : BehaviorSpec({
    withGivens(
        nameFn = { case -> "вход: ${case.arg1}" },
        case(arg1 = SED_INPLACE_INPUT, arg2 = makeBlockedRun()),
        case(arg1 = SED_EXTENDED_INPLACE_INPUT, arg2 = makeBlockedRun()),
        case(arg1 = SED_QUIET_INPLACE_INPUT, arg2 = makeBlockedRun()),
        case(arg1 = SED_LONG_INPLACE_INPUT, arg2 = makeBlockedRun()),
        case(arg1 = PERL_INPLACE_INPUT, arg2 = makeBlockedRun()),
        case(arg1 = APPEND_INPUT, arg2 = makeBlockedRun()),
        case(arg1 = HEREDOC_INPUT, arg2 = makeBlockedRun()),
        case(arg1 = SED_BACKUP_INPLACE_INPUT, arg2 = makeBlockedRun()),
        case(arg1 = SED_CHAINED_INPLACE_INPUT, arg2 = makeBlockedRun()),
        case(arg1 = PERL_BACKUP_INPLACE_INPUT, arg2 = makeBlockedRun()),
        case(arg1 = REDIRECT_INPUT, arg2 = makeBlockedRun()),
        case(arg1 = HEREDOC_ONLY_INPUT, arg2 = makeBlockedRun()),
        case(arg1 = STDERR_REDIRECT_INPUT, arg2 = makeBlockedRun()),
        case(arg1 = STDERR_THEN_REDIRECT_INPUT, arg2 = makeBlockedRun()),
        case(arg1 = ALL_OUTPUT_REDIRECT_INPUT, arg2 = makeBlockedRun()),
        case(arg1 = TEE_INPUT, arg2 = makeBlockedRun()),
        case(arg1 = TEE_APPEND_INPUT, arg2 = makeBlockedRun()),
        case(arg1 = SED_PRINT_INPUT, arg2 = makeAllowedRun()),
        case(arg1 = SED_QUIET_PRINT_INPUT, arg2 = makeAllowedRun()),
        case(arg1 = PERL_MODULE_INPUT, arg2 = makeAllowedRun()),
        case(arg1 = STDOUT_TO_STDERR_INPUT, arg2 = makeAllowedRun()),
        case(arg1 = STDERR_INPUT, arg2 = makeAllowedRun()),
        case(arg1 = STDERR_DEV_NULL_INPUT, arg2 = makeAllowedRun()),
        case(arg1 = DEV_NULL_INPUT, arg2 = makeAllowedRun()),
        case(arg1 = HERE_STRING_INPUT, arg2 = makeAllowedRun()),
        case(arg1 = GIT_LOG_INPUT, arg2 = makeAllowedRun()),
        case(arg1 = DESCRIPTION_INPUT, arg2 = makeAllowedRun()),
        case(arg1 = NOT_JSON_INPUT, arg2 = makeAllowedRun()),
        case(arg1 = "", arg2 = makeAllowedRun()),
    ) { input, expected ->
        shouldReturnTest(expected) {
            makeGuardRun(input)
        }
    }
    shouldReturnTest(HOOKS_JSON, options = TestOptions(name = "хук подключён к Bash в hooks/hooks.json")) {
        readHooksJson()
    }
})
