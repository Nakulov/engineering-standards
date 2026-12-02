package io.github.nakulov.standards.task.git

import jakarta.inject.Inject

private const val BASE_KEY = "task-base"

/**
 * База ветки — long-ветка, от которой её начали (`task start --from`), и родство коммитов: куда открывать PR и слита
 * ли ветка.
 */
class GitBranchBase
@Inject constructor(
    private val command: GitCommand,
) {

    fun setBase(branch: String, base: String) {
        command.read(args = listOf("config", "branch.$branch.$BASE_KEY", base))
    }

    /** База ветки или `null` — тогда PR идёт в `dev`. */
    fun base(branch: String): String? {
        val result = command.execute(args = listOf("config", "--get", "branch.$branch.$BASE_KEY"))
        return result.out
            .trim()
            .takeIf { result.code == 0 }
    }

    fun isAncestor(ancestor: String, descendant: String): Boolean {
        return command.execute(args = listOf("merge-base", "--is-ancestor", ancestor, descendant)).code == 0
    }
}
