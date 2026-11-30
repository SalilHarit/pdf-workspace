package org.codeforgelabs.pdfworkspace.feature.workspace.reader

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReaderPositionPersistenceTest {
    @Test
    fun positionsRestoreIndependentlyForEachDocument() {
        val savedState = SavedStateHandle()
        val firstUri = Uri.parse("content://provider/first.pdf")
        val secondUri = Uri.parse("content://provider/second.pdf")

        ReaderPositionStore.save(
            savedState,
            ReaderPositionStore.externalKey(firstUri),
            ReaderPosition(page = 7, zoom = 1.75f),
        )
        ReaderPositionStore.save(
            savedState,
            ReaderPositionStore.externalKey(secondUri),
            ReaderPosition(page = 2, zoom = 2f),
        )

        assertEquals(
            ReaderPosition(page = 7, zoom = 1.75f),
            ReaderPositionStore.restore(savedState, ReaderPositionStore.externalKey(firstUri), null),
        )
        assertEquals(
            ReaderPosition(page = 2, zoom = 2f),
            ReaderPositionStore.restore(savedState, ReaderPositionStore.externalKey(secondUri), null),
        )
    }

    @Test
    fun restoredPositionIsSanitized() {
        val savedState = SavedStateHandle()
        val uri = Uri.parse("content://provider/report.pdf")
        ReaderPositionStore.save(
            savedState,
            ReaderPositionStore.externalKey(uri),
            ReaderPosition(page = -4, zoom = Float.NaN),
        )

        assertEquals(
            ReaderPosition(page = 0, zoom = 1f),
            ReaderPositionStore.restore(savedState, ReaderPositionStore.externalKey(uri), null),
        )
    }

    @Test
    fun positionRestoresIntoRecreatedSavedStateHandle() {
        val originalState = SavedStateHandle()
        val uri = Uri.parse("content://provider/recreated.pdf")
        val key = ReaderPositionStore.externalKey(uri)
        ReaderPositionStore.save(originalState, key, ReaderPosition(page = 7, zoom = 1.75f))

        val restoredState = SavedStateHandle(
            originalState.keys().associateWith { stateKey ->
                originalState.get<Any?>(stateKey)
            },
        )

        assertEquals(
            ReaderPosition(page = 7, zoom = 1.75f),
            ReaderPositionStore.restore(restoredState, key, null),
        )
    }
}
