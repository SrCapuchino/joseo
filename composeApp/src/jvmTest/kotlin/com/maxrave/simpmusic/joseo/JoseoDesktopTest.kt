/*
 * SimpMusic - https://github.com/maxrave-dev/SimpMusic
 * Copyright (C) 2023-present maxrave-dev and contributors
 *
 * Licensed under the GNU General Public License v3.0 with additional terms
 * under section 7 (see the LICENSE file). In short:
 * - Do not use this code in closed-source or non-GPL software. Any software
 *   that includes it and is distributed must be released, with its full
 *   source code, under the GPL v3.
 * - Keep this notice intact and show "Based on SimpMusic by maxrave-dev"
 *   in the app's About or Credits screen.
 * - Give modified versions a different name, application ID and icon, and do
 *   not use the SimpMusic name or logo.
 * - Do not use this code to train, fine-tune or evaluate AI models.
 *
 * Violations will be reported, including DMCA takedown notices to the
 * hosting service or app store.
 */


// Added for Joseo

package com.maxrave.simpmusic.joseo

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.unit.dp
import com.maxrave.simpmusic.viewModel.UIEvent
import org.junit.Test
import java.io.File
import javax.swing.JPanel
import kotlin.io.path.createTempDirectory
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import java.awt.event.KeyEvent as AwtKey

@OptIn(InternalComposeUiApi::class)
class JoseoDesktopTest {
    private val panel = JPanel()

    /** A key as the window hears it: whoever has the focus first, then the shortcuts. */
    private fun ImageComposeScene.press(
        key: Key,
        character: Char? = null,
        ctrl: Boolean = false,
    ): List<UIEvent> {
        val sent = mutableListOf<UIEvent>()
        // Fields tell a typed character by the system's own event, so each one carries it.
        fun event(
            key: Key,
            type: KeyEventType,
            id: Int,
        ) = KeyEvent(
            key = key,
            type = type,
            codePoint = character?.code ?: 0,
            isCtrlPressed = ctrl,
            nativeEvent = AwtKey(panel, id, 0L, 0, if (id == AwtKey.KEY_TYPED) AwtKey.VK_UNDEFINED else key.nativeKeyCode, character ?: AwtKey.CHAR_UNDEFINED),
        )
        listOfNotNull(
            event(key, KeyEventType.KeyDown, AwtKey.KEY_PRESSED),
            character?.let { event(Key.Unknown, KeyEventType.Unknown, AwtKey.KEY_TYPED) },
            event(key, KeyEventType.KeyUp, AwtKey.KEY_RELEASED),
        ).forEach { event -> if (!sendKeyEvent(event)) JoseoDesktop.shortcut(event) { sent += it } }
        render()
        return sent
    }

    @Test
    fun spacePlaysUnlessSomeoneIsTypingOrOnAButton() {
        val page = FocusRequester()
        val field = FocusRequester()
        val button = FocusRequester()
        var text by mutableStateOf("")
        var clicks = 0
        val scene =
            ImageComposeScene(200, 200) {
                Column {
                    Box(Modifier.size(20.dp).focusRequester(page).focusable())
                    BasicTextField(text, { text = it }, Modifier.focusRequester(field))
                    Box(Modifier.size(20.dp).focusRequester(button).clickable { clicks++ })
                }
            }
        scene.render()
        page.requestFocus()
        assertEquals(listOf<UIEvent>(UIEvent.PlayPause), scene.press(Key.Spacebar, ' '))
        assertEquals(listOf<UIEvent>(UIEvent.Next), scene.press(Key.DirectionRight, ctrl = true))
        assertEquals(emptyList(), scene.press(Key.DirectionRight))
        field.requestFocus()
        assertEquals(emptyList(), scene.press(Key.Spacebar, ' '))
        assertEquals(emptyList(), scene.press(Key.A, 'a'))
        assertEquals(" a", text)
        button.requestFocus()
        assertEquals(emptyList(), scene.press(Key.Spacebar, ' '))
        assertEquals(1, clicks)
        scene.close()
    }

    @Test
    fun aDoubleClickedPlaylistIsFound() {
        val folder = createTempDirectory("joseo").toFile()
        val file = File(folder, "Mi música ñ.joseo").apply { writeText("{}") }
        assertEquals(file.toURI().toString(), JoseoDesktop.fileLink(arrayOf("--x", file.path)))
        assertNull(JoseoDesktop.fileLink(arrayOf(File(folder, "no.joseo").path, "simpmusic://library")))
        folder.deleteRecursively()
    }

    @Test
    fun aNewerCopyOnDiskIsNoticed() {
        val folder = createTempDirectory("joseo ñ").toFile()
        val program = File(folder, "Joseo.exe").path
        assertEquals(0L, installedBuild(program))
        File(folder, "app").mkdirs()
        File(folder, "app/Joseo.cfg").writeText("[JavaOptions]\r\njava-options=-Djpackage.app-version=1.2.3\r\njava-options=-Djoseo.build=29967442\r\n")
        assertEquals(29967442L, installedBuild(program))
        assertTrue("msiexec" !in updateScript(null) && "JOSEO_PROGRAM" in updateScript(null))
        folder.deleteRecursively()
    }

    /** The real script, with a stand-in for msiexec and for the program it opens again. */
    @Test
    fun theUpdateInstallsAndOpensTheProgramAgain() {
        if (!System.getProperty("os.name").startsWith("Windows")) return
        val folder = createTempDirectory("joseo ñ").toFile()
        val installed = File(folder, "installed.txt")
        val opened = File(folder, "opened.txt")
        val fake = File(folder, "fake.cmd").apply { writeText("@echo %* > installed.txt\r\n@exit\r\n") }
        val program = File(folder, "Joseo app.cmd").apply { writeText("@if exist installed.txt echo ok > opened.txt\r\n@exit\r\n") }
        val script = updateScript("joseo-1.msi").replace("msiexec.exe", "/b cmd /c .\\${fake.name}").replace("start \"\" \"%", "start \"\" /b \"%").replace("-n 4", "-n 1")
        File(folder, "update.cmd").writeText(script)
        ProcessBuilder("cmd.exe", "/c", ".\\update.cmd")
            .directory(folder)
            .apply { environment()["JOSEO_PROGRAM"] = program.path }
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start()
            .waitFor()
        repeat(50) { if (!opened.exists()) Thread.sleep(100) }
        assertTrue(installed.readText().contains("/i \"joseo-1.msi\" /passive /norestart"))
        assertTrue(opened.exists())
        folder.deleteRecursively()
    }
}
