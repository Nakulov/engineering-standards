package io.github.nakulov.standards.task.fact

import io.github.nakulov.standards.action.StatusOption
import io.github.nakulov.standards.setup.BoardFacts
import io.github.nakulov.standards.setup.BoardTemplate
import io.github.nakulov.standards.setup.LinkedBoard
import io.github.nakulov.standards.setup.OwnerBoard
import io.github.nakulov.standards.setup.StatusField

const val BOARD_FACTS_TEMPLATE_PATH = "/install/templates/github/board.yml"
const val BOARD_FACTS_TEMPLATE_TEXT = "owner: owner\nnumber: 12\n"
const val BOARD_FACTS_NO_TEMPLATE_MESSAGE = "templates/github/board.yml: нет в установке task — переустановите"
const val BOARD_FACTS_UNREADABLE_MESSAGE = "/install/templates/github/board.yml: не прочитан — проверьте права"
const val BOARD_FACTS_MISSING_TEMPLATE_MESSAGE = "доска-шаблон owner/12 из templates/github/board.yml не найдена " +
    "или недоступна"
const val BOARD_FACTS_URL = "https://github.com/users/owner/projects/7"
const val BOARD_FACTS_REPOSITORY_ID = "R_1"
const val BOARD_FACTS_OWNER_ID = "U_1"
const val BOARD_FACTS_REPOSITORY_NAME = "my-service"
const val BOARD_FACTS_BOARD_ID = "PVT_7"
const val BOARD_FACTS_ITEM_CLOSED = "Item closed"
const val BOARD_FACTS_REPOSITORY_QUERY = "query(\$owner:String!,\$name:String!,\$endCursor:String){" +
    "repository(owner:\$owner,name:\$name){id name owner{id} projectsV2(first:20,after:\$endCursor){nodes{id url " +
    "field(name:\"Status\"){... on ProjectV2SingleSelectField{id options{id name color description}}} " +
    "workflows(first:50){nodes{name enabled}}} pageInfo{hasNextPage endCursor}}}}"
const val BOARD_FACTS_TEMPLATE_QUERY = "query(\$owner:String!,\$number:Int!){repositoryOwner(login:\$owner){" +
    "... on ProjectV2Owner{projectV2(number:\$number){id workflows(first:50){nodes{name enabled}}}}}}"
const val BOARD_FACTS_OWNER_QUERY = "query(\$owner:String!,\$endCursor:String){repositoryOwner(login:\$owner){" +
    "... on ProjectV2Owner{projectsV2(first:50,after:\$endCursor){nodes{id title url items{totalCount} " +
    "repositories{totalCount}} pageInfo{hasNextPage endCursor}}}}}"

// Две страницы: доска с полем Status, доска с полем не одиночного выбора ({}), доска без поля (null).
const val BOARD_FACTS_LINKED_PAGES = "[" +
    "{\"data\":{\"repository\":{\"id\":\"R_1\",\"name\":\"my-service\",\"owner\":{\"id\":\"U_1\"}," +
    "\"projectsV2\":{\"nodes\":[{\"id\":\"PVT_7\",\"url\":\"$BOARD_FACTS_URL\",\"field\":{\"id\":\"PVTSSF_1\"," +
    "\"options\":[{\"id\":\"o1\",\"name\":\"Backlog\",\"color\":\"BLUE\",\"description\":\"Ещё не взята\"}]}," +
    "\"workflows\":{\"nodes\":[{\"name\":\"Item closed\",\"enabled\":true}," +
    "{\"name\":\"Auto-archive items\",\"enabled\":false}]}}]}}}}," +
    "{\"data\":{\"repository\":{\"id\":\"R_1\",\"name\":\"my-service\",\"owner\":{\"id\":\"U_1\"}," +
    "\"projectsV2\":{\"nodes\":[" +
    "{\"id\":\"PVT_8\",\"url\":\"https://github.com/users/owner/projects/8\",\"field\":{}," +
    "\"workflows\":{\"nodes\":[]}}," +
    "{\"id\":\"PVT_9\",\"url\":\"https://github.com/users/owner/projects/9\",\"field\":null," +
    "\"workflows\":{\"nodes\":[]}}]}}}}" +
    "]"
const val BOARD_FACTS_NO_LINKED_PAGES = "[{\"data\":{\"repository\":{\"id\":\"R_1\",\"name\":\"my-service\"," +
    "\"owner\":{\"id\":\"U_1\"},\"projectsV2\":{\"nodes\":[]}}}}]"
const val BOARD_FACTS_TEMPLATE = "{\"data\":{\"repositoryOwner\":{\"projectV2\":{\"id\":\"PVT_template\"," +
    "\"workflows\":{\"nodes\":[{\"name\":\"Item closed\",\"enabled\":true}," +
    "{\"name\":\"Auto-archive items\",\"enabled\":false}]}}}}}"
const val BOARD_FACTS_MISSING_TEMPLATE = "{\"data\":{\"repositoryOwner\":{\"projectV2\":null}}}"

// Владельца из `board.yml` нет: опечатка в `owner` или нет доступа.
const val BOARD_FACTS_MISSING_OWNER = "{\"data\":{\"repositoryOwner\":null}}"
const val BOARD_FACTS_OWNER_PAGES = "[{\"data\":{\"repositoryOwner\":{\"projectsV2\":{\"nodes\":[" +
    "{\"id\":\"PVT_7\",\"title\":\"my-service\",\"url\":\"$BOARD_FACTS_URL\",\"items\":{\"totalCount\":0}," +
    "\"repositories\":{\"totalCount\":0}}]}}}}]"
const val BOARD_FACTS_BROKEN_PAGES = "[{\"data\":{}}]"
const val BOARD_FACTS_GH_FAILURE = "gh: HTTP 502"

// Доски владельца на двух страницах: свободная копия, затем доска с карточками, связанная с репозиторием.
const val BOARD_FACTS_OWNER_TWO_PAGES = "[" +
    "{\"data\":{\"repositoryOwner\":{\"projectsV2\":{\"nodes\":[" +
    "{\"id\":\"PVT_7\",\"title\":\"my-service\",\"url\":\"$BOARD_FACTS_URL\",\"items\":{\"totalCount\":0}," +
    "\"repositories\":{\"totalCount\":0}}]}}}}," +
    "{\"data\":{\"repositoryOwner\":{\"projectsV2\":{\"nodes\":[" +
    "{\"id\":\"PVT_10\",\"title\":\"other-service\",\"url\":\"https://github.com/users/owner/projects/10\"," +
    "\"items\":{\"totalCount\":3},\"repositories\":{\"totalCount\":1}}]}}}}" +
    "]"
const val BOARD_FACTS_NO_OWNER_PAGES = "[$BOARD_FACTS_MISSING_OWNER]"

fun makeRepositoryBoardsArgs(): List<String> {
    return listOf(
        "api",
        "graphql",
        "--paginate",
        "--slurp",
        "-f",
        "query=$BOARD_FACTS_REPOSITORY_QUERY",
        "-F",
        "owner={owner}",
        "-F",
        "name={repo}",
    )
}

fun makeBoardTemplateArgs(): List<String> {
    return listOf(
        "api",
        "graphql",
        "-f",
        "query=$BOARD_FACTS_TEMPLATE_QUERY",
        "-f",
        "owner=owner",
        "-F",
        "number=12",
    )
}

fun makeOwnerBoardsArgs(): List<String> {
    return listOf(
        "api",
        "graphql",
        "--paginate",
        "--slurp",
        "-f",
        "query=$BOARD_FACTS_OWNER_QUERY",
        "-F",
        "owner={owner}",
    )
}

fun makeLinkedBoardsFacts(): BoardFacts {
    return BoardFacts(
        repositoryId = BOARD_FACTS_REPOSITORY_ID,
        ownerId = BOARD_FACTS_OWNER_ID,
        repositoryName = BOARD_FACTS_REPOSITORY_NAME,
        linked = listOf(
            LinkedBoard(
                id = BOARD_FACTS_BOARD_ID,
                url = BOARD_FACTS_URL,
                enabledWorkflows = listOf(BOARD_FACTS_ITEM_CLOSED),
                statusField = StatusField(
                    id = "PVTSSF_1",
                    options = listOf(
                        StatusOption(
                            name = "Backlog",
                            color = "BLUE",
                            description = "Ещё не взята",
                            id = "o1",
                        ),
                    ),
                ),
            ),
            LinkedBoard(
                id = "PVT_8",
                url = "https://github.com/users/owner/projects/8",
                enabledWorkflows = emptyList(),
            ),
            LinkedBoard(
                id = "PVT_9",
                url = "https://github.com/users/owner/projects/9",
                enabledWorkflows = emptyList(),
            ),
        ),
        owned = emptyList(),
        template = makeFactsBoardTemplate(),
    )
}

fun makeFreshCopyOwnerFacts(): BoardFacts {
    return makeOwnerFacts(owned = listOf(makeFreshCopyBoard()))
}

fun makeTwoPagesOwnerFacts(): BoardFacts {
    return makeOwnerFacts(
        owned = listOf(
            makeFreshCopyBoard(),
            OwnerBoard(
                id = "PVT_10",
                title = "other-service",
                url = "https://github.com/users/owner/projects/10",
                itemCount = 3,
                linkedCount = 1,
            ),
        ),
    )
}

fun makeNoOwnerBoardsFacts(): BoardFacts {
    return makeOwnerFacts(owned = emptyList())
}

private fun makeFreshCopyBoard(): OwnerBoard {
    return OwnerBoard(
        id = BOARD_FACTS_BOARD_ID,
        title = BOARD_FACTS_REPOSITORY_NAME,
        url = BOARD_FACTS_URL,
        itemCount = 0,
        linkedCount = 0,
    )
}

private fun makeOwnerFacts(owned: List<OwnerBoard>): BoardFacts {
    return BoardFacts(
        repositoryId = BOARD_FACTS_REPOSITORY_ID,
        ownerId = BOARD_FACTS_OWNER_ID,
        repositoryName = BOARD_FACTS_REPOSITORY_NAME,
        linked = emptyList(),
        owned = owned,
        template = makeFactsBoardTemplate(),
    )
}

private fun makeFactsBoardTemplate(): BoardTemplate {
    return BoardTemplate(id = "PVT_template", enabledWorkflows = listOf(BOARD_FACTS_ITEM_CLOSED))
}
