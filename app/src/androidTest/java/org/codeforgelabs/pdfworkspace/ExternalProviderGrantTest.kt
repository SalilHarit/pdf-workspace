package org.codeforgelabs.pdfworkspace

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.core.os.bundleOf
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExternalProviderGrantTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    @After
    fun releasePersistedFixtureGrant() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.contentResolver.persistedUriPermissions
            .filter { it.uri == SyntheticPdfProvider.FIXTURE_URI && it.isReadPermission }
            .forEach {
                context.contentResolver.releasePersistableUriPermission(
                    it.uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
        val providerContext = InstrumentationRegistry.getInstrumentation().context
        providerContext.contentResolver.call(
            SyntheticPdfProvider.FIXTURE_URI,
            SyntheticPdfProvider.REVOKE_READ_GRANT,
            SyntheticPdfProvider.FIXTURE_URI.toString(),
            Bundle.EMPTY,
        )
    }

    @Test
    fun temporaryProviderGrantWorksAcrossRecreationAndReportsRevocation() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        grantProviderReadToSender(persistable = false)
        val launchIntent = Intent(Intent.ACTION_VIEW, SyntheticPdfProvider.FIXTURE_URI).apply {
            setClass(context, MainActivity::class.java)
            setDataAndType(SyntheticPdfProvider.FIXTURE_URI, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val scenario = ActivityScenario.launch<MainActivity>(launchIntent)
        try {
            waitFor(hasText("Page 1 of 3"))
            scenario.recreate()
            waitFor(hasText("Page 1 of 3"))

            val providerContext = InstrumentationRegistry.getInstrumentation().context
            val revokeResult = providerContext.contentResolver.call(
                SyntheticPdfProvider.FIXTURE_URI,
                SyntheticPdfProvider.REVOKE_READ_GRANT,
                SyntheticPdfProvider.FIXTURE_URI.toString(),
                Bundle.EMPTY,
            )
            assertTrue("The synthetic provider should acknowledge grant revocation.", revokeResult != null)
        } finally {
            scenario.close()
        }

        val launchWithoutGrant = Intent(Intent.ACTION_VIEW, SyntheticPdfProvider.FIXTURE_URI).apply {
            setClass(context, MainActivity::class.java)
            setDataAndType(SyntheticPdfProvider.FIXTURE_URI, "application/pdf")
        }
        ActivityScenario.launch<MainActivity>(launchWithoutGrant).use {
            waitFor(hasText("Access was lost. Go back and restore folder access."))
        }
    }

    @Test
    fun persistableProviderGrantIsRetainedByTheApp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        grantProviderReadToSender(persistable = true)
        val launchIntent = Intent(Intent.ACTION_VIEW, SyntheticPdfProvider.FIXTURE_URI).apply {
            setClass(context, MainActivity::class.java)
            setDataAndType(SyntheticPdfProvider.FIXTURE_URI, "application/pdf")
            addFlags(
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION,
            )
        }

        ActivityScenario.launch<MainActivity>(launchIntent).use { scenario ->
            waitFor(hasText("Page 1 of 3"))
            var retained = false
            scenario.onActivity { activity ->
                retained = activity.contentResolver.persistedUriPermissions.any {
                    it.uri == SyntheticPdfProvider.FIXTURE_URI && it.isReadPermission
                }
            }
            assertTrue("The app should persist the provider's advertised read grant.", retained)
            scenario.recreate()
            waitFor(hasText("Page 1 of 3"))
        }
    }

    @Test
    fun failedPersistableGrantRetentionShowsTemporaryAccessWarning() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        grantProviderReadToSender(persistable = false)
        val launchIntent =
            Intent(Intent.ACTION_VIEW, SyntheticPdfProvider.FIXTURE_URI).apply {
                setClass(context, MainActivity::class.java)
                setDataAndType(SyntheticPdfProvider.FIXTURE_URI, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

        ActivityScenario.launch<MainActivity>(launchIntent).use { scenario ->
            waitFor(hasText("Page 1 of 3"))
            val warning = context.getString(R.string.external_pdf_access_temporary)
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val warningEvent =
                instrumentation.uiAutomation.executeAndWaitForEvent(
                    {
                        scenario.onActivity { activity ->
                            val persistableRequest =
                                Intent(
                                    Intent.ACTION_VIEW,
                                    SyntheticPdfProvider.FIXTURE_URI,
                                ).apply {
                                    setClass(context, MainActivity::class.java)
                                    setDataAndType(SyntheticPdfProvider.FIXTURE_URI, "application/pdf")
                                    addFlags(
                                        Intent.FLAG_GRANT_READ_URI_PERMISSION or
                                            Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION,
                                    )
                                }
                            instrumentation.callActivityOnNewIntent(activity, persistableRequest)
                            assertTrue(
                                "A temporary-only provider grant must not be persisted.",
                                activity.contentResolver.persistedUriPermissions.none {
                                    it.uri == SyntheticPdfProvider.FIXTURE_URI && it.isReadPermission
                                },
                            )
                        }
                    },
                    { event ->
                        event.eventType == AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED &&
                            event.text.any { it.toString() == warning }
                    },
                    5_000,
                )
            assertTrue(
                "The failed grant retention should produce the temporary-access warning.",
                warningEvent.text.any { it.toString() == warning },
            )
        }
    }

    @Test
    fun syntheticProviderActionSendDeliversReadGrant() {
        grantProviderReadToSender(persistable = false)
        ActivityScenario.launch<MainActivity>(createShareIntent(Intent.ACTION_SEND)).use {
            waitFor(hasText("Page 1 of 3"))
        }
    }

    @Test
    fun syntheticProviderActionSendMultipleDeliversAndDeduplicatesReadGrant() {
        grantProviderReadToSender(persistable = false)
        ActivityScenario.launch<MainActivity>(createShareIntent(Intent.ACTION_SEND_MULTIPLE)).use {
            waitFor(hasText("Page 1 of 3"))
            assertEquals(
                "Duplicate URIs from ClipData and EXTRA_STREAM should create one tab.",
                1,
                compose.onAllNodesWithContentDescription(
                    "Close ${SyntheticPdfProvider.FIXTURE_NAME}",
                ).fetchSemanticsNodes().size,
            )
        }
    }

    private fun createShareIntent(action: String): Intent {
        val context = ApplicationProvider.getApplicationContext<Context>()
        return Intent(action).apply {
            setClass(context, MainActivity::class.java)
            type = "application/pdf"
            clipData = ClipData.newRawUri(
                SyntheticPdfProvider.FIXTURE_NAME,
                SyntheticPdfProvider.FIXTURE_URI,
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (action == Intent.ACTION_SEND) {
                putExtra(Intent.EXTRA_STREAM, SyntheticPdfProvider.FIXTURE_URI)
            } else {
                putParcelableArrayListExtra(
                    Intent.EXTRA_STREAM,
                    arrayListOf(SyntheticPdfProvider.FIXTURE_URI, SyntheticPdfProvider.FIXTURE_URI),
                )
            }
        }
    }

    private fun waitFor(matcher: SemanticsMatcher) {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun grantProviderReadToSender(persistable: Boolean) {
        val instrumentationContext = InstrumentationRegistry.getInstrumentation().context
        val targetContext = ApplicationProvider.getApplicationContext<Context>()
        val result = instrumentationContext.contentResolver.call(
            SyntheticPdfProvider.FIXTURE_URI,
            SyntheticPdfProvider.GRANT_READ_TO_SENDER,
            targetContext.packageName,
            bundleOf("persistable" to persistable),
        )
        assertTrue("The synthetic provider should grant the test sender access.", result != null)
    }
}
