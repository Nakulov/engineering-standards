package io.github.nakulov.standards.task.cli

import com.google.common.jimfs.Configuration
import com.google.common.jimfs.Jimfs
import io.github.nakulov.kotestkit.shouldReturnTest
import io.kotest.core.spec.style.BehaviorSpec

class LaunchSpec : BehaviorSpec({
    val fileSystem = Jimfs.newFileSystem(Configuration.unix())

    shouldReturnTest(expected = makeScratchDirectory(fileSystem)) {
        makeLaunch(fileSystem).getScratchDirectory()
    }
})
