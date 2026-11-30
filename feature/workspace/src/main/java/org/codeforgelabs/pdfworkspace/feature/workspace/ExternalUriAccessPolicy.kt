package org.codeforgelabs.pdfworkspace.feature.workspace

import android.content.Intent

object ExternalUriAccessPolicy {
    fun shouldPersistReadGrant(flags: Int): Boolean {
        val required = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
        return flags and required == required
    }

    fun requiresTemporaryAccessNotice(flags: Int): Boolean {
        val hasReadGrant = flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0
        val hasPersistableGrant = flags and Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION != 0
        return hasReadGrant && !hasPersistableGrant
    }
}
