package io.github.nakulov.standards.task.install

import io.github.nakulov.kotestkit.TestOptions
import io.github.nakulov.kotestkit.shouldReturnTest
import io.github.nakulov.kotestkit.shouldThrowWithMessageTest
import io.github.nakulov.standards.task.cli.TaskError
import io.kotest.core.spec.style.BehaviorSpec

class UrlDownloadSpec : BehaviorSpec({
    val download = UrlDownload()

    shouldReturnTest(makeSampleBytes(), options = TestOptions(name = "файл есть — содержимое")) {
        download.read(makeSampleUrl(), DOWNLOAD_TOKEN)
    }

    shouldReturnTest(expected = null, options = TestOptions(name = "файла нет — null")) {
        download.read(MISSING_URL, DOWNLOAD_TOKEN)
    }

    shouldThrowWithMessageTest<TaskError.Failure>(NO_ACCESS_MESSAGE) {
        download.read(makeBrokenArchiveUrl(), DOWNLOAD_TOKEN)
    }
})
