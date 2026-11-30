package org.codeforgelabs.pdfworkspace

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.system.ErrnoException
import android.system.Os
import android.system.OsConstants
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import org.codeforgelabs.pdfworkspace.core.pdf.SyntheticPdfGenerator
import org.codeforgelabs.pdfworkspace.feature.workspace.reader.ReaderViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.file.Files

@RunWith(AndroidJUnit4::class)
class WorkspaceRecreationTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @Test
    fun fiftyTabsSwitchCloseAndRestoreWithOnlyTheActiveFixtureOpen() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val directory = Files.createTempDirectory(context.cacheDir.toPath(), "tab-stress-").toFile()
        val files = List(50) { index -> File(directory, "Tab-${index + 1}.pdf") }
        val tabRole = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        val pageCounts = files.indices.map { 2 + it % 3 }
        try {
            files.forEachIndexed { index, file ->
                SyntheticPdfGenerator.createSyntheticPdf(file, pageCount = pageCounts[index])
            }
            val share = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                setClass(context, MainActivity::class.java)
                type = "application/pdf"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(files.map(Uri::fromFile)))
            }
            ActivityScenario.launch<MainActivity>(share).use { scenario ->
                waitFor(tabRole and hasText(files.last().name) and isSelected())
                compose.onAllNodes(tabRole).assertCountEquals(50)

                for (index in files.indices.reversed()) {
                    val file = files[index]
                    val tab = tabRole and hasText(file.name)
                    if (index != files.lastIndex) compose.onNode(tab).performScrollTo().performClick()
                    awaitActiveTab(tab, page = 1, count = pageCounts[index])
                    assertOnlyFixtureOpen(directory, file)
                    if (index == 0 || index == 25) {
                        jumpToPage(2)
                        awaitActiveTab(tab, page = 2, count = pageCounts[index])
                        compose.onNodeWithText("+").performClick()
                        compose.onNodeWithText("125%").assertIsDisplayed()
                    }
                }

                val firstPage = checkNotNull(visibleBitmap(scenario, page = 2))
                compose.onNodeWithContentDescription("Close ${files[10].name}").performScrollTo().performClick()
                compose.onAllNodes(tabRole).assertCountEquals(49)
                compose.onNode(tabRole and hasText(files[10].name)).assertDoesNotExist()
                assertSame(firstPage, visibleBitmap(scenario, page = 2))
                assertOnlyFixtureOpen(directory, files.first())

                val middleTab = tabRole and hasText(files[25].name)
                compose.onNode(middleTab).performScrollTo().performClick()
                awaitActiveTab(middleTab, page = 2, count = pageCounts[25])
                compose.onNodeWithText("125%").assertIsDisplayed()
                compose.onNodeWithContentDescription("Close ${files[25].name}").performScrollTo().performClick()
                val nextTab = tabRole and hasText(files[26].name)
                awaitActiveTab(nextTab, page = 1, count = pageCounts[26])

                scenario.recreate()

                awaitActiveTab(nextTab, page = 1, count = pageCounts[26])
                compose.onAllNodes(tabRole).assertCountEquals(48)
                compose.onNode(middleTab).assertDoesNotExist()
                compose.onNode(tabRole and hasText(files[10].name)).assertDoesNotExist()
                assertOnlyFixtureOpen(directory, files[26])

                val firstTab = tabRole and hasText(files.first().name)
                compose.onNode(firstTab).performScrollTo().performClick()
                awaitActiveTab(firstTab, page = 2, count = pageCounts.first())
                compose.onNodeWithText("125%").assertIsDisplayed()
                assertOnlyFixtureOpen(directory, files.first())
            }
        } finally {
            files.forEach { it.delete() }
            directory.delete()
        }
    }

    private fun awaitActiveTab(tab: SemanticsMatcher, page: Int, count: Int) {
        waitFor(tab and isSelected())
        waitFor(hasText("Page $page of $count"))
        waitFor(hasContentDescription("PDF page $page"))
    }

    private fun visibleBitmap(scenario: ActivityScenario<MainActivity>, page: Int): Bitmap? {
        var bitmap: Bitmap? = null
        scenario.onActivity { activity ->
            val reader = ViewModelProvider(activity)[ReaderViewModel::class.java]
            bitmap = reader.uiState.value?.visiblePages?.get(page - 1)
        }
        return bitmap
    }

    private fun assertOnlyFixtureOpen(directory: File, activeFile: File) {
        val descriptorDirectory = File("/proc/self/fd")
        val fixturePrefix = directory.canonicalPath + File.separator
        val openFixtures = checkNotNull(descriptorDirectory.list()).mapNotNull { descriptor ->
            try {
                Os.readlink(File(descriptorDirectory, descriptor).path).takeIf { it.startsWith(fixturePrefix) }
            } catch (failure: ErrnoException) {
                if (failure.errno != OsConstants.ENOENT) throw failure
                null
            }
        }.toSet()
        assertEquals(setOf(activeFile.canonicalPath), openFixtures)
    }

    @Test
    fun recreatingAnExternalShareKeepsTheSelectedTabAndClosedTabsStayClosed() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val first = File.createTempFile("first-", ".pdf", context.cacheDir)
        val second = File.createTempFile("second-", ".pdf", context.cacheDir)
        try {
            SyntheticPdfGenerator.createSyntheticPdf(first, pageCount = 8)
            SyntheticPdfGenerator.createSyntheticPdf(second, pageCount = 3)
            val share = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                setClass(context, MainActivity::class.java)
                type = "application/pdf"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, arrayListOf(Uri.fromFile(first), Uri.fromFile(second)))
            }
            ActivityScenario.launch<MainActivity>(share).use { scenario ->
                waitFor(hasText("Page 1 of 3"))
                compose.onAllNodesWithText(first.name).onFirst().performClick()
                waitFor(hasText("Page 1 of 8"))
                jumpToPage(4)
                waitFor(hasText("Page 4 of 8"))
                compose.onNodeWithText("Return").performClick()
                waitFor(hasText("Page 1 of 8"))
                jumpToPage(4)
                waitFor(hasText("Page 4 of 8"))
                jumpToPage(1)
                waitFor(hasText("Page 1 of 8"))
                jumpToPage(4)
                waitFor(hasText("Page 4 of 8"))
                compose.onNodeWithText("+").performClick()
                compose.onNodeWithText("+").performClick()
                compose.onNodeWithText("150%").assertIsDisplayed()

                scenario.recreate()

                waitFor(hasText("Page 4 of 8"))
                compose.onNode(hasText(first.name) and isSelected()).assertIsDisplayed()
                compose.onNodeWithText("Page 4 of 8").assertIsDisplayed()
                compose.onNodeWithText("150%").assertIsDisplayed()

                compose.onNodeWithContentDescription("Close ${second.name}").performScrollTo().performClick()
                scenario.recreate()

                waitFor(hasText("Page 4 of 8"))
                compose.onNodeWithText(second.name).assertDoesNotExist()
                compose.onNode(hasText(first.name) and isSelected()).assertIsDisplayed()
                compose.onNodeWithText("Page 4 of 8").assertIsDisplayed()
                compose.onNodeWithText("150%").assertIsDisplayed()
            }
        } finally {
            first.delete()
            second.delete()
        }
    }

    @SdkSuppress(minSdkVersion = 35)
    @Test
    fun embeddedPdfLinkJumpsAndReturnRestoresSourceAfterRecreation() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = File.createTempFile("linked-", ".pdf", context.cacheDir)
        try {
            writeLinkedPdf(file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setClass(context, MainActivity::class.java)
                setDataAndType(Uri.fromFile(file), "application/pdf")
            }
            ActivityScenario.launch<MainActivity>(intent).use { scenario ->
                val link = "Jump to page 3"
                waitFor(hasContentDescription(link))
                val firstPage = compose.onNodeWithContentDescription("PDF page 1")
                firstPage.performTouchInput { click(Offset(width * 0.25f, height * 0.6f)) }
                compose.onNodeWithText("Return").assertDoesNotExist()
                firstPage.performTouchInput { click(Offset(width * 0.25f, height * 0.25f)) }
                waitFor(hasText("Page 3 of 3"))
                compose.onNodeWithText("Return").performClick()
                waitFor(hasText("Page 1 of 3"))
                waitFor(hasContentDescription(link))
                compose.onNodeWithText("+").performClick()
                waitForVisibleText("125%")
                compose.onNodeWithText("+").performClick()
                waitForVisibleText("150%")
                compose.onNodeWithContentDescription(link).performClick()
                waitFor(hasText("Page 3 of 3"))
                waitForVisibleText("100%")
                compose.onNodeWithText("+").performClick()
                waitForVisibleText("125%")

                scenario.recreate()

                waitFor(hasText("Page 3 of 3"))
                waitForVisibleText("125%")
                compose.onNodeWithText("Return").performClick()
                waitFor(hasText("Page 1 of 3"))
                waitForVisibleText("150%")
                compose.onNodeWithText("Return").assertDoesNotExist()
            }
        } finally {
            file.delete()
        }
    }

    private fun writeLinkedPdf(file: File) {
        val page = "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 400 600]"
        val text = "BT /F1 14 Tf 45 445 Td (Jump to page 3) Tj ET\n"
        val objects = listOf(
            "<< /Type /Catalog /Pages 2 0 R >>",
            "<< /Type /Pages /Count 3 /Kids [3 0 R 4 0 R 5 0 R] >>",
            "$page /Annots [6 0 R] /Contents 7 0 R /Resources << /Font << /F1 8 0 R >> >> >>",
            "$page >>",
            "$page >>",
            "<< /Type /Annot /Subtype /Link /Rect [40 420 160 480] /A << /S /GoTo /D [5 0 R /XYZ 0 600 1] >> >>",
            "<< /Length ${text.length} >>\nstream\n${text}endstream",
            "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",
        )
        val pdf = StringBuilder("%PDF-1.4\n")
        val offsets = objects.mapIndexed { index, content ->
            pdf.length.also { pdf.append("${index + 1} 0 obj\n$content\nendobj\n") }
        }
        val xref = pdf.length
        pdf.append("xref\n0 ${objects.size + 1}\n0000000000 65535 f \n")
        offsets.forEach { pdf.append(it.toString().padStart(10, '0')).append(" 00000 n \n") }
        pdf.append("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$xref\n%%EOF\n")
        file.writeText(pdf.toString(), Charsets.US_ASCII)
    }

    private fun jumpToPage(page: Int) {
        compose.onNodeWithText("Go").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement(page.toString())
        compose.onAllNodesWithText("Go").onLast().performClick()
    }

    private fun waitForVisibleText(text: String) {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onNodeWithText(text).isDisplayed()
        }
    }

    private fun waitFor(matcher: SemanticsMatcher) {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
