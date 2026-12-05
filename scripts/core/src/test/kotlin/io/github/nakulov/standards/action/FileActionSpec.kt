package io.github.nakulov.standards.action

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.case
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.withGivens
import io.kotest.core.spec.style.BehaviorSpec

class FileActionSpec : BehaviorSpec({
    shouldReturnTest(expected = WRITE_DESCRIPTION) {
        makeEditorconfigWrite().describe()
    }

    shouldReturnTest(expected = WRITE_REPORT) {
        makeEditorconfigWrite().report()
    }

    withGivens(
        nameFn = { case -> "ссылка, на месте обёртка: ${case.arg1.isReplacingWrapper}" },
        case(arg1 = makeNewLink(), arg2 = NEW_LINK_DESCRIPTION),
        case(arg1 = makeWrapperLink(), arg2 = WRAPPER_LINK_DESCRIPTION),
    ) { link, expected ->
        shouldReturnTest(expected) {
            link.describe()
        }
    }

    withGivens(
        nameFn = { case -> "ссылка поставлена, на месте была обёртка: ${case.arg1.isReplacingWrapper}" },
        case(arg1 = makeNewLink(), arg2 = NEW_LINK_REPORT),
        case(arg1 = makeWrapperLink(), arg2 = WRAPPER_LINK_REPORT),
    ) { link, expected ->
        shouldReturnTest(expected) {
            link.report()
        }
    }

    shouldReturnTest(expected = false, options = TestOptions(name = "запись файла не удаляет")) {
        makeEditorconfigWrite().isDestructive
    }

    shouldReturnTest(expected = false, options = TestOptions(name = "ссылка не удаляет")) {
        makeWrapperLink().isDestructive
    }

    withGivens(
        nameFn = { case -> "строка вместо выполнения: ${case.arg1}" },
        case(arg1 = FileAction.AddMarketplace, arg2 = ADD_MARKETPLACE_DESCRIPTION),
        case(arg1 = makeDirectoryMarketplaceReplace(), arg2 = REPLACE_MARKETPLACE_DESCRIPTION),
        case(arg1 = FileAction.EnablePlugin, arg2 = ENABLE_PLUGIN_DESCRIPTION),
        case(arg1 = makeTaskAllow(), arg2 = ADD_ALLOW_DESCRIPTION),
        case(arg1 = makePlanDelete(), arg2 = FILE_DELETE_DESCRIPTION),
        case(arg1 = makeIncludedCopy(), arg2 = COPY_FILES_DESCRIPTION),
    ) { action, expected ->
        shouldReturnTest(expected) {
            action.describe()
        }
    }

    withGivens(
        nameFn = { case -> "строка после выполнения: ${case.arg1}" },
        case(arg1 = FileAction.AddMarketplace, arg2 = ADD_MARKETPLACE_REPORT),
        case(arg1 = makeDirectoryMarketplaceReplace(), arg2 = REPLACE_MARKETPLACE_REPORT),
        case(arg1 = FileAction.EnablePlugin, arg2 = ENABLE_PLUGIN_REPORT),
        case(arg1 = makeTaskAllow(), arg2 = ADD_ALLOW_REPORT),
        case(arg1 = makePlanDelete(), arg2 = FILE_DELETE_REPORT),
        case(arg1 = makeIncludedCopy(), arg2 = COPY_FILES_REPORT),
    ) { action, expected ->
        shouldReturnTest(expected) {
            action.report()
        }
    }

    withGivens(
        nameFn = { case -> "удаляющее: ${case.arg1}" },
        case(arg1 = FileAction.AddMarketplace, arg2 = false),
        case(arg1 = makeDirectoryMarketplaceReplace(), arg2 = true),
        case(arg1 = FileAction.EnablePlugin, arg2 = false),
        case(arg1 = makeTaskAllow(), arg2 = false),
        case(arg1 = makePlanDelete(), arg2 = false),
        case(arg1 = makeIncludedCopy(), arg2 = false),
    ) { action, expected ->
        shouldReturnTest(expected) {
            action.isDestructive
        }
    }
})
