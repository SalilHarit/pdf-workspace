package org.codeforgelabs.pdfworkspace.core.filesystem

/**
 * In-memory test double for [SafTreeTraverser] enabling hermetic unit and workflow testing.
 */
class FakeSafTreeTraverser : SafTreeTraverser {
    private val treeMap = mutableMapOf<String, MutableMap<String, MutableList<SafDocument>>>()

    fun addDocument(treeUri: String, parentDocumentId: String, document: SafDocument) {
        treeMap.getOrPut(treeUri) { mutableMapOf() }
            .getOrPut(parentDocumentId) { mutableListOf() }
            .add(document)
    }

    fun clear() {
        treeMap.clear()
    }

    override fun queryChildren(treeUri: String, parentDocumentId: String?): List<SafDocument> {
        val rootMap = treeMap[treeUri] ?: return emptyList()
        val docId = parentDocumentId ?: "root"
        return rootMap[docId]?.toList() ?: emptyList()
    }

    override fun buildDocumentUri(treeUri: String, documentId: String): String {
        return "$treeUri/document/$documentId"
    }
}

