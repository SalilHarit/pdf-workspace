package org.codeforgelabs.pdfworkspace

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import org.codeforgelabs.pdfworkspace.core.database.DocumentMetadataRepository
import org.codeforgelabs.pdfworkspace.core.filesystem.AndroidSafTreeTraverser
import org.codeforgelabs.pdfworkspace.core.pdf.PdfPageRenderer
import org.codeforgelabs.pdfworkspace.feature.workspace.ExternalPdfIntentResolver
import org.codeforgelabs.pdfworkspace.feature.workspace.ExternalUriAccessPolicy
import org.codeforgelabs.pdfworkspace.feature.workspace.IntentCoordinator
import org.codeforgelabs.pdfworkspace.feature.workspace.WorkspaceTab
import org.codeforgelabs.pdfworkspace.feature.workspace.WorkspaceScreen
import org.codeforgelabs.pdfworkspace.feature.workspace.explorer.ExplorerRootRepository
import org.codeforgelabs.pdfworkspace.feature.workspace.explorer.ExplorerViewModel
import org.codeforgelabs.pdfworkspace.feature.workspace.reader.ReaderDocument
import org.codeforgelabs.pdfworkspace.feature.workspace.reader.ReaderViewModel
import org.codeforgelabs.pdfworkspace.ui.theme.PdfWorkspaceTheme

class MainActivity : ComponentActivity() {
    private lateinit var intentCoordinator: IntentCoordinator
    private var workspaceTabs by mutableStateOf<List<WorkspaceTab>>(emptyList())

    private val explorerViewModel by lazy {
        val app = application as PdfWorkspaceApplication
        val factory = viewModelFactory {
            initializer {
                ExplorerViewModel(
                    ExplorerRootRepository(app.database, app.contentResolver),
                    AndroidSafTreeTraverser(app.contentResolver),
                    DocumentMetadataRepository(app.database),
                    createSavedStateHandle(),
                )
            }
        }
        ViewModelProvider(this, factory)[ExplorerViewModel::class.java]
    }

    private val readerViewModel by lazy {
        val app = application as PdfWorkspaceApplication
        val factory = viewModelFactory {
            initializer {
                ReaderViewModel(
                    DocumentMetadataRepository(app.database),
                    PdfPageRenderer(app.contentResolver),
                    createSavedStateHandle(),
                )
            }
        }
        ViewModelProvider(this, factory)[ReaderViewModel::class.java]
    }

    private val chooseFolder = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            val uri = data?.data
            if (uri != null) explorerViewModel.registerRoot(uri, data.flags)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleExternalIntent(intent)
    }

    private fun handleExternalIntent(intent: Intent) {
        val clipUris = buildList {
            intent.clipData?.let { clip ->
                for (index in 0 until clip.itemCount) {
                    clip.getItemAt(index)?.uri?.let { uri ->
                        add(uri.toString() to intent.type)
                    }
                }
            }
        }
        val streamUris = intentStreamUris(intent).map { it.toString() to intent.type }
        val targets = ExternalPdfIntentResolver.resolveAll(
            action = intent.action,
            dataUri = intent.data?.toString(),
            dataMimeType = intent.type,
            clipUris = clipUris,
            streamUris = streamUris,
        )
        if (targets.isEmpty()) return

        var grantRetentionFailed = false
        if (ExternalUriAccessPolicy.shouldPersistReadGrant(intent.flags)) {
            targets.forEach { target ->
                try {
                    contentResolver.takePersistableUriPermission(
                        Uri.parse(target.uri),
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                } catch (_: SecurityException) {
                    grantRetentionFailed = true
                } catch (_: IllegalArgumentException) {
                    grantRetentionFailed = true
                }
            }
        }
        if (grantRetentionFailed || ExternalUriAccessPolicy.requiresTemporaryAccessNotice(intent.flags)) {
            Toast.makeText(this, R.string.external_pdf_access_temporary, Toast.LENGTH_LONG).show()
        }

        var activeTarget: ExternalPdfIntentResolver.Target? = null
        targets.forEach { target ->
            when (
                intentCoordinator.openDocument(
                    uriString = target.uri,
                    displayName = target.displayName,
                    mimeType = target.mimeType,
                )
            ) {
                is IntentCoordinator.OpenResult.OpenedNewTab,
                is IntentCoordinator.OpenResult.FocusedExistingTab,
                -> activeTarget = target
                is IntentCoordinator.OpenResult.Rejected -> Unit
            }
        }
        val target = activeTarget ?: return
        val activeTab = intentCoordinator.tabs.firstOrNull { it.uriString == target.uri } ?: return
        val uri = Uri.parse(target.uri)

        workspaceTabs = intentCoordinator.tabs
        readerViewModel.openExternal(
            ReaderDocument(activeTab.documentId, "", activeTab.displayName),
            uri,
        )
    }

    @Suppress("DEPRECATION")
    private fun intentStreamUris(intent: Intent): List<Uri> = when (intent.action) {
        Intent.ACTION_SEND -> listOfNotNull(intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
        Intent.ACTION_SEND_MULTIPLE -> intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
        else -> emptyList()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        intentCoordinator = IntentCoordinator(savedInstanceState?.getBundle(WORKSPACE_STATE))
        workspaceTabs = intentCoordinator.tabs
        enableEdgeToEdge()
        if (savedInstanceState == null) handleExternalIntent(intent)
        setContent {
            PdfWorkspaceTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    WorkspaceScreen(
                        viewModel = explorerViewModel,
                        readerViewModel = readerViewModel,
                        tabs = workspaceTabs,
                        onOpenPdf = ::openManagedPdf,
                        onSelectTab = ::selectTab,
                        onCloseTab = ::closeTab,
                        onRequestAddRoot = {
                            explorerViewModel.dismissRootError()
                            chooseFolder.launch(
                                Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(
                                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION,
                                ),
                            )
                        },
                        modifier = Modifier.padding(innerPadding),
                    )
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBundle(WORKSPACE_STATE, intentCoordinator.saveState())
        super.onSaveInstanceState(outState)
    }

    private fun openManagedPdf(document: ReaderDocument) {
        val result = intentCoordinator.openManagedDocument(document.id, document.rootId, document.displayName)
        val tab = when (result) {
            is IntentCoordinator.OpenResult.OpenedNewTab -> result.tab
            is IntentCoordinator.OpenResult.FocusedExistingTab -> result.tab
            is IntentCoordinator.OpenResult.Rejected -> return
        }
        displayTab(tab)
    }

    private fun selectTab(tab: WorkspaceTab) {
        val active = intentCoordinator.activateTab(tab.id) ?: return
        displayTab(active)
    }

    private fun displayTab(active: WorkspaceTab) {
        workspaceTabs = intentCoordinator.tabs
        if (active.isManaged) {
            readerViewModel.open(ReaderDocument(active.documentId, active.rootId, active.displayName))
        } else {
            readerViewModel.openExternal(
                ReaderDocument(active.documentId, active.rootId, active.displayName),
                Uri.parse(active.uriString),
            )
        }
    }

    private fun closeTab(tab: WorkspaceTab, force: Boolean) {
        val wasActive = workspaceTabs.any { it.id == tab.id && it.isActive }
        val closed = intentCoordinator.closeTab(tab.id, force)
        if (!closed) return
        workspaceTabs = intentCoordinator.tabs
        if (!wasActive) return

        val active = workspaceTabs.firstOrNull { it.isActive }
        if (active == null) {
            readerViewModel.close()
        } else {
            selectTab(active)
        }
    }

    private companion object {
        const val WORKSPACE_STATE = "workspaceState"
    }
}
